package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Dane do interaktywnego wykresu ciśnienia: dane zmyślone, daty w 2030 r. */
class BpChartTest {
    private val d0 = LocalDate.of(2030, 6, 10)
    private fun bp(day: Int, h: Int, sys: Int, dia: Int, pulse: Int? = null) = Bp("b$day$h", d0.plusDays(day.toLong()), LocalTime.of(h, 0), sys, dia, pulse)

    @Test fun levelsFromReadingsToMonths() {
        val l = listOf(bp(0, 8, 130, 80, 70), bp(0, 20, 140, 90), bp(1, 8, 120, 78), bp(9, 8, 150, 95))
        val lv = BpChart.levels(l.reversed(), d0, 135, 85)
        assertEquals(listOf(0, 1440, 7 * 1440, 30 * 1440), lv.map { it.step })
        val single = lv[0]
        assertEquals(4, single.sys.size)
        assertEquals("10.06 08:00: 130/80, tętno 70/min", single.sys[0].label, "pomiary posortowane po czasie")
        assertEquals(listOf(false, true, false, true), single.sys.map { it.flag })
        assertEquals(listOf(false, true, false, true), single.dia.map { it.flag })
        assertEquals(BpChart.x(d0, LocalTime.of(8, 0)), single.sys[0].x)
        val day = lv[1]
        assertEquals(3, day.sys.size)
        assertEquals(135.0, day.sys[0].mid); assertEquals(130.0, day.sys[0].lo); assertEquals(140.0, day.sys[0].hi)
        assertTrue(day.sys[0].flag, "średnia 135 = próg"); assertTrue(day.dia[0].flag, "średnia 85 = próg")
        assertEquals("10.06: średnio 135/85, skurczowe 130–140 (2 pomiary)", day.sys[0].label)
        assertEquals(day.sys[0].label, day.dia[0].label)
        val week = lv[2]
        assertEquals(2, week.sys.size)
        assertEquals("10.06–16.06: średnio 130/83, skurczowe 120–140 (3 pomiary)", week.sys[0].label)
        assertFalse(week.sys[0].flag)
        assertEquals(1, lv[3].sys.size)
        assertTrue(BpChart.levels(emptyList(), d0, 135, 85).all { it.sys.isEmpty() && it.dia.isEmpty() })
    }

    @Test fun dosesPreferBloodPressureMeds() {
        val day = d0
        fun med(id: String, name: String, bpRel: Boolean) = Med(id, name, bpRelated = bpRel, phases = listOf(Phase(day.minusDays(5), mapOf("morning" to 1.0), Defaults.allDow)))
        val base = AppState(patient = "Jan Testowy", created = LocalDate.of(2030, 1, 1))
        val rec = DayRec(taken = setOf("a|morning", "b|morning"), times = mapOf("a|morning" to LocalTime.of(7, 0), "b|morning" to LocalTime.of(7, 5)))
        val from = LocalDateTime.of(day, LocalTime.MIDNIGHT); val to = from.plusDays(1)
        val none = base.copy(meds = listOf(med("a", "Lek A", false), med("b", "Witamina B", false)), days = mapOf(day to rec))
        val (all, onlyAll) = BpChart.doses(none, from, to)
        assertEquals(listOf("Lek A", "Witamina B"), all.map { it.label }); assertFalse(onlyAll)
        val some = none.copy(meds = listOf(med("a", "Lek A", true), med("b", "Witamina B", false)))
        val (bpOnly, only) = BpChart.doses(some, from, to)
        assertEquals(listOf("Lek A"), bpOnly.map { it.label }); assertTrue(only)
    }

    @Test fun countAndPickLevel() {
        val xs = doubleArrayOf(1.0, 2.0, 2.0, 5.0, 9.0)
        assertEquals(3, ChartMath.countIn(xs, 2.0, 5.0))
        assertEquals(5, ChartMath.countIn(xs, 0.0, 10.0))
        assertEquals(0, ChartMath.countIn(xs, 6.0, 8.0))
        assertEquals(0, ChartMath.countIn(xs, 5.0, 1.0))
        assertEquals(1, ChartMath.pickByCount(listOf(120, 60, 9), 80))
        assertEquals(0, ChartMath.pickByCount(listOf(40, 6, 1), 80))
        assertEquals(2, ChartMath.pickByCount(listOf(400, 200, 100), 80))
    }
}
