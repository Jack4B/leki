package pl.asystent.leki.core

import java.time.LocalDate
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Dane zmyślone. */
class LabAxisTest {
    private val d = LocalDate.of(2030, 10, 20)
    private fun row(id: String, v: Double, lo: Double?, hi: Double?, own: Pair<Double?, Double?> = null to null, date: LocalDate = d) =
        LabRow(Marker(id, id, "j", lo, hi), listOf(Lab("w$id", date, id, v, lo = own.first, hi = own.second)))
    private fun at(r: LabRow) = labAxis(listOf(r)).dots.single()

    @Test fun normOfEveryParameterIsTheSameField() {
        assertEquals(at(row("a", 5.0, 0.0, 10.0)).at, at(row("b", 141.0, 136.0, 146.0)).at)
        assertEquals(0.5f, at(row("a", 5.0, 0.0, 10.0)).at, 1e-4f)
        // granice zakresu są w normie i mieszczą się w polu
        for (v in listOf(136.0, 146.0)) at(row("a", v, 136.0, 146.0)).let { assertEquals(LabSide.In, it.side); assertTrue(it.at > LabAxis.LO && it.at < LabAxis.HI) }
        assertTrue(at(row("a", 135.9, 136.0, 146.0)).let { it.side == LabSide.Below && it.at < LabAxis.LO })
        assertTrue(at(row("a", 146.1, 136.0, 146.0)).let { it.side == LabSide.Above && it.at > LabAxis.HI })
    }

    @Test fun sideAlwaysAgreesWithTheFlagAndStaysOnTheAxis() {
        val ranges = listOf(1.0 to 2.0, null to 3.0, 30.0 to null, null to 0.0, 0.0 to null, -2.0 to 2.0, null to -5.0, 4.0 to 4.0)
        for ((lo, hi) in ranges) for (v in listOf(-1000.0, -5.0, -1.0, 0.0, 0.5, 1.0, 3.0, 4.0, 30.0, 31.0, 1e6)) {
            val r = row("a", v, lo, hi); val dot = at(r); val f = labFlag(r.last!!, r.marker)
            assertEquals(f, when (dot.side) { LabSide.Below -> "poniżej zakresu"; LabSide.Above -> "powyżej zakresu"; LabSide.In -> "" }, "$lo..$hi $v")
            assertTrue(dot.at in 0f..1f, "$lo..$hi $v ${dot.at}")
        }
    }

    @Test fun oneSidedRangePutsTheDotNearerTheLimitWhenTheResultIsNearerIt() {
        assertTrue(at(row("a", 2.9, null, 3.0)).at > at(row("a", 1.0, null, 3.0)).at)
        assertTrue(at(row("a", 31.0, 30.0, null)).at < at(row("a", 50.0, 30.0, null)).at)
    }

    @Test fun ownRangeOfTheResultComesFirst() {
        assertEquals(LabSide.Above, at(row("a", 5.0, 0.0, 10.0, own = null to 4.0)).side)
    }

    @Test fun countsAndFirstDot() {
        val a = labAxis(listOf(row("a", 5.0, 0.0, 10.0), row("b", 11.0, 0.0, 10.0), row("c", -9.0, 0.0, 10.0), row("e", 7.0, null, null, date = d.plusDays(2)), LabRow(Marker("f", "f"), emptyList())))
        assertEquals(listOf("c", "a", "b"), a.dots.map { it.id })
        assertEquals(1, a.inNorm); assertEquals(1, a.noRange); assertEquals(d.plusDays(2), a.latest)
        assertEquals("c", a.first!!.id)
        assertEquals("y", labAxis(listOf(row("x", 5.0, 0.0, 10.0), row("y", 6.0, 0.0, 10.0, date = d.plusDays(1)))).first!!.id)
        assertNull(labAxis(emptyList()).first)
    }

    @Test fun swarmKeepsDotsApartAndCentred() {
        val x = listOf(100f, 100f, 100f, 104f, 90f, 200f, 110f, 100f)
        val y = assertNotNull(swarm(x, 19f, 60f))
        for (i in x.indices) for (j in 0 until i) { val dx = x[i] - x[j]; val dy = y[i] - y[j]; assertTrue(dx * dx + dy * dy >= 18.9f * 18.9f, "$i $j") }
        assertEquals(0f, y[5]); assertTrue(y.all { abs(it) <= 60f })
        assertNull(swarm(List(20) { 100f }, 19f, 60f))
        assertNotNull(swarm(List(20) { 100f }, 6f, 60f))
    }

    @Test fun texts() {
        val na = Marker("na", "Parametr A", "mmol/l", 136.0, 146.0); val ld = Marker("l", "Parametr B", "mmol/l", null, 3.0); val fe = Marker("f", "Parametr C", "ng/ml", 30.0, null)
        fun r(m: Marker, vararg v: Double) = LabRow(m, v.mapIndexed { i, x -> Lab("$i", d.plusMonths(i.toLong()), m.id, x) })
        assertEquals("poniżej 136-146 mmol/l", labRowNote(r(na, 134.0)))
        assertEquals("powyżej 3 mmol/l, maleje od 4\u00A0badań", labRowNote(r(ld, 4.1, 3.9, 3.6, 3.2)))
        assertEquals("poniżej 30 ng/ml", labRowNote(r(fe, 12.0)))
        assertEquals("136-146 mmol/l", labRowNote(r(na, 140.0)))
        assertEquals("j", labRowNote(r(Marker("x", "X", "j"), 1.0)))
        assertEquals("w normie do 3", labNormText(Lab("1", d, "l", 2.0), ld))
        assertEquals("poniżej normy 136-146", labNormText(Lab("1", d, "na", 130.0), na))
        assertEquals("bez zakresu odniesienia", labNormText(Lab("1", d, "x", 2.0), Marker("x", "X")))
    }
}
