package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Saturacja, HRV i częstość oddechu z zegarka (Health Connect): dane zmyślone, daty w 2030 r. */
class VitalsTest {
    private val d1 = LocalDate.of(2030, 6, 14)
    private val d2 = LocalDate.of(2030, 6, 15)
    private val src = "com.heytap.health.international"
    private fun at(d: LocalDate, h: Int) = LocalDateTime.of(d, LocalTime.of(h, 0))
    private val base = AppState(patient = "Jan Testowy", created = LocalDate.of(2030, 1, 1))

    private fun days(): List<VitalDay> {
        val a = Vitals.Accumulator()
        listOf(96.0, 88.0, 93.0, 101.0, 50.0).forEachIndexed { i, v -> a.add(VitalKind.Spo2, at(d1, i), v, src) } // 101 i 50: błędy, pominięte
        a.add(VitalKind.Spo2, at(d2, 2), 95.0, src)
        a.add(VitalKind.Hrv, at(d1, 3), 42.0, src); a.add(VitalKind.Hrv, at(d1, 4), 47.0, src)
        a.add(VitalKind.Resp, at(d1, 3), 14.5, src); a.add(VitalKind.Resp, at(d1, 4), Double.NaN, src)
        return a.days()
    }

    @Test fun dailySummariesCountLowSaturation() {
        val d = days()
        val s1 = d.first { it.kind == VitalKind.Spo2 && it.date == d1 }
        assertEquals(VitalDay(VitalKind.Spo2, d1, src, 88.0, 92.3, 96.0, 3, 1), s1, "88% poniżej 90%; wartości spoza zakresu pominięte")
        assertEquals(44.5, d.first { it.kind == VitalKind.Hrv }.avg)
        assertEquals(1, d.first { it.kind == VitalKind.Resp }.n, "NaN pominięte")
        assertEquals(listOf(VitalKind.Spo2, VitalKind.Spo2, VitalKind.Hrv, VitalKind.Resp), d.map { it.kind })
    }

    @Test fun mergeSummaryAndText() {
        val fresh = listOf(VitalDay(VitalKind.Spo2, d2, src, 91.0, 94.0, 97.0, 5))
        val merged = base.copy(vitals = days()).mergeVitals(fresh).vitals
        assertEquals(fresh.single(), merged.first { it.kind == VitalKind.Spo2 && it.date == d2 })
        assertEquals(4, merged.size)
        val sum = Vitals.summary(merged).first { it.kind == VitalKind.Spo2 }
        assertEquals(2, sum.days); assertEquals(88.0, sum.min); assertEquals(1, sum.low); assertEquals(8, sum.n)
        assertEquals("2 dni, średnio 93,2 % (najniżej 88, najwyżej 97), odczyty poniżej 90 %: 1 z 8", Vitals.line(sum))
        assertTrue(Vitals.line(Vitals.summary(merged).first { it.kind == VitalKind.Resp }).contains("14,5/min"))
    }

    @Test fun backupKeepsSummariesAndOldFilesStayUnchanged() {
        val s = base.copy(vitals = days())
        assertEquals(s.vitals, Backup.parseState(Backup.export(s)).vitals)
        assertFalse("\"vitals\"" in Backup.export(base))
        val broken = Backup.export(s).replace("\"k\": \"hrv\"", "\"k\": \"nieznany\"")
        assertEquals(s.vitals.size - 1, Backup.parseState(broken).vitals.size, "nieznany parametr odrzucony")
    }

    @Test fun reportsShowTheSectionWithANoteAndNoDiagnosis() {
        val s = base.copy(vitals = days())
        val per = Period(d1.minusDays(6), d2)
        val html = DoctorReport.html(s, per, d2, at(d2, 21))
        assertTrue("Inne parametry z zegarka" in html && "Saturacja (SpO₂)" in html && "nie jest urządzeniem do rozpoznawania bezdechu" in html)
        assertFalse("Inne parametry z zegarka" in DoctorReport.html(base, per, d2, at(d2, 21)))
        val ai = AiReport.build(s, per, d2, at(d2, 21), "test")
        assertTrue("### Inne parametry z zegarka" in ai && "| ${plDate(d1)} |  |  |  | 92,3 / 88 (1 z 3 poniżej 90%) | 14,5 | 44,5 |" in ai, ai)
    }
}
