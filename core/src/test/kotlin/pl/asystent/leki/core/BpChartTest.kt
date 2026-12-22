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
        val lv = BpChart.levels(l.reversed(), d0, 135, 85) { b -> "Lek A 35 min wcześniej".takeIf { b.pulse != null } }
        assertEquals(listOf(0, 1440, 7 * 1440, 30 * 1440), lv.map { it.step })
        val single = lv[0]
        assertEquals(4, single.sys.size)
        assertEquals("pn 10.06, 08:00, 130/80 tętno 70, Lek A 35 min wcześniej", single.sys[0].tip.spoken, "pomiary posortowane po czasie")
        assertEquals(ChartTip("pn 10.06, 20:00", "140/90"), single.sys[1].tip, "bez tętna i dawki")
        assertEquals(listOf(false, true, false, true), single.sys.map { it.flag })
        assertEquals(listOf(false, true, false, true), single.dia.map { it.flag })
        assertEquals(BpChart.x(d0, LocalTime.of(8, 0)), single.sys[0].x)
        val day = lv[1]
        assertEquals(3, day.sys.size)
        assertEquals(135.0, day.sys[0].mid); assertEquals(130.0, day.sys[0].lo); assertEquals(140.0, day.sys[0].hi)
        assertTrue(day.sys[0].flag, "średnia 135 = próg"); assertTrue(day.dia[0].flag, "średnia 85 = próg")
        assertEquals(ChartTip("pn 10.06, średnia dnia", "135/85", "tętno 70", listOf("2 pomiary, skurczowe 130–140")), day.sys[0].tip)
        assertEquals(ChartTip("wt 11.06, średnia dnia", "120/78", "", listOf("1 pomiar")), day.sys[1].tip)
        assertEquals(day.sys[0].tip, day.dia[0].tip)
        val week = lv[2]
        assertEquals(2, week.sys.size)
        assertEquals(ChartTip("10.06–16.06, średnia", "130/83", "tętno 70", listOf("3 pomiary, skurczowe 120–140")), week.sys[0].tip)
        assertFalse(week.sys[0].flag)
        assertEquals(1, lv[3].sys.size)
        // niepełny ostatni okres: punkt i podpis nie wychodzą za ostatni dzień osi
        val cut = BpChart.levels(l, d0, 135, 85, d0.plusDays(9))[2].sys.last()
        assertEquals("17.06–19.06, średnia", cut.tip.head)
        assertEquals(BpChart.x(d0.plusDays(8), LocalTime.of(12, 0)), cut.x)
        assertTrue(BpChart.levels(emptyList(), d0, 135, 85).all { it.sys.isEmpty() && it.dia.isEmpty() })
    }

    @Test fun comparisonWithPreviousPeriod() {
        val today = d0.plusDays(13)
        val l = listOf(bp(1, 8, 130, 80), bp(6, 8, 135, 80), bp(7, 8, 134, 80), bp(13, 8, 136, 84))
        // poprzednie 7 dni: (130+135)/2 = 132,5 -> 133; ostatnie: 135
        assertEquals("skurczowe o 2 mmHg wyższe niż poprzednie 7 dni", BpChart.comparison(l, today, 7))
        assertEquals("skurczowe o 3 mmHg niższe niż poprzednie 7 dni", BpChart.comparison(listOf(bp(0, 8, 137, 80), bp(7, 8, 134, 80)), d0.plusDays(7), 7))
        assertEquals("skurczowe takie samo jak w poprzednich 7 dniach", BpChart.comparison(listOf(bp(0, 8, 134, 80), bp(7, 8, 134, 80)), d0.plusDays(7), 7))
        assertEquals("skurczowe o 1 mmHg wyższe niż poprzedni rok", BpChart.comparison(listOf(bp(0, 8, 133, 80), bp(400, 8, 134, 80)), d0.plusDays(400), 365))
        assertEquals(null, BpChart.comparison(l, today, 30), "brak wcześniejszych pomiarów")
        assertEquals(null, BpChart.comparison(l, today, 0), "cały okres nie ma poprzedniego")
        assertEquals(2, BpChart.raised(listOf(bp(0, 8, 135, 80), bp(0, 9, 120, 85), bp(0, 10, 134, 84)), 135, 85))
    }

    @Test fun doseNextToReading() {
        fun d(min: Long) = LinkedDose("a", "Lek A", "morning", d0, LocalTime.of(8, 0), min, true)
        assertEquals("Lek A 35 min wcześniej", BpChart.doseText(listOf(d(-35), d(10))))
        assertEquals("Lek A 10 min później", BpChart.doseText(listOf(d(10))))
        assertEquals("Lek A w tej samej minucie", BpChart.doseText(listOf(d(0))))
        assertEquals(null, BpChart.doseText(emptyList()))
    }

    @Test fun thinNearestAndSample() {
        assertEquals(listOf(listOf(0, 1), listOf(2, 3), listOf(4)), ChartMath.thin(listOf(0.0, 4.0, 8.0, 12.0, 16.0), 5.0), "gęsty ciąg nie zlewa się w jedną grupę")
        val xs = doubleArrayOf(0.0, 10.0, 20.0, 60.0, 70.0); val ys = doubleArrayOf(100.0, 120.0, 110.0, 90.0, 90.0)
        assertEquals(1, ChartMath.nearest(xs, 12.0, 0.0, 70.0)); assertEquals(3, ChartMath.nearest(xs, 12.0, 30.0, 70.0)); assertEquals(-1, ChartMath.nearest(xs, 12.0, 21.0, 30.0))
        val y = ChartMath.sample(xs, ys, 15.0, -10.0, 70.0, 9)
        assertTrue(y[0].isNaN(), "przed pierwszym punktem")
        assertEquals(listOf(100.0, 120.0, 110.0), y.slice(1..3)); assertTrue(y[4].isNaN() && y[5].isNaN(), "przerwa"); assertEquals(listOf(90.0, 90.0), y.slice(7..8))
        val fine = ChartMath.sample(xs, ys, 15.0, 0.0, 20.0, 41)
        assertTrue(fine.all { it in 100.0..120.0 }, "krzywa nie wychodzi poza wartości")
        assertTrue(ChartMath.sample(doubleArrayOf(), doubleArrayOf(), 1.0, 0.0, 1.0, 3).all { it.isNaN() })
    }

    @Test fun watchGap() {
        fun h(hh: Int, mm: Int, v: Int = 70) = HrSample(LocalDateTime.of(d0, LocalTime.of(hh, mm)), v, "z")
        assertEquals(LocalTime.of(13, 0) to LocalTime.of(14, 15), WatchTimeline.longestGap(listOf(h(14, 15), h(12, 30), h(13, 0), h(14, 30)))?.let { (a, b) -> a.toLocalTime() to b.toLocalTime() })
        assertEquals(null, WatchTimeline.longestGap(listOf(h(12, 0), h(12, 30)))); assertEquals(null, WatchTimeline.longestGap(emptyList()))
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
