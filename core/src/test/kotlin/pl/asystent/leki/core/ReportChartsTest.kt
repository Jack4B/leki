package pl.asystent.leki.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime

/** Wykresy pełnego raportu (0.41): liczby pod osią, norma każdego wyniku, wyróżnienie kształtem. Dane zmyślone. */
class ReportChartsTest {
    private val end = LocalDate.of(2030, 10, 23)
    private fun per(days: Int) = Period(end.minusDays(days - 1L), end)
    private fun texts(svg: String, c: String) = Regex("class=\"$c\"[^>]*>([^<]*)</text>").findAll(svg).map { it.groupValues[1] }.toList()
    private fun count(svg: String, c: String) = Regex("class=\"$c\"").findAll(svg).count()
    private fun xs(svg: String, tag: String) = Regex("<$tag class=\"p-lab[^>]*cx=\"([0-9.]+)\"").findAll(svg).map { it.groupValues[1].toFloat() }.toList()

    @Test fun blocksCoverThePeriodAndTheLastOneIsFull() {
        for (n in listOf(1, 2, 7, 13, 14, 30, 31, 45, 90, 100, 200, 365, 366, 800, 3000)) for (most in listOf(1, 5, 13)) {
            val p = per(n); val b = ReportCharts.blocks(p.from, p.to, most)
            assertTrue(b.size in 1..most, "$n dni: ${b.size} z $most")
            assertEquals(p.from, b.first().from); assertEquals(p.to, b.last().to)
            b.zipWithNext().forEach { (x, y) -> assertEquals(x.to.plusDays(1), y.from) }
            assertTrue(b.drop(1).all { it.days == b.last().days }, "$n dni: równe odcinki poza pierwszym")
        }
        assertEquals(7, ReportCharts.blocks(per(90).from, end, 13).last().days)
        assertEquals("28 dni", ReportCharts.blockText(per(365), false))
    }

    private fun bp(day: Int, sys: Int, dia: Int, h: Int = 8, pulse: Int? = null) = Bp("b$day-$h", end.minusDays(day.toLong()), LocalTime.of(h, 0), sys, dia, pulse)

    @Test fun pressureNumbersStandUnderTheirPartOfThePeriod() {
        val list = listOf(bp(6, 120, 80), bp(6, 130, 84, 20), bp(0, 140, 90), bp(3, 128, 79))
        val svg = ReportCharts.bp(list, per(7), Settings())
        assertEquals(listOf("125/82", "–", "–", "128/79", "–", "–", "140/90"), texts(svg, "vl"))
        assertEquals(listOf("2", "0", "0", "1", "0", "0", "1", "0", "–", "–", "0", "–", "–", "1"), texts(svg, "vt"))
        assertEquals(1, count(svg, "p-sys out")); assertEquals(1, count(svg, "p-dia out"))
        assertEquals(listOf("średnia", "pomiary", "na progu"), texts(svg, "cap").drop(1), "bez tętna i niskich wartości nie ma ich wierszy")
        val more = ReportCharts.bp(list + bp(1, 88, 58, pulse = 60), per(7), Settings())
        assertEquals(listOf("średnia", "pomiary", "na progu", "niskie", "tętno"), texts(more, "cap").drop(1))
        assertEquals("", ReportCharts.bp(emptyList(), per(7), Settings()))
    }

    @Test fun longPeriodShowsDailyThenWeeklyMeansAndMedicineChanges() {
        val list = (0 until 400).flatMap { listOf(bp(it, 120 + it % 9, 78), bp(it, 130 + it % 5, 82, 20)) }
        val day = ReportCharts.bp(list.filter { it.date >= per(90).from }, per(90), Settings(), listOf(end.minusDays(40) to "13.09 Lek A nowy lek", end.minusDays(39) to "14.09 Lek B koniec", end.minusDays(400) to "poza okresem"))
        assertEquals(90, count(day, "rng-sys")); assertEquals(2, count(day, "ev"))
        assertEquals(listOf("13.09 Lek A nowy lek", "14.09 Lek B koniec"), texts(day, "evtx"))
        assertEquals(2, Regex("class=\"evtx\"[^>]* y=\"([0-9.]+)\"").findAll(day).map { it.groupValues[1] }.toSet().size, "bliskie podpisy stoją w osobnych rzędach")
        val year = ReportCharts.bp(list.filter { it.date >= per(365).from }, per(365), Settings())
        assertEquals(53, count(year, "rng-sys"), "średnie z tygodni")
        assertEquals(13, texts(year, "vl").size)
    }

    private val m = Marker("a", "Parametr A", "g/l", 34.0, 48.0)
    private fun lab(i: Int, d: LocalDate, v: Double, lo: Double? = null, hi: Double? = null) = Lab("l$i", d, "a", v, lo = lo, hi = hi)

    @Test fun everyLabResultHasItsOwnNormAndADateWithTheYear() {
        val list = listOf(lab(0, LocalDate.of(2028, 6, 15), 33.0, 35.0, 52.0), lab(1, LocalDate.of(2029, 6, 20), 41.0, 35.0, 52.0), lab(2, end, 50.0))
        val svg = ReportCharts.lab(list, m)
        assertEquals(listOf("33", "41", "50"), texts(svg, "vl"))
        assertEquals(listOf("15.06.28", "20.06.29", "23.10.30", "35–52", "35–52", "34–48"), texts(svg, "vt"))
        assertEquals(2, count(svg, "band")); assertEquals(4, count(svg, "nl"), "dwie linie na każdą normę: czytelne też w druku czarno-białym")
        assertEquals(2, count(svg, "p-lab out")); assertEquals(2, count(svg, "tr"))
        assertEquals(listOf("2028", "2029", "2030"), texts(svg, "ax"))
        // ta sama norma przy wszystkich wynikach: bez osobnego wiersza, a bez normy bez pasa
        assertFalse(">norma</text>" in ReportCharts.lab(list.map { it.copy(lo = null, hi = null) }, m))
        val none = ReportCharts.lab(list.map { it.copy(lo = null, hi = null) }, m.copy(lo = null, hi = null))
        assertEquals(0, count(none, "band")); assertEquals(0, count(none, "p-lab out"))
    }

    @Test fun columnsOfCloseResultsDoNotOverlap() {
        assertEquals(listOf(50f, 100f, 300f), ReportCharts.spread(listOf(50f, 60f, 300f), 50f, 0f, 400f))
        val s = ReportCharts.spread(listOf(380f, 390f, 395f), 50f, 0f, 400f)
        assertEquals(listOf(275f, 325f, 375f), s)
        // 12 wyników dzień po dniu mieści się w szerokości wykresu
        val list = (0 until 12).map { lab(it, end.minusDays(200L - it), 40.0 + it) } 
        val svg = ReportCharts.lab(list, m)
        assertEquals(12, xs(svg, "circle").size)
        val col = Regex("class=\"vl\" x=\"([0-9.]+)\"").findAll(svg).map { it.groupValues[1].toFloat() }.toList()
        assertTrue(col.zipWithNext().all { (a, b) -> b - a >= 48f } && col.last() < ReportCharts.W, "$col")
    }

    @Test fun labsWithFewResultsStandSideBySide() {
        val b = m.copy(id = "b", name = "Parametr B"); val c = m.copy(id = "c", name = "Parametr C")
        fun many(id: String, n: Int) = (0 until n).map { Lab("$id$it", end.minusDays(30L * (n - it)), id, 40.0) }
        val st = AppState(created = end.minusDays(900), markers = listOf(m, b, c), labs = many("a", 3) + many("b", 14) + many("c", 2), settings = Settings(labsOn = true))
        val html = DoctorReport.html(st, per(30), end, end.atTime(12, 0))
        val pair = html.substringAfter("<div class=\"lab-2\">")
        assertTrue(pair.indexOf("Parametr C") < pair.indexOf("Parametr B"), "A i C obok siebie, B na całą szerokość")
        assertTrue("ostatnie 12 z 14" in html && "norma 34–48" in html)
        assertFalse("poza normą" in html, "legenda wymienia tylko to, co jest na wykresach")
    }

    @Test fun watchLanesShareTheAxisWithPressure() {
        val hr = (0 until 30).map { HrDay(end.minusDays(29L - it), "com.example.watch", 48, 72, 130, 900, 55 + it % 8) }
        val st = AppState(created = end.minusDays(60), hr = hr, bp = (0 until 30).map { bp(it, 125, 80) })
        val series = WatchAnalysis.series(st, per(30).from, end)
        val svg = ReportCharts.watch(series, per(30))
        assertEquals(listOf("Tętno spoczynk.", "Średnie tętno"), texts(svg, "evtx"))
        assertTrue("typowo 60–100" in svg && "linia: średnia" in svg && Regex("poza: \\d+ z 30 dni").containsMatchIn(svg))
        fun first(s: String, c: String) = Regex("class=\"$c\" points=\"([0-9.]+),").find(s)!!.groupValues[1].toFloat()
        val html = DoctorReport.html(st, per(30), end, end.atTime(12, 0))
        val charts = html.split("<svg class=\"chart\"").drop(1)
        assertTrue(kotlin.math.abs(first(charts[0], "l-sys") - first(charts[1], "l-lab")) < 5f, "ten sam dzień w tym samym miejscu")
        assertTrue(html.indexOf("Z zegarka: ") < html.indexOf("<th>Godz.</th>"), "zegarek od razu pod wykresem ciśnienia")
        // także bez pomiarów ciśnienia
        assertTrue("Z zegarka: " in DoctorReport.html(st.copy(bp = emptyList()), per(30), end, end.atTime(12, 0)))
    }

    @Test fun cyclesHaveNumbersAndTriangles() {
        fun c(d: Int, days: Int, bleed: Int?) = CyklReport.Cycle(LocalDate.of(2031, 1, 1).plusDays(d.toLong()), LocalDate.of(2031, 1, 1).plusDays((d + days).toLong()), days, bleed)
        val svg = ReportCharts.cycles(listOf(c(0, 41, 9), c(41, 28, null)), c(-30, 30, 5))
        assertEquals(listOf("41", "28"), texts(svg, "vl"))
        assertEquals(listOf("9", "brak", "+11", "−13", "01.01.31", "11.02.31"), texts(svg, "vt"))
        assertEquals(1, count(svg, "bar out")); assertEquals(1, count(svg, "bleed")); assertEquals(4, count(svg, "tr"))
        assertEquals("", ReportCharts.cycles(emptyList()))
    }
}
