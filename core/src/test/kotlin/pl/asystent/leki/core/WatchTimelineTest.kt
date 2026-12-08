package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Szczegóły doby z odczytów tętna i zależność ciśnienia z tętnem spoczynkowym: dane zmyślone, daty w 2030 r. */
class WatchTimelineTest {
    private val day = LocalDate.of(2030, 6, 15)
    private val src = "com.garmin.android.apps.connectmobile"
    private fun at(h: Int, m: Int = 0) = LocalDateTime.of(day, LocalTime.of(h, m))
    private fun s(h: Int, m: Int, bpm: Int) = HrSample(at(h, m), bpm, src)
    private val base = AppState(patient = "Jan Testowy", created = LocalDate.of(2030, 1, 1))

    @Test fun freshnessHintOnlyWhenHealthConnectLags() {
        val now = at(7, 31)
        assertNull(WatchTimeline.freshness(at(7, 28), now), "świeże dane: bez wskazówki")
        assertNull(WatchTimeline.freshness(at(6, 47), now), "44 min: jeszcze bez wskazówki")
        assertNull(WatchTimeline.freshness(at(7, 40), now), "zegar zegarka przed telefonem: bez wskazówki")
        val late = assertNotNull(WatchTimeline.freshness(at(6, 41), now, "OHealth (OnePlus/OPPO)"))
        assertTrue("z 06:41 (50 min temu)" in late, late)
        assertTrue("Otwórz aplikację OHealth (OnePlus/OPPO)" in late, late)
        val old = assertNotNull(WatchTimeline.freshness(at(22, 10).minusDays(1), now))
        assertTrue("z 14.06 22:10 (9 godz. temu)" in old, old)
        assertTrue("aplikację zegarka" in old, old)
        assertTrue("(3 dni temu)" in assertNotNull(WatchTimeline.freshness(at(7, 0).minusDays(3), now)))
        assertTrue("nie ma odczytów tętna" in assertNotNull(WatchTimeline.freshness(null, now)))
        assertEquals("07:28", WatchTimeline.stamp(at(7, 28), now))
    }

    @Test fun bucketsKeepGapsAndRanges() {
        val l = listOf(s(8, 0, 60), s(8, 2, 70), s(8, 4, 65), s(8, 31, 90), s(9, 0, 300)) // 300: błąd czujnika
        val b = WatchTimeline.buckets(l, at(0), at(0).plusDays(1), 5)
        assertEquals(2, b.size, "puste przedziały pominięte (przerwa w noszeniu widoczna)")
        assertEquals(TimeBucket(at(8, 0), 5, 60, 65.0, 70, 3), b[0])
        assertEquals(at(8, 30), b[1].start)
        assertEquals(5, WatchTimeline.bucketMinutes(24)); assertEquals(15, WatchTimeline.bucketMinutes(72)); assertEquals(60, WatchTimeline.bucketMinutes(168))
    }

    @Test fun dayStatsNightDayLowestWindowAndShares() {
        val l = (0 until 24 * 12).map { i ->
            val t = at(0).plusMinutes(i * 5L)
            val bpm = when { t.hour in 2..3 -> 48; t.hour < 6 -> 55; t.hour == 17 -> 110; else -> 72 }
            HrSample(t, bpm, src)
        }
        val st = WatchTimeline.stats(l)!!
        assertEquals(48, st.min); assertEquals(110, st.max)
        assertEquals(53, st.nightAvg, "0:00–5:59: 2 godziny po 48, 4 godziny po 55"); assertEquals(74, st.dayAvg)
        assertEquals(48, st.lowest30); assertEquals(at(2, 0), st.lowest30At)
        assertEquals(4, st.above100Pct, "1 godzina z 24"); assertEquals(8, st.below50Pct, "2 godziny z 24")
        assertNull(WatchTimeline.stats(emptyList()))
    }

    @Test fun pulseAroundABpReadingAndEventsFromTheDiary() {
        val l = listOf(s(7, 50, 64), s(8, 5, 68), s(8, 40, 90))
        assertEquals(66, WatchTimeline.around(l, at(8, 0)))
        assertNull(WatchTimeline.around(l, at(12, 0)))
        val med = Med("a", "Lek A", phases = listOf(Phase(day.minusDays(10), mapOf("morning" to 1.0), Defaults.allDow)))
        val st = base.copy(
            meds = listOf(med),
            bp = listOf(Bp("b1", day, LocalTime.of(8, 0), 132, 84, 70), Bp("b2", day.minusDays(1), LocalTime.of(8, 0), 120, 80)),
            days = mapOf(day to DayRec(taken = setOf("a|morning"), times = mapOf("a|morning" to LocalTime.of(7, 30)), prn = listOf(PrnDose("p", "a", LocalTime.of(14, 0))))),
        )
        val ev = WatchTimeline.events(st, at(0), at(0).plusDays(1))
        assertEquals(listOf("Lek A", "132/84", "Lek A (doraźnie)"), ev.map { it.label })
        assertEquals(listOf(TimelineEvent.Kind.Dose, TimelineEvent.Kind.Bp, TimelineEvent.Kind.Dose), ev.map { it.kind })
        val bw = WatchTimeline.bpWithWatch(st, l, at(0), at(0).plusDays(1)).single()
        assertEquals(WatchTimeline.BpWithWatch(at(8, 0), 132, 84, 70, 66), bw)
    }

    @Test fun correlationNeedsEnoughDaysAndIsDescribedCarefully() {
        assertNull(Correlation.pearson(listOf(1.0, 2.0), listOf(1.0, 2.0)), "za mało dni")
        val xs = (0 until 10).map { it.toDouble() }
        assertEquals(1.0, Correlation.pearson(xs, xs.map { 2 * it + 1 })!!, 1e-9)
        assertEquals(-1.0, Correlation.pearson(xs, xs.map { -it })!!, 1e-9)
        assertNull(Correlation.pearson(xs, xs.map { 5.0 }), "stała seria")
        assertEquals("umiarkowana zależność dodatnia", Correlation.strength(0.42))
        assertEquals("brak wyraźnej zależności", Correlation.strength(-0.05))
        assertEquals("silna zależność ujemna", Correlation.strength(-0.7))

        val today = LocalDate.of(2030, 6, 30)
        val hr = (0 until 12).map { i -> HrDay(today.minusDays(i.toLong()), src, 50, 70, 120, 500, 50 + i) }
        val bp = (0 until 12).map { i -> Bp("b$i", today.minusDays(i.toLong()), LocalTime.of(8, 0), 120 + 2 * i, 80) }
        val f = WatchAnalysis.correlation(base.copy(hr = hr, bp = bp), today)
        assertNotNull(f)
        assertTrue("Z 12 dni z obiema wartościami" in f.text && "r = 1, silna zależność dodatnia" in f.text && "nie oznacza" in f.text, f.text)
        assertNull(WatchAnalysis.correlation(base.copy(hr = hr.take(5), bp = bp), today), "5 dni to za mało")
        assertTrue(WatchAnalysis.findings(base.copy(hr = hr, bp = bp), today).any { it.title.startsWith("Ciśnienie skurczowe a tętno spoczynkowe") })
    }
}
