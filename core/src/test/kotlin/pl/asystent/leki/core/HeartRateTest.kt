package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tętno z zegarka (Health Connect): dane zmyślone, daty w 2030 r. */
class HeartRateTest {
    private val d1 = LocalDate.of(2030, 6, 14)
    private val d2 = LocalDate.of(2030, 6, 15)
    private val GARMIN = "com.garmin.android.apps.connectmobile"
    private val OHEALTH = "com.heytap.health.international"
    private fun at(d: LocalDate, h: Int, m: Int = 0) = LocalDateTime.of(d, LocalTime.of(h, m))
    private val base = AppState(patient = "Jan Testowy", created = LocalDate.of(2030, 1, 1))

    private fun samples(): List<HrSample> = listOf(
        HrSample(at(d1, 3), 52, GARMIN), HrSample(at(d1, 12), 80, GARMIN), HrSample(at(d1, 18), 101, GARMIN),
        HrSample(at(d1, 13), 300, GARMIN), HrSample(at(d1, 14), 10, GARMIN), // błędy czujnika: pominięte
        HrSample(at(d1, 9), 70, OHEALTH), HrSample(at(d1, 21), 75, OHEALTH),
        HrSample(at(d2, 8), 60, GARMIN), HrSample(at(d2, 9), 61, GARMIN),
    )

    @Test fun dailySummariesPerDayAndSource() {
        val days = HeartRate.summarize(samples(), resting = listOf(HrSample(at(d1, 6), 54, GARMIN), HrSample(at(d1, 7), 51, GARMIN)))
        assertEquals(3, days.size, "dwa zegarki tego samego dnia to dwa podsumowania")
        val g1 = days.first { it.date == d1 && it.source == GARMIN }
        assertEquals(HrDay(d1, GARMIN, 52, 78, 101, 3, 51), g1, "średnia zaokrąglona, spoczynkowe najniższe z dnia, błędy czujnika pominięte")
        val o1 = days.first { it.source == OHEALTH }
        assertEquals(73, o1.avg); assertNull(o1.resting)
        assertEquals(listOf(d1, d1, d2), days.map { it.date })
    }

    @Test fun mergeReplacesTheSameDayAndKeepsTheRest() {
        val old = HeartRate.summarize(samples())
        val fresh = HeartRate.summarize(listOf(HrSample(at(d2, 8), 58, GARMIN), HrSample(at(d2, 20), 90, GARMIN)))
        val merged = base.copy(hr = old).mergeHr(fresh).hr
        assertEquals(3, merged.size)
        assertEquals(HrDay(d2, GARMIN, 58, 74, 90, 2), merged.first { it.date == d2 })
        assertEquals(old.filter { it.date == d1 }, merged.filter { it.date == d1 })
        assertEquals(base, base.mergeHr(emptyList()))
        val many = (0 until HeartRate.MAX_DAYS + 10).map { HrDay(d1.minusDays(it.toLong()), GARMIN, 50, 60, 70, 1) }
        assertEquals(HeartRate.MAX_DAYS, HeartRate.merge(emptyList(), many).size)
        assertEquals(d1, HeartRate.merge(emptyList(), many).last().date, "zostają najnowsze dni")
    }

    @Test fun nextFetchStartsTheDayBeforeTheLastSummary() {
        assertEquals(d2.minusDays(29), HeartRate.fetchFrom(emptyList(), d2, 30))
        assertEquals(d1, HeartRate.fetchFrom(HeartRate.summarize(samples()), d2, 30), "dzień przed ostatnim zapisanym (domyka niepełny dzień)")
        assertEquals(d2.minusDays(29), HeartRate.fetchFrom(listOf(HrDay(d2.minusDays(200), GARMIN, 50, 60, 70, 1)), d2, 30), "nie dalej niż limit")
    }

    @Test fun sourcesHaveReadableNames() {
        assertEquals("Garmin Connect", HeartRate.sourceLabel(GARMIN))
        assertEquals("OHealth (OnePlus/OPPO)", HeartRate.sourceLabel(OHEALTH))
        assertEquals("com.example.watch", HeartRate.sourceLabel("com.example.watch"))
        val sum = HeartRate.summary(HeartRate.summarize(samples(), listOf(HrSample(at(d1, 6), 51, GARMIN))))
        assertEquals(listOf("Garmin Connect", "OHealth (OnePlus/OPPO)"), sum.map { HeartRate.sourceLabel(it.source) })
        val g = sum.first { it.source == GARMIN }
        assertEquals(2, g.days); assertEquals(52, g.min); assertEquals(101, g.max); assertEquals(51, g.restingAvg)
        assertNull(sum.first { it.source == OHEALTH }.restingAvg)
    }

    @Test fun backupKeepsSummariesAndOldFilesStayUnchanged() {
        val s = base.copy(hr = HeartRate.summarize(samples(), listOf(HrSample(at(d1, 6), 51, GARMIN))))
        val back = Backup.parseState(Backup.export(s))
        assertEquals(s.hr, back.hr)
        assertFalse("\"hr\"" in Backup.export(base), "bez danych z zegarka plik jak dotąd")
        // uszkodzone wpisy są odrzucane
        val broken = Backup.export(s).replace(Regex("\"min\":\\s*52\\b"), "\"min\": 900")
        assertEquals(s.hr.size - 1, Backup.parseState(broken).hr.size)
    }

    @Test fun reportsIncludeTheWatchSectionOnlyWithData() {
        val s = base.copy(hr = HeartRate.summarize(samples()))
        val per = Period(d1.minusDays(6), d2)
        val now = at(d2, 21)
        val html = DoctorReport.html(s, per, d2, now)
        assertTrue("Tętno z zegarka" in html && "Garmin Connect" in html && "<th>Źródło</th>" in html)
        assertFalse("Tętno z zegarka" in DoctorReport.html(base, per, d2, now))
        assertFalse("Tętno z zegarka" in DoctorReport.html(s.copy(settings = s.settings.copy(bpOn = false)), per, d2, now), "ukryty moduł ciśnienia")
        val ai = AiReport.build(s, per, d2, now, "test")
        assertTrue("### Tętno z zegarka" in ai && "OHealth (OnePlus/OPPO)" in ai)
        assertFalse("Tętno z zegarka" in AiReport.build(s, Period(d2.plusDays(10), d2.plusDays(20)), d2.plusDays(20), now, "test"), "poza okresem")
    }
}
