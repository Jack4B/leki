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
        assertTrue("Ostatnie 7 dni: 46/min, 4 tygodnie wcześniej: 49/min (−3)." in r.text, r.text)
        assertEquals(WatchCauses.LOW_HR, r.causes, "bez leków na liście bez podpowiedzi o lekach"); assertEquals(WatchCauses.LOW_HR_SRC, r.causesSource)
        val withMeds = f(s.copy(meds = listOf(Med("a", "Lek A", phases = listOf(Phase(today.minusDays(30), mapOf("morning" to 1.0), Defaults.allDow))))), "Tętno spoczynkowe")
        assertTrue(withMeds.causes.last().startsWith("na Twojej liście jest 1 aktywny lek"))
        assertEquals("Tętno spoczynkowe · Garmin Connect", WatchAnalysis.findings(s, today).first().title, "odchylenia na początku")
        val normal = f(base.copy(hr = hr(G, 65, 70, 65, 70)), "Tętno spoczynkowe")
        assertFalse(normal.note); assertTrue("w typowym zakresie" in normal.text && "(±0)" in normal.text); assertTrue(normal.causes.isEmpty())
        val rise = f(base.copy(hr = hr(G, 72, 80, 64, 75)), "Tętno spoczynkowe")
        assertTrue(rise.note && "wyraźny wzrost" in rise.text && rise.causes == WatchCauses.HR_RISE, "wzrost o 8/min względem własnej średniej")
        assertTrue(f(s, "Tętno w ciągu dnia").text.contains("nie ma dla niej jednej normy"))
    }

    @Test fun twoWatchesThatDisagreeAreExplained() {
        val s = base.copy(hr = hr(G, 46, 54, 49, 56) + hr(O, 53, 67, 55, 66))
        val d = f(s, "Różnice między zegarkami")
        assertTrue("Garmin Connect" in d.text && "OHealth" in d.text && "67/min" in d.text && "54/min" in d.text)
        assertTrue(WatchAnalysis.findings(base.copy(hr = hr(G, 46, 54, 49, 56) + hr(O, 50, 58, 50, 58)), today).none { it.title == "Różnice między zegarkami" })
    }

    @Test fun vitalsUseTheirReferencesAndHrvOnlyTheOwnAverage() {
        val v = (0 until 35).flatMap { i ->
            val d = today.minusDays(i.toLong())
            listOf(
                VitalDay(VitalKind.Spo2, d, O, if (i == 1) 86.0 else 92.0, 95.5, 99.0, 100, if (i == 1) 3 else 0),
                VitalDay(VitalKind.Resp, d, O, 12.5, 18.8, if (i < 2) 23.0 else 19.0, 50),
                VitalDay(VitalKind.Hrv, d, O, 20.0, if (i < 7) 40.0 else 50.0, 60.0, 40),
            )
        }
        val s = base.copy(vitals = v)
        val spo2 = f(s, "Saturacja (SpO₂)")
        assertTrue(spo2.note && "Odczyty poniżej 90%: 3 z 700 (najniżej 86%), w 1 dniu." in spo2.text, spo2.text)
        assertTrue("bezdech w czasie snu" in spo2.causes && spo2.causesSource == WatchCauses.LOW_SPO2_SRC)
        val resp = f(s, "Częstość oddechu")
        assertFalse(resp.note); assertTrue("w typowym zakresie" in resp.text && "W 2 dniach najwyższy odczyt przekroczył 20/min." in resp.text, resp.text)
        assertEquals(WatchCauses.HIGH_RESP, resp.causes)
        val hrv = f(s, "Zmienność rytmu serca")
        assertTrue(hrv.note && "Ostatnie 7 dni: 40 ms, 4 tygodnie wcześniej: 50 ms (−10). To spadek o 20% względem Twojej średniej." in hrv.text, hrv.text)
        assertEquals(WatchCauses.LOW_HRV, hrv.causes)
        val short = WatchAnalysis.findings(base.copy(vitals = v.filter { it.date > today.minusDays(10) }), today).first { it.title.startsWith("Zmienność") }
        assertFalse(short.note, "za mało dni odniesienia (3 < 7): bez porównania")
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
        assertTrue("porównanie z zakresami i wykresy" in html && "<svg class=\"chart\"" in html && "nie jest ocena lekarska ani rozpoznanie" in html)
        assertFalse("porównanie z zakresami" in DoctorReport.html(base, per, today, today.atTime(20, 0)))
        val ai = AiReport.build(s, per, today, today.atTime(20, 0), "test")
        assertTrue("### Dane z zegarka: porównanie z typowymi zakresami" in ai && "**ODCHYLENIE** Tętno spoczynkowe" in ai && "Możliwe przyczyny (Mayo Clinic, Bradycardia)" in ai)
        assertTrue("Możliwe przyczyny (do omówienia z lekarzem; Mayo Clinic, Bradycardia)" in html)
        assertEquals("Braun Healthy Heart (ciśnieniomierz)", HeartRate.sourceLabel("kaz.bpmandroid"))
    }

    @Test fun removedSourceStaysRemovedAfterTheNextFetch() {
        val braun = "kaz.bpmandroid"
        val s = base.copy(hr = hr(G, 46, 54, 49, 56, days = 3) + hr(braun, null, 72, null, 72, days = 3),
            vitals = listOf(VitalDay(VitalKind.Spo2, today, braun, 95.0, 96.0, 97.0, 2)))
        assertEquals(listOf(G, braun).toSet(), s.watchSources().toSet())
        val r = s.removeWatchSource(braun)
        assertTrue(r.hr.none { it.source == braun } && r.vitals.isEmpty() && r.watchIgnored == listOf(braun))
        val again = r.mergeHr(hr(braun, null, 70, null, 70, days = 2)).mergeVitals(listOf(VitalDay(VitalKind.Spo2, today, braun, 95.0, 96.0, 97.0, 2)))
        assertEquals(r, again, "pominięte źródło nie wraca przy pobraniu")
        assertEquals(r.watchIgnored, Backup.parseState(Backup.export(r)).watchIgnored)
        assertTrue(r.unignoreWatchSource(braun).mergeHr(hr(braun, null, 70, null, 70, days = 1)).hr.any { it.source == braun })
        assertFalse("watchIgnored" in Backup.export(base))
    }

    @Test fun aiTextGetsADailyTableRulesAndAHeading() {
        val s = base.copy(
            hr = hr(G, 46, 54, 49, 56, days = 3) + hr(O, 53, 67, 55, 66, days = 2),
            bp = listOf(Bp("b1", today, java.time.LocalTime.of(8, 0), 130, 82, 60), Bp("b2", today, java.time.LocalTime.of(20, 0), 126, 78, 58)),
            vitals = listOf(VitalDay(VitalKind.Spo2, today, O, 87.0, 94.5, 99.0, 50, 4)),
        )
        val per = Period(today.minusDays(6), today)
        val ai = AiReport.build(s, per, today, today.atTime(20, 0), "test")
        assertTrue("### Dzień po dniu: ciśnienie i dane z zegarka" in ai)
        assertTrue("Źródła: tętno – Garmin Connect; Saturacja – OHealth (OnePlus/OPPO)." in ai, "główne źródło: najwięcej dni")
        assertTrue("| ${plDate(today)} | 128/80 (2) | 46 | 54 (44–104) | 94,5 / 87 (4 z 50 poniżej 90%) |  |  |" in ai, ai)
        assertTrue("5a. **Dane z zegarka:**" in ai && "- `## Dane z zegarka`" in ai && "Holter EKG, badanie snu" in ai)
        val none = AiReport.build(base, per, today, today.atTime(20, 0), "test")
        assertFalse("Dane z zegarka" in none || "Dzień po dniu" in none, "bez danych z zegarka polecenie jak dotąd")
    }
}
