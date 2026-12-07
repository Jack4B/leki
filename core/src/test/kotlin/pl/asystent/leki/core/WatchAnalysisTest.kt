package pl.asystent.leki.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Opis danych z zegarka względem zakresów ze źródłami i własnej średniej: dane zmyślone, daty w 2030 r. */
class WatchAnalysisTest {
    private val today = LocalDate.of(2030, 6, 30)
    private val G = "com.garmin.android.apps.connectmobile"
    private val O = "com.heytap.health.international"
    private val base = AppState(patient = "Jan Testowy", created = LocalDate.of(2030, 1, 1))

    /** [days] dni wstecz od dziś: ostatnie 7 z [rest7]/[avg7], wcześniejsze z [restB]/[avgB]. */
    private fun hr(src: String, rest7: Int?, avg7: Int, restB: Int?, avgB: Int, days: Int = 35): List<HrDay> = (0 until days).map { i ->
        val d = today.minusDays(i.toLong())
        val recent = i < WatchAnalysis.WINDOW
        val a = if (recent) avg7 else avgB
        HrDay(d, src, a - 10, a, a + 50, 500, if (recent) rest7 else restB)
    }

    private fun f(s: AppState, title: String) = WatchAnalysis.findings(s, today).first { it.title.startsWith(title) }

    @Test fun lowRestingRateIsDescribedWithSourceContextAndOwnBaseline() {
        val s = base.copy(hr = hr(G, 46, 54, 49, 56))
        val r = f(s, "Tętno spoczynkowe · Garmin Connect")
        assertTrue(r.note)
        assertTrue("Średnio 46/min: poniżej typowego zakresu" in r.text && "Mayo Clinic" in r.text, r.text)
        assertTrue("osób aktywnych" in r.text && "Ostatnie 7 dni: 46/min, 4 tygodnie wcześniej: 49/min (−3)." in r.text, r.text)
        val normal = f(base.copy(hr = hr(G, 65, 70, 65, 70)), "Tętno spoczynkowe")
        assertFalse(normal.note); assertTrue("w typowym zakresie" in normal.text && "(±0)" in normal.text)
        assertTrue(f(s, "Tętno w ciągu dnia").text.contains("nie ma dla niej jednej normy"))
    }

    @Test fun twoWatchesThatDisagreeAreExplained() {
        val s = base.copy(hr = hr(G, 46, 54, 49, 56) + hr(O, 53, 67, 55, 66))
        val d = f(s, "Różnice między zegarkami")
        assertTrue("Garmin Connect" in d.text && "OHealth" in d.text && "67/min" in d.text && "54/min" in d.text)
        assertTrue(WatchAnalysis.findings(base.copy(hr = hr(G, 46, 54, 49, 56) + hr(O, 50, 58, 50, 58)), today).none { it.title == "Różnice między zegarkami" })
    }

    @Test fun vitalsUseTheirReferencesAndHrvOnlyTheOwnAverage() {
        val v = (0 until 10).flatMap { i ->
            val d = today.minusDays(i.toLong())
            listOf(
                VitalDay(VitalKind.Spo2, d, O, if (i == 1) 86.0 else 92.0, 95.5, 99.0, 100, if (i == 1) 3 else 0),
                VitalDay(VitalKind.Resp, d, O, 12.5, 18.8, if (i < 2) 23.0 else 19.0, 50),
                VitalDay(VitalKind.Hrv, d, O, 20.0, if (i < 7) 40.0 else 50.0, 60.0, 40),
            )
        }
        val s = base.copy(vitals = v)
        val spo2 = f(s, "Saturacja (SpO₂)")
        assertTrue(spo2.note && "Odczyty poniżej 90%: 3 z 700 (najniżej 86%)" in spo2.text && "bezdechem" in spo2.text, spo2.text)
        val resp = f(s, "Częstość oddechu")
        assertFalse(resp.note); assertTrue("w typowym zakresie" in resp.text && "W 2 dniach najwyższy odczyt przekroczył 20/min." in resp.text, resp.text)
        val hrv = f(s, "Zmienność rytmu serca")
        assertFalse(hrv.note); assertTrue("nie ma jednej normy" in hrv.text && "Ostatnie 7 dni: 40 ms, 4 tygodnie wcześniej: 50 ms (−10)." in hrv.text, hrv.text)
    }

    @Test fun seriesHaveReferenceBandsWhereASourceExists() {
        val s = base.copy(hr = hr(G, 46, 54, 49, 56, days = 10), vitals = listOf(
            VitalDay(VitalKind.Hrv, today, O, 20.0, 40.0, 60.0, 4), VitalDay(VitalKind.Hrv, today.minusDays(1), O, 20.0, 42.0, 60.0, 4),
            VitalDay(VitalKind.Spo2, today, O, 92.0, 96.0, 99.0, 4),
        ))
        val sr = WatchAnalysis.series(s, today.minusDays(29), today)
        assertEquals(listOf("Tętno spoczynkowe", "Średnie tętno dzienne", "Zmienność rytmu serca (HRV, RMSSD)"), sr.map { it.title }, "saturacja z jednego dnia: bez wykresu")
        val rest = sr.first().chart()!!
        assertNotNull(rest.band, "pasmo 60–100/min")
        assertTrue(rest.points.all { it.out }, "46/min poza pasmem")
        assertNull(sr[1].chart()!!.band, "średnia dobowa bez normy")
    }

    @Test fun reportsAndSourceNames() {
        val s = base.copy(hr = hr(G, 46, 54, 49, 56, days = 10))
        val per = Period(today.minusDays(29), today)
        val html = DoctorReport.html(s, per, today, today.atTime(20, 0))
        assertTrue("porównanie z zakresami i wykresy" in html && "<svg class=\"chart\"" in html && "nie jest oceną lekarską" in html)
        assertFalse("porównanie z zakresami" in DoctorReport.html(base, per, today, today.atTime(20, 0)))
        val ai = AiReport.build(s, per, today, today.atTime(20, 0), "test")
        assertTrue("### Dane z zegarka: porównanie z typowymi zakresami" in ai)
        assertEquals("Braun Healthy Heart (ciśnieniomierz)", HeartRate.sourceLabel("kaz.bpmandroid"))
    }
}
