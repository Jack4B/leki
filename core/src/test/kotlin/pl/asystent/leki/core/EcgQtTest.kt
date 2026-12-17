package pl.asystent.leki.core

import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pomiar QT na sygnałach syntetycznych o znanym kształcie (dane zmyślone, daty 2030). Załamek T to krzywa Gaussa (środek mu, szerokość sigma):
 * styczna w punkcie przegięcia przecina linię podstawową w mu + 2 sigma, więc koniec T jest znany z góry.
 */
class EcgQtTest {
    private val fs = 250
    private val day = LocalDate.of(2030, 4, 10)

    private fun g(t: Double, mu: Double, sd: Double, a: Double) = a * exp(-0.5 * ((t - mu) / sd) * ((t - mu) / sd))

    /** Zapis 30 s: P, QRS (Q, R, S) i T; czasy w ms względem R. [tJitter]: losowa zmiana wysokości T między uderzeniami (zapis „niespokojny”). */
    private fun ecg(
        hr: Double = 60.0, tMu: Double = 300.0, tSd: Double = 40.0, tAmp: Double = 0.25, tJitter: Double = 0.0, noise: Double = 0.005,
        seed: Int = 1, id: String = "e", date: LocalDate = day, qtOn: Int? = null, qtEnd: Int? = null,
        pAmp: Double = 0.08, rrJitter: Double = 0.0, qMu: Double = -22.0, qAmp: Double = -0.10,
    ): Ecg {
        val rnd = Random(seed)
        val rrRnd = Random(seed + 100)
        val n = 30 * fs
        val rr = 60_000.0 / hr
        // [rrJitter]: losowa, niezależna zmiana każdego odstępu RR (wzorzec nieregularny jak przy migotaniu przedsionków)
        val beats = generateSequence(400.0) { it + rr * (1 + rrJitter * (rrRnd.nextDouble() * 2 - 1)) }.takeWhile { it < 30_000 - 200 }.toList()
        val amps = beats.map { tAmp * (1 + tJitter * (rnd.nextDouble() * 2 - 1)) }
        val y = DoubleArray(n) { i ->
            val ms = i * 1000.0 / fs
            var v = 0.03 * sin(2 * Math.PI * ms / 4000.0)   // powolny dryf (oddech)
            beats.forEachIndexed { k, b ->
                val d = ms - b
                if (d > -400 && d < 900) {
                    v += g(d, -160.0, 25.0, pAmp) + g(d, qMu, 6.0, qAmp) + g(d, 0.0, 9.0, 1.2) + g(d, 24.0, 7.0, -0.25) + g(d, tMu, tSd, amps[k])
                }
            }
            v + noise * (rnd.nextDouble() * 2 - 1)
        }
        return Ecg(id, date, LocalTime.of(8, 0), fs = fs, cmv = EcgVector.normalize(y.map { Math.round(it * 100).toInt() }), qtOnMs = qtOn, qtEndMs = qtEnd)
    }

    private fun measured(e: Ecg, prev: List<Double> = emptyList()) = assertIs<QtOutcome.Measured>(EcgQt.evaluate(e, EcgAnalysis.analyze(e), prev))

    @Test fun `koniec T metoda stycznej zgodny z ksztaltem i QTc przy tetnie 60 rowny QT`() {
        val o = measured(ecg())
        assertEquals(380.0, o.m.tEndMs, 12.0, "mu + 2 sigma")
        assertTrue(o.m.qOnMs in -60.0..-20.0, "początek QRS przed R: ${o.m.qOnMs}")
        assertEquals(o.m.qtMs, o.m.qtcF, 3.0, "przy RR 1000 ms QTc = QT")
        assertEquals(1000.0, o.m.rrMs, 5.0)
        assertTrue(o.m.uncertaintyMs!! in 10..20)
        assertFalse(o.m.manual)
        assertEquals("qt_ok", o.flags.first().code)
        assertFalse(o.attention)
    }

    @Test fun `zalamek q nie skraca QT, poczatek QRS przed q`() {
        // q: krzywa Gaussa w -30 ms (sd 6 ms, -0,15 mV); odchylenie od linii PR (powyżej 0,015 mV) zaczyna się ok. 43 ms przed R.
        // Samo nachylenie zatrzymywało się na dnie q (ok. -28 ms), co skracało QT o kilkanaście ms.
        val o = measured(ecg(qMu = -30.0, qAmp = -0.15))
        assertTrue(o.m.qOnMs in -50.0..-38.0, "początek QRS przed dołkiem q: ${o.m.qOnMs}")
        assertEquals(380.0 + 43.0, o.m.qtMs, 12.0, "QT od początku QRS (z q) do końca T")
        // bez wyraźnego q (małe odchylenie) początek bez zmian
        assertTrue(measured(ecg(qAmp = -0.02)).m.qOnMs in -40.0..-20.0)
    }

    @Test fun `przy tetnie bliskim 100 zalamek P nastepnego uderzenia nie jest brany za T`() {
        // RR ok. 612 ms: P następnego uderzenia ok. 450 ms po R, wyższe niż niski T
        val o = measured(ecg(hr = 98.0, tMu = 240.0, tSd = 30.0, tAmp = 0.10, pAmp = 0.16))
        assertEquals(300.0, o.m.tEndMs, 15.0, "koniec T (mu + 2 sigma), nie następne P: ${o.m.tEndMs}")
        assertTrue(o.flags.none { it.code == "qt_high" || it.code == "qt_border" }, "bez fałszywego alarmu: ${o.flags.map { it.code }} QTc ${o.m.qtcF}")
    }

    @Test fun `rytm wyraznie nieregularny nie daje QTc`() {
        val e = ecg(hr = 80.0, rrJitter = 0.3)
        val r = EcgAnalysis.analyze(e)
        assertTrue(r.afPattern, "syntetyczny zapis ma wzorzec nieregularny")
        val o = assertIs<QtOutcome.NotMeasured>(EcgQt.evaluate(e, r))
        assertEquals("irregular", o.code)
        assertTrue("12-odprowadzeniowym" in o.text && "lekarz" in o.text, o.text)
    }

    @Test fun `historia QTc liczona raz daje to samo co porownanie zapis po zapisie`() {
        val l = (0 until 8).map { i -> ecg(tMu = 300.0 + 5 * i, id = "e$i", date = day.plusDays(i.toLong()), seed = i + 3) } + ecg(tSd = 2.0, tAmp = 0.02, id = "flat", date = day.plusDays(3))
        val s = AppState(ecgs = l)
        val h = EcgQt.QtHistory(s.ecgs)
        l.forEach { e -> assertEquals(EcgQt.previousQtc(s, e), h.previous(e), e.id) }
        assertEquals(5, h.previous(l.last { it.id == "e7" }).size, "do 5 wcześniejszych wyników, zapis bez wyniku pominięty")
        val last = l.first { it.id == "e7" }
        assertEquals((EcgQt.evaluate(s, last) as QtOutcome.Measured).flags.map { it.code }, (EcgQt.evaluate(last, history = h) as QtOutcome.Measured).flags.map { it.code })
    }

    @Test fun `przesuniecie T o 40 ms zmienia QT o 40 ms`() {
        val a = measured(ecg(tMu = 280.0)).m.qtMs
        val b = measured(ecg(tMu = 320.0)).m.qtMs
        assertEquals(40.0, b - a, 6.0)
    }

    @Test fun `progi 450 i 500 ms daja wskazowke do lekarza`() {
        val border = measured(ecg(tMu = 370.0, tSd = 35.0))   // QT ok. 475 ms
        assertEquals("qt_border", border.flags.first().code, "QTc ${border.m.qtcF}")
        assertTrue(border.attention)
        assertTrue("lekarzowi" in border.flags.first().text && "Nie odstawiaj" in border.flags.first().text)
        val high = measured(ecg(tMu = 400.0, tSd = 40.0))     // QT ok. 515 ms
        assertEquals("qt_high", high.flags.first().code, "QTc ${high.m.qtcF}")
        assertTrue("112" in high.flags.first().text && "1–2 dni" in high.flags.first().text)
    }

    @Test fun `szybsze tetno, QTc wg Fridericii wieksze od QT, Bazett jeszcze wieksze`() {
        val m = measured(ecg(hr = 85.0, tMu = 260.0, tSd = 35.0)).m
        assertTrue(m.qtcF > m.qtMs && m.qtcB > m.qtcF)
        assertNotNull(EcgQt.summary(m).takeIf { "Fridericia" in it && "Bazett" in it })
    }

    @Test fun `zbyt niski zalamek T, brak propozycji, ale znaczniki recznie mozna ustawic`() {
        val flat = EcgQt.evaluate(ecg(tAmp = 0.04))
        assertIs<QtOutcome.NotMeasured>(flat)
        assertEquals("flatT", flat.code)
        assertNotNull(flat.template, "szablon jest, więc można ustawić znaczniki ręcznie")
        val manual = measured(ecg(tAmp = 0.04, qtOn = -36, qtEnd = 380))
        assertTrue(manual.m.manual)
        assertNull(manual.m.uncertaintyMs)
        assertEquals(416.0, manual.m.qtMs, 0.01)
        assertTrue(manual.flags.any { it.code == "qt_manual_weak" })
    }

    @Test fun `reczne znaczniki maja pierwszenstwo, a bledne sa pomijane`() {
        val o = measured(ecg(qtOn = -40, qtEnd = 400))
        assertTrue(o.m.manual); assertEquals(440.0, o.m.qtMs, 0.01)
        assertNotNull(o.auto, "propozycja aplikacji zostaje do porównania")
        val bad = measured(ecg(qtOn = -40, qtEnd = 100))   // koniec T przed szczytem: bez sensu
        assertFalse(bad.m.manual)
    }

    @Test fun `zapis niespokojny i szybkie tetno nie daja wyniku`() {
        val noisy = EcgQt.evaluate(ecg(tJitter = 1.6, noise = 0.06, seed = 7))
        assertIs<QtOutcome.NotMeasured>(noisy)
        assertTrue(noisy.code in setOf("noise", "unstable", "flatT", "noT"), noisy.code)
        val fast = EcgQt.evaluate(ecg(hr = 115.0, tMu = 230.0, tSd = 30.0))
        assertIs<QtOutcome.NotMeasured>(fast)
        assertEquals("fast", fast.code)
    }

    @Test fun `wzrost QTc o co najmniej 60 ms wzgledem wczesniejszych zapisow`() {
        assertNotNull(EcgQt.riseFlag(482.0, listOf(410.0, 420.0, 415.0)))
        assertNull(EcgQt.riseFlag(470.0, listOf(415.0)))
        assertNull(EcgQt.riseFlag(470.0, emptyList()))
        val old = ecg(id = "a", date = day.minusDays(20))
        val now = ecg(id = "b", tMu = 390.0, tSd = 35.0)
        val s = AppState(ecgs = listOf(old, now))
        val o = assertIs<QtOutcome.Measured>(EcgQt.evaluate(s, now))
        assertTrue(o.flags.any { it.code == "qt_rise" }, o.flags.map { it.code }.toString())
        assertTrue(assertIs<QtOutcome.Measured>(EcgQt.evaluate(s, old)).flags.none { it.code == "qt_rise" }, "najstarszy zapis nie ma z czym porównać")
    }

    @Test fun `kopia zapasowa zachowuje reczne znaczniki tylko w parze`() {
        val e = ecg(qtOn = -36, qtEnd = 390)
        val st = AppState(ecgs = listOf(e, ecg(id = "x")))
        val back = Backup.parseState(Backup.export(st))
        assertEquals(-36, back.ecgs[0].qtOnMs); assertEquals(390, back.ecgs[0].qtEndMs)
        assertNull(back.ecgs[1].qtOnMs)
        val arr = Backup.toJson(st)["ecgs"]!!.jsonArray
        assertTrue(arr[0].jsonObject.containsKey("qtOn"))
        assertFalse(arr[1].jsonObject.containsKey("qtOn"), "bez znaczników pole nie jest zapisywane")
        // pojedynczy znacznik albo wartość spoza zakresu: wraca propozycja aplikacji
        val json = Backup.serialize(st)
        assertTrue("\"qtEnd\":390" in json)
        val broken = json.replace("\"qtEnd\":390", "\"qtEnd\":5000")
        assertNull(Backup.parseState(broken).ecgs[0].qtOnMs)
    }

    @Test fun `opisy dla laika i zrodla sa kompletne`() {
        assertTrue(EcgQt.ABOUT.size >= 4)
        assertTrue(EcgQt.ABOUT.any { "112" in it.second })
        assertTrue("Rautaharju" in EcgQt.SOURCES && "Drew" in EcgQt.SOURCES)
        // bez języka rozpoznań
        val all = EcgQt.ABOUT.joinToString { it.second } + listOf(380.0, 470.0, 520.0).joinToString {
            EcgQt.levelFlag(QtMeasure(-40.0, 250.0, it, 1000.0, false, 15, 0.2)).text
        }
        assertFalse(Regex("(?i)rozpoznan|zespół długiego QT|chorujesz").containsMatchIn(all))
        assertTrue(abs(EcgQt.levelFlag(QtMeasure(-40.0, 250.0, 400.0, 1000.0, false, 15, 0.2)).text.length) > 50)
    }

    @Test fun `raport dla lekarza, tekst dla AI i CSV pokazuja pomiar QT`() {
        val e = ecg(id = "r")
        val st = AppState(patient = "Jan Testowy", ecgs = listOf(e))
        val sec = EcgReport.html(listOf(e), st)
        assertTrue("Odstęp QT (orientacyjnie):" in sec && "Fridericia" in sec && "Uśrednione uderzenie" in sec && "#c25b00" in sec, "znaczniki na rysunku")
        val doc = EcgReport.document(st, e, day, day.atTime(9, 0))
        assertTrue("Odstęp QT (orientacyjnie):" in doc)
        val flat = ecg(id = "f", tAmp = 0.04)
        assertTrue("Odstęp QT:</b> nie zmierzono (załamek T za niski do pomiaru)" in EcgReport.html(listOf(flat)))
        val csv = Csv.ecg(AppState(ecgs = listOf(e, flat)))
        assertTrue("QTc Fridericia [ms]" in csv && "automatycznie, ±" in csv && "nie zmierzono: Załamek T za niski do pomiaru" in csv)
    }
}
