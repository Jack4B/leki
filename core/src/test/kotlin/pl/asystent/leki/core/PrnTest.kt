package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PrnTest {
    private val day = LocalDate.of(2030, 5, 10)

    private fun stateWithPrn(): Pair<AppState, String> {
        val base = AppState(created = day.minusDays(5))
        val saved = base.saveMed(
            MedEdit(
                id = null,
                name = "Kaptopryl",
                substance = "kaptopryl",
                note = "podjęzykowo przy skoku",
                unit = "tabl.",
                timerMin = 15,
                mmol = 0.0,
                end = null,
                from = day.minusDays(5),
                doses = emptyMap(),
                dow = Defaults.allDow,
                stockLeft = 10.0,
                stockEdited = true,
                today = day,
                bpRelated = true,
                prn = true,
                prnDose = 0.5,
            ),
        ) as MedSave.Ok
        return saved.state to saved.state.meds.single().id
    }

    @Test
    fun prnMedSavesWithoutFixedSlotsAndIsExcludedFromSchedule() {
        val (s, id) = stateWithPrn()
        val m = s.med(id)!!
        assertTrue(m.prn)
        assertEquals(0.5, m.prnDose, 1e-6)
        assertTrue(s.scheduleFor(day).isEmpty())
        assertEquals(0, s.dayStats(day).tot)
        assertTrue(s.phaseText(m, m.phases.first()).contains("doraźnie"))
    }

    @Test
    fun logAndDeletePrnUpdatesStockTimerAndBpLink() {
        val (s0, id) = stateWithPrn()
        val now = LocalDateTime.of(day, LocalTime.of(18, 20))
        val s1 = s0.logPrnDose(day, id, LocalTime.of(18, 20), 1.0, "skok po stresie", today = day, now = now)
        assertEquals(1, s1.day(day).prn.size)
        assertEquals(9.0, s1.stockLeft(s1.med(id)!!, day)!!, 1e-6)
        assertTrue(s1.timerEnd > 0L)
        assertEquals("Kaptopryl", s1.timerMed)

        val bp = Bp("b1", day, LocalTime.of(18, 45), 162, 98, 78)
        val linked = BpMedLink.find(s1, bp)
        assertEquals(1, linked.size)
        assertTrue(linked.first().bpRelated)
        assertTrue(linked.first().medName.contains("doraźnie"))
        assertEquals(-25L, linked.first().deltaMinutes)

        val s2 = s1.deletePrnDose(day, s1.day(day).prn.single().id)
        assertTrue(s2.day(day).prn.isEmpty())
        assertTrue(s2.days.isEmpty())
        assertEquals(10.0, s2.stockLeft(s2.med(id)!!, day)!!, 1e-6)
    }

    @Test
    fun prnRoundTripsInBackupV3AndAppearsInReports() {
        val (s0, id) = stateWithPrn()
        val s1 = s0.logPrnDose(day, id, LocalTime.of(19, 15), 0.5, "ból głowy")
        val json = Backup.export(s1)
        assertTrue(json.contains("\"prn\": true"))
        assertTrue(json.contains("\"prnDose\": 0.5"))
        val parsed = Backup.parseState(json)
        val m = parsed.med(id)!!
        assertTrue(m.prn)
        assertEquals(0.5, m.prnDose, 1e-6)
        assertEquals(1, parsed.day(day).prn.size)
        assertEquals("ból głowy", parsed.day(day).prn.single().note)

        val per = Period(day.minusDays(2), day)
        val now = LocalDateTime.of(day, LocalTime.of(20, 0))
        val html = DoctorReport.html(parsed, per, day, now)
        assertTrue(html.contains("Leki doraźne w okresie"))
        assertTrue(html.contains("Kaptopryl"))
        assertTrue(html.contains("ból głowy"))

        val ai = AiReport.build(parsed, per, day, now, "0.19.0-preview")
        assertTrue(ai.contains("Przyjęte leki doraźne w okresie"))
        assertTrue(ai.contains("doraźnie"))
    }

    @Test
    fun labsMergeGuardSkipsUnitMismatch() {
        val base = AppState(
            created = day,
            markers = listOf(Marker("glukoza", "Glukoza", "mg/dl", 70.0, 99.0, "Nerki i metabolizm")),
        )
        val file = Backup.LabsFile(
            markers = listOf(
                Marker("glukoza", "Glukoza", "mmol/l", 3.9, 5.5, "Nerki i metabolizm"),
                Marker("potas", "Potas", "mmol/l", 3.5, 5.1, "Elektrolity"),
            ),
            labs = listOf(
                Lab("l1", day, "glukoza", 5.1),
                Lab("l2", day, "potas", 4.2),
            ),
        )
        val preview = base.previewLabsMerge(file)
        assertEquals(1, preview.fresh)
        assertEquals(1, preview.skipped)
        assertEquals(1, preview.unitMismatches.size)
        assertTrue(preview.unitMismatches.single().contains("mmol/l"))

        val merged = base.applyLabsMerge(file)
        assertEquals(1, merged.labs.size)
        assertEquals("potas", merged.labs.single().marker)
        // istniejący zakres i jednostka glukozy nie zostały nadpisane niezgodną jednostką z pliku
        val gluc = merged.marker("glukoza")!!
        assertEquals("mg/dl", gluc.unit)
        assertEquals(70.0, gluc.lo!!, 1e-6)
        assertEquals(99.0, gluc.hi!!, 1e-6)
    }

    @Test
    fun regularMedDoesNotSerializePrnFields() {
        val s = AppState(
            created = day,
            meds = listOf(Med("m1", "Lek A", phases = listOf(Phase(day, mapOf("morning" to 1.0), Defaults.allDow)))),
        )
        val json = Backup.export(s)
        assertFalse(json.contains("\"prn\""))
        assertFalse(json.contains("\"prnDose\""))
    }
}
