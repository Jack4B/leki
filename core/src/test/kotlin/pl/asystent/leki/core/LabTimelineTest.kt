package pl.asystent.leki.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LabTimelineTest {
    private val m = Marker("a", "Parametr A", "j", 10.0, 20.0, "")
    private var n = 0
    private fun lab(d: String, v: Double, lo: Double? = null, hi: Double? = null) = Lab("l${n++}", LocalDate.parse(d), "a", v, lo = lo, hi = hi)
    private fun x(d: String) = LocalDate.parse(d).toEpochDay() * 1440.0

    @Test fun normChangesHalfwayBetweenResults() {
        val t = assertNotNull(labTimeline(listOf(lab("2030-01-01", 9.0), lab("2030-01-11", 12.0), lab("2030-01-21", 12.0, 13.0, 18.0), lab("2030-01-31", 14.0, 13.0, 18.0)), m))
        assertEquals(listOf("norma 10-20", "norma 13-18"), t.bands.map { it.label })
        assertEquals(x("2030-01-16") + 720, t.bands[0].to); assertEquals(t.bands[0].to, t.bands[1].from)
        assertEquals(t.xMin, t.bands[0].from); assertEquals(t.xMax, t.bands[1].to)
        // ocena każdego wyniku według jego własnej normy
        assertEquals(listOf(true, false, true, false), t.points.map { it.flag })
        assertEquals(ChartTip("21 stycznia 2030", "12", "j", listOf("poniżej normy 13-18")), t.points[2].tip)
        assertTrue(t.xMin < t.points.first().x && t.xMax > t.points.last().x)
    }

    @Test fun oneSidedNormAndNoNorm() {
        val t = labTimeline(listOf(lab("2030-01-01", 3.0), lab("2030-02-01", 3.0, null, 5.0)), m.copy(lo = null, hi = null))!!
        assertEquals(1, t.bands.size); assertNull(t.bands[0].lo); assertEquals(5.0, t.bands[0].hi); assertEquals("norma do 5", t.bands[0].label)
        assertEquals(listOf("bez zakresu odniesienia"), t.points[0].tip.lines)
        assertTrue(labTimeline(listOf(lab("2030-01-01", 3.0)), m.copy(lo = null, hi = null))!!.bands.isEmpty())
    }

    @Test fun singleResultAndSameDay() {
        assertNull(labTimeline(emptyList(), m))
        val one = labTimeline(listOf(lab("2030-06-15", 12.0)), m)!!
        assertEquals((one.xMin + one.xMax) / 2, one.points[0].x); assertEquals(180 * 1440.0, one.xMax - one.xMin)
        val same = labTimeline(listOf(lab("2030-06-15", 12.0), lab("2030-06-15", 13.0)), m)!!
        assertTrue(same.points[0].x < same.points[1].x); assertEquals(listOf(12.0, 13.0), same.points.map { it.mid })
        assertEquals(180 * 1440.0 + 720, same.xMax - same.xMin)
    }

    @Test fun yearAgoKeepsRealDate() {
        val l = listOf(lab("2029-03-01", 11.0), lab("2030-01-01", 12.0), lab("2030-06-01", 13.0))
        val t = labTimeline(l.drop(1), m, labGhost(l, l[1].date, l[2].date))!!
        assertEquals(1, t.ghost.size); assertEquals(x("2030-03-01") + 720, t.ghost[0].x); assertEquals("1 marca 2029", t.ghost[0].tip.head)
        // w dymku tylko wynik z tej samej pory roku
        assertEquals(listOf("w normie 10-20"), t.points[0].tip.lines)
        val near = labTimeline(listOf(lab("2030-01-01", 12.0), lab("2030-03-20", 13.0)), m, t.ghost.map { lab("2030-03-01", 11.0) })!!
        assertEquals(listOf("w normie 10-20", "w normie 10-20, rok temu 11"), near.points.map { it.tip.lines.single() })
    }

    @Test fun valueScaleCoversResultsAndNorm() {
        val t = labTimeline(listOf(lab("2030-01-01", 15.0), lab("2030-03-01", 30.0)), m)!!
        val (lo, hi) = t.scale(t.xMin, t.xMax)
        assertTrue(lo < 10 && lo >= 0 && hi > 30)
        // wynik poza widocznym oknem nie rozciąga osi
        assertTrue(t.scale(t.xMin, x("2030-02-01")).second < 25)
        assertEquals(0.0, LabTimeline.scale(listOf(0.1, 5.0), emptyList()).first)
        assertTrue(LabTimeline.scale(listOf(-2.0, 5.0), emptyList()).first < -2)
        LabTimeline.scale(listOf(0.02), emptyList()).let { (a, b) -> assertTrue(a < 0.02 && b > 0.02 && b < 0.03) }
        LabTimeline.scale(listOf(0.0), emptyList()).let { (a, b) -> assertTrue(b > a) }
    }

    @Test fun timeAxisMarks() {
        fun texts(a: String, b: String, most: Int) = LabTimeline.axis(x(a), x(b), most).map { it.text }
        assertEquals(listOf("sty 2030", "kwi 2030", "lip 2030", "paź 2030"), texts("2029-12-15", "2030-11-20", 5))
        assertEquals(listOf("lip 2028", "sty 2029", "lip 2029", "sty 2030", "lip 2030"), texts("2028-05-01", "2030-10-25", 5))
        assertEquals(listOf("2022", "2024", "2026", "2028", "2030"), texts("2021-03-01", "2030-10-25", 5))
        assertEquals(listOf("01.05", "15.05", "29.05"), texts("2030-05-01", "2030-06-05", 4))
        for (most in 1..8) for (years in 0..40) {
            val b = LocalDate.of(2030, 6, 10).plusYears(years.toLong()).plusDays(40)
            assertTrue(LabTimeline.axis(x("2030-06-10"), b.toEpochDay() * 1440.0, most).size <= most, "$most $years")
        }
        assertTrue(LabTimeline.axis(5.0, 5.0, 4).isEmpty())
    }

    @Test fun factsLowestHighestInNorm() {
        assertEquals(LabFacts(9.0, 21.0, 1, 3), labFacts(listOf(lab("2030-01-01", 9.0), lab("2030-02-01", 21.0), lab("2030-03-01", 15.0)), m))
        assertEquals(0, labFacts(listOf(lab("2030-01-01", 9.0)), m.copy(lo = null, hi = null))!!.ranged)
        assertNull(labFacts(emptyList(), m))
    }

    @Test fun changeSentence() {
        fun s(vararg l: Lab) = labSinceText(l.toList()) { shortDate(it) }
        assertEquals("", s())
        assertEquals("pierwszy wynik, linia pojawi się po drugim", s(lab("2030-01-01", 1.0)))
        assertEquals("1 mniej niż 22.05, 3 więcej niż rok temu", s(lab("2029-10-20", 11.0), lab("2030-05-22", 15.0), lab("2030-10-20", 14.0)))
        // poprzedni wynik jest zarazem tym sprzed roku: bez powtórzenia; 0,3 − 0,1 bez śmieci binarnych
        assertEquals("0,2 więcej niż 20.10", s(lab("2029-10-20", 0.1), lab("2030-10-20", 0.3)))
        assertEquals("tyle samo co 20.10", s(lab("2030-10-20", 0.3), lab("2030-10-21", 0.1 + 0.2)))
    }
}
