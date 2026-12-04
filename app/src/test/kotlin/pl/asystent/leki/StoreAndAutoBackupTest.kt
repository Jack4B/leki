package pl.asystent.leki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.asystent.leki.core.AutoBackupPlan
import pl.asystent.leki.core.Backup
import pl.asystent.leki.core.BackupCrypto
import pl.asystent.leki.core.Bp
import pl.asystent.leki.core.Defaults
import pl.asystent.leki.core.MedEdit
import pl.asystent.leki.core.MedSave
import pl.asystent.leki.core.addBp
import pl.asystent.leki.core.logPrnDose
import pl.asystent.leki.core.saveMed
import pl.asystent.leki.core.storage.FileOps
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.time.LocalTime

/** Testy warstwy zapisu Store (zapis atomowy, .bak, kwarantanna uszkodzonego pliku, wiele osób) oraz logiki rotacji/szyfrowania AutoBackup. */
class StoreAndAutoBackupTest {

    /** Implementacja FileOps dla testów JVM na prawdziwym katalogu tymczasowym (z zapisem przez plik .tmp i odczytem z .bak jak AtomicFile). */
    private class JvmFileOps(private val dir: File) : FileOps {
        override fun read(name: String): ByteArray? {
            val main = File(dir, name)
            val bak = File(dir, "$name.bak")
            return when {
                main.exists() -> main.readBytes()
                bak.exists() -> bak.readBytes()
                else -> null
            }
        }

        override fun write(name: String, bytes: ByteArray) {
            dir.mkdirs()
            val target = File(dir, name)
            val tmp = File(dir, "$name.new")
            tmp.writeBytes(bytes)
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            File(dir, "$name.bak").delete()
        }

        override fun delete(name: String) {
            File(dir, name).delete()
            File(dir, "$name.bak").delete()
            File(dir, "$name.new").delete()
        }

        override fun list(): Collection<String> = dir.list()?.toList().orEmpty()
    }

    private fun tempDir(): File = Files.createTempDirectory("leki-store-test-").toFile().apply { deleteOnExit() }

    @Test
    fun storePersistsStateAcrossReloadAndSkipsCleanFlush() {
        val dir = tempDir()
        var savedCallbacks = 0
        val store = Store(dir, onSaved = { savedCallbacks++ }, ops = JvmFileOps(dir), onLog = {})

        // Brak zmian -> flush() nie wywołuje onSaved ani nie zapisuje niepotrzebnie
        store.flush()
        assertEquals(0, savedCallbacks)

        val day = LocalDate.of(2030, 6, 1)
        store.update { st ->
            val ok = st.saveMed(
                MedEdit(
                    id = null, name = "Lek testowy", substance = "", note = "", unit = "tabl.",
                    timerMin = 0, mmol = 0.0, end = null, from = day, doses = emptyMap(), dow = Defaults.allDow,
                    prn = true, prnDose = 1.0,
                ),
            ) as MedSave.Ok
            val medId = ok.state.meds.single().id
            ok.state
                .logPrnDose(day, medId, LocalTime.of(12, 30), 1.0, "test")
                .addBp(Bp("b1", day, LocalTime.of(12, 45), 124, 78, 66))
        }
        store.flush()
        assertEquals(1, savedCallbacks)
        // Drugie flush() bez nowych zmian -> nadal 1
        store.flush()
        assertEquals(1, savedCallbacks)

        // Ponowne otwarcie z dysku przywraca zapisany stan
        val reloaded = Store(dir, ops = JvmFileOps(dir), onLog = {})
        assertEquals(1, reloaded.state.value.meds.size)
        assertTrue(reloaded.state.value.meds.single().prn)
        assertEquals(1, reloaded.state.value.day(day).prn.size)
        assertEquals(124, reloaded.state.value.bp.single().sys)
    }

    @Test
    fun storeQuarantinesCorruptFileAndBlocksOverwriteUntilAcknowledged() {
        val dir = tempDir()
        File(dir, Store.FILE_NAME).writeText("{uszkodzony json!!!")

        val store = Store(dir, ops = JvmFileOps(dir), onLog = {})
        assertTrue(store.hasRecovery)
        assertEquals(Store.sideFile("p1"), store.recovered.value["p1"])
        val quarantined = File(dir, Store.sideFile("p1"))
        assertTrue(quarantined.exists())
        assertEquals("{uszkodzony json!!!", quarantined.readText())

        // Zmiana motywu/stanu przed decyzją użytkownika NIE nadpisuje uszkodzonego pliku pustym stanem
        store.update { it.copy(patient = "Nie powinno nadpisać przed decyzją") }
        store.flush()
        assertEquals("{uszkodzony json!!!", File(dir, Store.FILE_NAME).readText())

        // Po acknowledgeRecovery zapis zostaje odblokowany, a kopia uszkodzonego pliku zostaje obok
        store.acknowledgeRecovery()
        store.flush()
        assertFalse(store.hasRecovery)
        assertTrue(quarantined.exists())
        val reloaded = Store(dir, ops = JvmFileOps(dir), onLog = {})
        assertEquals("Nie powinno nadpisać przed decyzją", reloaded.state.value.patient)
    }

    @Test
    fun storeRecoversFromAtomicFileBakWhenMainFileMissing() {
        val dir = tempDir()
        val day = LocalDate.of(2030, 6, 2)
        val valid = Backup.serialize(
            pl.asystent.leki.core.AppState(patient = "Jan Testowy", created = day).addBp(Bp("b1", day, LocalTime.of(8, 0), 118, 74, 62)),
        )
        // Symulacja przerwanego zapisu AtomicFile: brak state.json, jest state.json.bak
        File(dir, "${Store.FILE_NAME}.bak").writeText(valid)

        val store = Store(dir, ops = JvmFileOps(dir), onLog = {})
        assertFalse(store.hasRecovery)
        assertEquals("Jan Testowy", store.state.value.patient)
        assertEquals(118, store.state.value.bp.single().sys)
    }

    @Test
    fun autoBackupRotationAndEncryptedRoundTrip() {
        val today = LocalDate.of(2030, 6, 20)
        val names = (1..12).map { i -> AutoBackupPlan.fileName(today.minusDays(i.toLong()), encrypted = true) }
        val toDelete = AutoBackupPlan.toDelete(names)
        assertEquals(12 - AutoBackupPlan.KEEP, toDelete.size)
        // Najnowsze kopie nie są usuwane
        assertFalse(names.first() in toDelete)
        assertTrue(names.last() in toDelete)

        // Szyfrowany eksport i odczyt zwrotny z hasłem
        val st = pl.asystent.leki.core.AppState(patient = "Anna Testowa", created = today)
        val payload = Backup.exportAll(listOf(st))
        val encrypted = BackupCrypto.encrypt("SilneHaslo123!", payload, iter = 100_000)
        assertFalse(encrypted.contains("Anna Testowa"))
        val decrypted = BackupCrypto.decrypt("SilneHaslo123!", kotlinx.serialization.json.Json.parseToJsonElement(encrypted))
        val parsed = Backup.parseAll(decrypted)
        assertEquals("Anna Testowa", parsed.single().patient)
    }
}
