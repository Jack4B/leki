package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ramki zbudowane ręcznie według opisanego układu; wszystkie wartości, daty i adresy są zmyślone (SYNTETYCZNE). */
class BraunBpTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    /** Pełny rekord (flagi 0x1E): wartości w SFLOAT z wykładnikiem 0, czas, tętno, użytkownik i stan. */
    private fun record(sys: Int, dia: Int, t: LocalDateTime, pulse: Int, user: Int = 0, status: Int = 0) = bytes(
        0x1E, sys and 0xFF, sys shr 8, dia and 0xFF, dia shr 8, 0, 0,
        t.year and 0xFF, t.year shr 8, t.monthValue, t.dayOfMonth, t.hour, t.minute, t.second,
        pulse and 0xFF, pulse shr 8, user, status and 0xFF, status shr 8,
    )

    private val t0 = LocalDateTime.of(2030, 6, 15, 8, 30, 0)

    @Test fun fullRecordIsDecoded() {
        val r = BraunBp.parseRecord(record(132, 84, t0, 66, user = 0, status = 1))!!
        assertEquals(132, r.sys); assertEquals(84, r.dia); assertEquals(66, r.pulse)
        assertEquals(t0, r.time); assertEquals(0, r.user); assertEquals(1, r.status)
        assertTrue(r.irregular, "bit 0 stanu: nieregularny rytm zasygnalizowany przez urządzenie")
        assertFalse(BraunBp.parseRecord(record(132, 84, t0, 66, status = 0))!!.irregular)
        assertEquals(19, record(132, 84, t0, 66).size)
    }

    @Test fun optionalFieldsAndUnits() {
        val bare = BraunBp.parseRecord(bytes(0x00, 0x7A, 0x00, 0x4E, 0x00, 0x00, 0x00))!!
        assertEquals(122 to 78, bare.sys to bare.dia)
        assertNull(bare.time); assertNull(bare.pulse); assertNull(bare.user); assertNull(bare.status)
        // kPa: 16,0 i 10,7 (mantysa 160 i 107, wykładnik −1) → 120/80 mmHg
        val kpa = BraunBp.parseRecord(bytes(0x01, 0xA0, 0xF0, 0x6B, 0xF0, 0x00, 0x00))!!
        assertEquals(120 to 80, kpa.sys to kpa.dia)
        assertEquals(12.5, BraunBp.sfloat(0x7D, 0xF0)!!, 1e-9)
        assertEquals(-3.0, BraunBp.sfloat(0xFD, 0x0F)!!, 1e-9, "ujemna mantysa")
        assertNull(BraunBp.sfloat(0xFF, 0x07), "NaN")
    }

    @Test fun badFramesAreRejected() {
        val ok = record(132, 84, t0, 66)
        assertNull(BraunBp.parseRecord(ok.copyOf(15)), "ucięta ramka")
        assertNull(BraunBp.parseRecord(ok.copyOf().also { it[0] = 0xFE.toByte() }), "zarezerwowane bity flag (np. dane zaszyfrowane)")
        assertNull(BraunBp.parseRecord(ok.copyOf().also { it[1] = 0xFF.toByte(); it[2] = 0x07 }), "NaN zamiast ciśnienia")
        assertNull(BraunBp.parseRecord(record(80, 90, t0, 66)), "skurczowe nie większe od rozkurczowego")
        assertNull(BraunBp.parseRecord(record(400, 90, t0, 66)), "poza zakresem dziennika")
        assertNull(BraunBp.parseRecord(ByteArray(0)))
        val noDate = record(132, 84, t0, 66).also { it[7] = 0; it[8] = 0 }
        assertNull(BraunBp.parseRecord(noDate)!!.time, "rok 0: brak czasu")
        assertNull(BraunBp.parseRecord(record(132, 84, t0, 5))!!.pulse, "tętno poza zakresem: puste")
    }

    @Test fun clockCountsAndRequests() {
        val t = LocalDateTime.of(2030, 6, 15, 8, 30, 5)
        val enc = BraunBp.encodeClock(t)
        assertContentEquals(bytes(0x06, 0x0F, 0xEE, 0x07, 0x08, 0x1E, 0x05, 0x00), enc)
        val c = BraunBp.parseClock(enc)!!
        assertEquals(t, c.time); assertFalse(c.looksUnset)
        assertTrue(BraunBp.parseClock(bytes(0x01, 0x01, 0xD0, 0x07, 0x00, 0x05, 0x00, 0x03))!!.looksUnset, "rok 2000 po wymianie baterii")
        assertTrue(BraunBp.parseClock(bytes(0x86, 0x0F, 0xEE, 0x07, 0x08, 0x1E, 0x05, 0x00))!!.looksUnset, "bit 7 miesiąca")
        assertNull(BraunBp.parseClock(bytes(1, 2)))

        val n = BraunBp.parseCounts(bytes(0x02, 0x3C, 0x03, 0x01))!!
        assertEquals(BraunBp.Counts(2, 60, 3, 1), n); assertEquals(3, n.of(0)); assertEquals(1, n.of(1))
        assertNull(BraunBp.parseCounts(bytes(0x02, 0x3C, 0x50, 0x00)), "więcej pomiarów niż pojemność")
        assertContentEquals(bytes(1, 5), BraunBp.request(1, 5))
    }

    @Test fun onlyClockAndRequestMayBeWrittenAndOnlyKnownFirmware() {
        assertTrue(BraunBp.mayWrite(BraunBp.CHAR_REQUEST.uppercase())); assertTrue(BraunBp.mayWrite(BraunBp.CHAR_CLOCK))
        assertFalse(BraunBp.mayWrite(BraunBp.CHAR_RECORD))
        assertFalse(BraunBp.mayWrite("598040af-4de1-45f2-853f-9aba929fcfd2"), "reset fabryczny")
        assertFalse(BraunBp.mayWrite("f000ffc1-0451-4000-b000-000000000000"), "aktualizacja oprogramowania")
        assertTrue(BraunBp.firmwareSupported("1.0.14/A01.003")); assertTrue(BraunBp.firmwareSupported("1.0.13"))
        assertFalse(BraunBp.firmwareSupported("1.0.15/A01.004"), "nowsze oprogramowanie może szyfrować rekordy")
        assertFalse(BraunBp.firmwareSupported("1.1"))
        assertFalse(BraunBp.firmwareSupported(null)); assertFalse(BraunBp.firmwareSupported("abc"))
        assertEquals(8, BraunBp.deviceKey("00:11:22:33:44:55").length)
        assertEquals(BraunBp.deviceKey("00:11:22:33:44:55"), BraunBp.deviceKey("00:11:22:33:44:55".lowercase()))
    }

    // ---------- import ----------

    private val dev = BraunBp.deviceKey("00:11:22:33:44:55")
    private val now = LocalDateTime.of(2030, 6, 15, 20, 0)
    private var n = 0
    private fun id() = "x" + (n++)
    private fun reading(sys: Int, dia: Int, t: LocalDateTime?, pulse: Int? = 70, status: Int = 0, user: Int = 0) = BraunBp.Reading(sys, dia, pulse, t, user, status)
    private val base = AppState(patient = "Jan Testowy", created = LocalDate.of(2030, 1, 1))

    @Test fun importAddsOnceAndSurvivesEditAndDelete() {
        val rs = listOf(reading(132, 84, t0, status = 1), reading(128, 80, now.minusHours(1)))
        val first = BraunBp.import(base, rs, dev, null, now, ::id)
        assertEquals(2, first.added.size); assertEquals(0, first.duplicates)
        val a = first.state.bp.first { it.sys == 132 }
        assertEquals(BraunBp.SRC, a.src); assertEquals("rano", a.ctx); assertTrue(a.deviceIrregular)
        assertEquals("wieczór", first.state.bp.first { it.sys == 128 }.ctx)

        // ponowne pobranie tej samej pamięci (nie jest kasowana): bez dubli
        assertEquals(2, BraunBp.import(first.state, rs, dev, null, now, ::id).duplicates)
        // edycja wartości nie zmienia klucza: kolejne pobranie nie przywraca starych liczb
        val edited = first.state.saveBp(a.copy(sys = 131))
        val again = BraunBp.import(edited, rs, dev, null, now, ::id)
        assertEquals(0, again.added.size); assertEquals(1, again.state.bp.count { it.origin == a.origin })
        // usunięcie: pomiar nie wraca przy kolejnym pobraniu, a „Cofnij” zdejmuje blokadę
        val deleted = first.state.deleteBp(a.id)
        assertEquals(listOf(a.origin), deleted.bpIgnored)
        assertEquals(0, BraunBp.import(deleted, rs, dev, null, now, ::id).added.size)
        assertTrue(deleted.addBp(a).bpIgnored.isEmpty())
        // inny ciśnieniomierz lub inna pamięć to inne pomiary
        assertEquals(2, BraunBp.import(first.state, rs, BraunBp.deviceKey("66:77:88:99:AA:BB"), null, now, ::id).added.size)
    }

    @Test fun importSkipsManualCopiesAndBadTimesAndFixesUnsetClock() {
        val manual = base.addBp(Bp("m1", t0.toLocalDate(), LocalTime.of(8, 31), 132, 84, 70))
        val r = BraunBp.import(manual, listOf(reading(132, 84, t0), reading(140, 90, null), reading(120, 80, now.plusHours(1)), reading(121, 79, LocalDateTime.of(2010, 1, 1, 8, 0))), dev, null, now, ::id)
        assertEquals(1, r.duplicates, "ten sam pomiar wpisany ręcznie (±2 min)")
        assertEquals(3, r.rejected, "bez czasu, z przyszłości i sprzed 2015 r.")
        assertTrue(r.added.isEmpty())

        // zegar urządzenia nieustawiony (2000-01-01): czasy przesunięte o różnicę względem telefonu
        val clock = BraunBp.Clock(LocalDateTime.of(2000, 1, 1, 0, 10), false)
        val fixed = BraunBp.import(base, listOf(reading(126, 82, LocalDateTime.of(2000, 1, 1, 0, 5))), dev, clock, now, ::id)
        assertTrue(fixed.corrected)
        assertEquals(LocalDateTime.of(now.toLocalDate(), LocalTime.of(19, 55)), fixed.added.single().let { LocalDateTime.of(it.date, it.time) })
    }

    @Test fun backupKeepsDeviceFieldsAndManualEntriesStayUnchanged() {
        val imp = BraunBp.import(base.addBp(Bp("m1", t0.toLocalDate(), LocalTime.of(7, 0), 120, 80)), listOf(reading(132, 84, t0, status = 1)), dev, null, now, ::id).state
        val s = imp.deleteBp(imp.bp.first { it.src == BraunBp.SRC }.id).let { BraunBp.import(it, listOf(reading(128, 80, now.minusHours(2))), dev, null, now, ::id).state }
        val json = Backup.export(s)
        val back = Backup.parseState(json)
        assertEquals(s.bp, back.bp); assertEquals(s.bpIgnored, back.bpIgnored)
        val manualJson = Backup.export(base.addBp(Bp("m1", t0.toLocalDate(), LocalTime.of(7, 0), 120, 80)))
        assertFalse("\"src\"" in manualJson || "\"origin\"" in manualJson || "\"devStatus\"" in manualJson || "\"bpIgnored\"" in manualJson, "wpisy ręczne zapisują się jak dotąd")
    }

    @Test fun reportsShowTheDeviceSignalAsInformationOnly() {
        val s = BraunBp.import(base, listOf(reading(132, 84, now.minusDays(1), status = 1)), dev, null, now, ::id).state
        val per = Period(now.toLocalDate().minusDays(6), now.toLocalDate())
        val html = DoctorReport.html(s, per, now.toLocalDate(), now)
        assertTrue("urządzenie zasygnalizowało nieregularny rytm serca" in html)
        val ai = AiReport.build(s, per, now.toLocalDate(), now, "test")
        assertTrue("urządzenie zasygnalizowało nieregularny rytm serca" in ai)
        assertNotNull(s.bp.single().devStatus)
    }
}
