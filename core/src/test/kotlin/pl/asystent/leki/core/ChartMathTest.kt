package pl.asystent.leki.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChartMathTest {
    private val day = 1440.0

    @Test
    fun clampKeepsWindowInsideRangeAndAboveMinimum() {
        assertEquals(0.0 to 100.0, ChartMath.clamp(-20.0, 80.0, 0.0, day, 20.0))
        assertEquals(day - 100 to day, ChartMath.clamp(day - 50, day + 50, 0.0, day, 20.0))
        // za wąskie okno poszerza się wokół środka
        assertEquals(90.0 to 110.0, ChartMath.clamp(99.0, 101.0, 0.0, day, 20.0))
        // za szerokie: cały zakres
        assertEquals(0.0 to day, ChartMath.clamp(-500.0, 3000.0, 0.0, day, 20.0))
    }

    @Test
    fun zoomKeepsPointUnderFingerInPlace() {
        val (a, b) = ChartMath.zoom(0.0, day, 360.0, 4.0, 0.0, day, 20.0)
        assertEquals(360.0, a + (b - a) * 0.25, 1e-9) // 6:00 było na 1/4 szerokości i dalej tam jest
        assertEquals(day / 4, b - a, 1e-9)
        // przybliżenie ograniczone najmniejszą szerokością
        val (c, d) = ChartMath.zoom(600.0, 640.0, 620.0, 100.0, 0.0, day, 20.0)
        assertEquals(20.0, d - c, 1e-9)
        assertEquals(610.0, c, 1e-9)
    }

    @Test
    fun panStopsAtEdges() {
        assertEquals(0.0 to 60.0, ChartMath.pan(30.0, 90.0, -100.0, 0.0, day, 20.0))
        assertEquals(day - 60 to day, ChartMath.pan(1300.0, 1360.0, 500.0, 0.0, day, 20.0))
        assertEquals(130.0 to 190.0, ChartMath.pan(30.0, 90.0, 100.0, 0.0, day, 20.0))
    }

    @Test
    fun fitShowsOnlyPartOfDayWithData() {
        // zegarek założony 11:00–14:00, ciśnienie zmierzone o 7:00
        val (a, b) = ChartMath.fit(listOf(660.0, 720.0, 840.0, 420.0), 0.0, day, 120.0)
        assertTrue(a < 420 && a > 380, "początek $a")
        assertTrue(b > 840 && b < 880, "koniec $b")
        // jeden punkt: co najmniej minimalna szerokość wokół niego
        val (c, d) = ChartMath.fit(listOf(600.0), 0.0, day, 120.0)
        assertEquals(120.0, d - c, 1e-9)
        assertEquals(600.0, (c + d) / 2, 1e-9)
        // brak danych: cały zakres
        assertEquals(0.0 to day, ChartMath.fit(emptyList(), 0.0, day, 120.0))
    }

    @Test
    fun levelGetsFinerWhenZoomingIn() {
        assertEquals(15, ChartMath.level(day, 100)) // cała doba
        assertEquals(120, ChartMath.level(7 * day, 100)) // tydzień
        assertEquals(2, ChartMath.level(180.0, 100)) // 3 godziny
        assertEquals(1, ChartMath.level(60.0, 100)) // godzina
    }

    @Test
    fun timeStepAndTicksAlignToClock() {
        assertEquals(360.0, ChartMath.timeStep(day, 5))
        assertEquals(30.0, ChartMath.timeStep(120.0, 5))
        assertEquals(2 * day, ChartMath.timeStep(7 * day, 5))
        assertEquals(listOf(360.0, 720.0, 1080.0), ChartMath.ticks(100.0, 1100.0, 360.0))
        assertEquals(listOf(0.0, 360.0, 720.0, 1080.0, 1440.0), ChartMath.ticks(0.0, day, 360.0))
        assertTrue(ChartMath.ticks(5.0, 1.0, 10.0).isEmpty())
    }

    @Test
    fun niceStepRoundsUp() {
        assertEquals(5.0, ChartMath.niceStep(4.2))
        assertEquals(10.0, ChartMath.niceStep(7.0))
        assertEquals(25.0, ChartMath.niceStep(21.0))
        assertEquals(0.5, ChartMath.niceStep(0.31))
        assertEquals(1.0, ChartMath.niceStep(0.0))
    }

    @Test
    fun clusterGroupsCloseEvents() {
        val xs = listOf(500.0, 100.0, 103.0, 106.0, 300.0, 302.0)
        assertEquals(listOf(listOf(1, 2, 3), listOf(4, 5), listOf(0)), ChartMath.cluster(xs, 5.0))
        assertEquals(6, ChartMath.cluster(xs, 1.0).size)
        assertTrue(ChartMath.cluster(emptyList(), 5.0).isEmpty())
    }

    @Test
    fun binGroupsDaysIntoWeeks() {
        val days = (0 until 10).map { d -> ChartMath.Value(d * day + day / 2, 50.0 + d, 60.0 + d, 90.0 + d) }
        val weeks = ChartMath.bin(days, 0.0, 7 * day)
        assertEquals(2, weeks.size)
        assertEquals(50.0, weeks[0].lo); assertEquals(63.0, weeks[0].mid, 1e-9); assertEquals(96.0, weeks[0].hi); assertEquals(7, weeks[0].n)
        assertEquals(3.5 * day, weeks[0].x, 1e-9)
        assertEquals(57.0, weeks[1].lo); assertEquals(68.0, weeks[1].mid, 1e-9); assertEquals(99.0, weeks[1].hi); assertEquals(3, weeks[1].n)
        assertEquals(7 * day, weeks[1].start, 1e-9)
        assertTrue(ChartMath.bin(emptyList(), 0.0, day).isEmpty())
    }

    @Test
    fun monotoneSlopesDoNotOvershoot() {
        // prosta: nachylenie wszędzie takie samo
        val lin = ChartMath.monotoneSlopes(doubleArrayOf(0.0, 1.0, 2.0, 3.0), doubleArrayOf(1.0, 3.0, 5.0, 7.0))
        lin.forEach { assertEquals(2.0, it, 1e-9) }
        // szczyt i dołek: płasko w punkcie
        val peak = ChartMath.monotoneSlopes(doubleArrayOf(0.0, 1.0, 2.0, 3.0), doubleArrayOf(60.0, 80.0, 55.0, 70.0))
        assertEquals(0.0, peak[1], 1e-9); assertEquals(0.0, peak[2], 1e-9)
        // stały odcinek zostaje płaski
        val flat = ChartMath.monotoneSlopes(doubleArrayOf(0.0, 1.0, 2.0), doubleArrayOf(5.0, 5.0, 9.0))
        assertEquals(0.0, flat[0], 1e-9); assertEquals(0.0, flat[1], 1e-9)
        // gwałtowny skok: punkty kontrolne krzywej Béziera nie wychodzą poza wartości sąsiadów
        val xs = doubleArrayOf(0.0, 1.0, 2.0, 3.0, 4.0); val ys = doubleArrayOf(50.0, 51.0, 90.0, 91.0, 92.0)
        val m = ChartMath.monotoneSlopes(xs, ys)
        for (i in 0 until xs.size - 1) {
            val h = xs[i + 1] - xs[i]
            val c1 = ys[i] + m[i] * h / 3; val c2 = ys[i + 1] - m[i + 1] * h / 3
            val lo = minOf(ys[i], ys[i + 1]); val hi = maxOf(ys[i], ys[i + 1])
            assertTrue(c1 in lo..hi && c2 in lo..hi, "odcinek $i: $c1, $c2 poza $lo..$hi")
        }
        assertEquals(0, ChartMath.monotoneSlopes(DoubleArray(0), DoubleArray(0)).size)
        assertEquals(1, ChartMath.monotoneSlopes(doubleArrayOf(1.0), doubleArrayOf(2.0)).size)
    }
}
