package pl.asystent.leki.core

import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Reguły prognozy i oceny cyklu nazwane po kolei (przeniesione z testów dawnego modułu TypeScript, usuniętego w 0.42.1): progi FIGO i STRAW+10, testy LH,
 * tryby, okno płodne. [CyParityTest] pilnuje tych samych obliczeń na losowanych dziennikach. Wszystkie dane są wymyślone.
 */
class CyRulesTest {
    /** Wymyślone długości cykli: nieregularne, z kilkoma długimi. */
    private val uneven = listOf(33, 42, 27, 31, 31, 30, 33, 27, 34, 34, 35, 42)
    private val young = "26-41"
    private fun d(s: String) = LocalDate.parse(s)
    private fun same(n: Int, days: Int = 28) = List(n) { days }

    /** Dziennik o zadanych długościach cykli, krwawienie 5 dni. */
    private fun log(first: String, lengths: List<Int>, vararg extra: CyEntry): List<CyEntry> =
        lengths.runningFold(d(first)) { s, l -> s.plusDays(l.toLong()) }.flatMap { listOf(CyEntry(CyType.START, it), CyEntry(CyType.END, it.plusDays(4))) } + extra
    private fun lastStart(e: List<CyEntry>) = e.filter { it.type == CyType.START }.maxOf { it.date }
    private fun set(band: String? = null, mode: String? = null, conditions: String? = null): CySettings {
        var s = CySettings()
        band?.let { s = s.with("ageBand", JsonPrimitive(it)) }; mode?.let { s = s.with("mode", JsonPrimitive(it)) }
        conditions?.let { s = s.withHealth(mapOf("conditions" to it)) }
        return s
    }
    private fun at(e: List<CyEntry>, today: LocalDate, s: CySettings = CySettings()) = CyAnalysis(CyDb(e, settings = s), today)
    /** Stan w [day] dni po ostatnim początku okresu. */
    private fun after(e: List<CyEntry>, day: Long, s: CySettings = CySettings()) = at(e, lastStart(e).plusDays(day), s)
    private fun lh(date: LocalDate, result: String = "pos") = CyEntry(CyType.LH, date, result = result)

    // ---------- historia ----------

    @Test fun historyOfCycles() {
        val h = CyHistory.of(log("2030-09-14", uneven))
        assertEquals(uneven, h.cycles.map { it.days }); assertEquals(5, h.bleedLen)
        // starty bliżej niż 15 dni to podwójny wpis: liczy się pierwszy
        val twice = CyHistory.of(log("2031-01-01", listOf(28), CyEntry(CyType.START, d("2031-01-04"))))
        assertEquals(listOf(d("2031-01-01"), d("2031-01-29")), twice.starts)
        // późny koniec okresu nie maluje wstecz poprzednich miesięcy, a okres przez granicę miesiąca jest jednym odcinkiem
        val late = CyHistory.of(listOf(CyEntry(CyType.START, d("2031-08-29")), CyEntry(CyType.END, d("2031-09-03")), CyEntry(CyType.START, d("2031-07-26"))))
        assertTrue(d("2031-09-03") in late.bleed && d("2031-08-18") !in late.bleed)
        assertNull(late.eps.first().end); assertEquals(6, late.eps.last().days)
    }

    // ---------- prognoza ----------

    @Test fun regularCyclesGiveANarrowForecast() {
        val e = log("2031-01-01", same(6)); val last = lastStart(e); val a = after(e, 5)
        assertEquals(last.plusDays(28), a.pred.nextPeriods.first().date); assertNotEquals(CyConfidence.Low, a.pred.confidence)
        assertEquals(last.plusDays(14), a.pred.expectedOvulation)
        assertEquals(CyLevel.High, a.info(last.plusDays(13)).level); assertEquals(CyLevel.Low, a.info(last.plusDays(3)).level)
        val run = a.pred.nextRun!!
        assertTrue(run.from <= last.plusDays(12) && run.to >= last.plusDays(14))
        assertTrue(a.pred.expectedOvulation!! > last.plusDays(a.hist.bleedLen - 1L), "owulacja nie wypada w trakcie miesiączki")
    }

    @Test fun irregularCyclesGiveAWideForecast() {
        val e = log("2030-09-14", uneven); val today = d("2031-10-22"); val a = at(e, today)
        assertEquals(CyConfidence.Low, a.pred.confidence)
        val levels = (0L until 60).map { a.info(today.plusDays(it)).level }
        assertTrue(levels.count { it == CyLevel.High } in 3..9 && CyLevel.Mid in levels)
        assertTrue(a.pred.calendar!!.let { it.to - it.from } >= 15)
        val n = a.pred.nextPeriods
        assertTrue(n[0].date < n[1].date && n[1].date < n[2].date); assertTrue(dd(n[2].from, n[2].to) > dd(n[0].from, n[0].to))
        val during = at(e, d("2031-10-21"))
        assertEquals(4, during.cycleDay); assertEquals("Miesiączka", during.phase); assertEquals(5, a.cycleDay)
    }

    @Test fun latePeriod() {
        val e = log("2031-01-01", same(5)); val a = after(e, 39)
        assertTrue(a.pred.noForecast && a.pred.nextPeriods.isEmpty() && a.pred.overdueDays > 0); assertNull(a.pred.expectedOvulation)
        assertEquals("Okres się spóźnia", a.phase); assertEquals(CyLevel.Low, a.info(a.today.plusDays(3)).level)
        // spóźnienie liczy się od końca własnego zakresu, nie od mediany: dzień 35 przy cyklach 24–41 nim nie jest
        val own = after(log("2031-01-01", listOf(24, 41, 30, 33, 28, 38)), 34)
        assertEquals(0, own.pred.overdueDays); assertNotEquals("Okres się spóźnia", own.phase)
        assertTrue(after(e, 28).pred.nextPeriods.first().date <= lastStart(e).plusDays(29), "okres może zacząć się dziś")
    }

    @Test fun ovulationTestMovesTheForecast() {
        val e = log("2031-01-01", listOf(33, 34, 31, 36, 29, 41)); val t = lastStart(e).plusDays(17)
        val a = after(e + lh(t), 18); val b = after(e, 18)
        assertTrue(a.pred.lhUsed); assertEquals(t.plusDays(1), a.pred.expectedOvulation)
        assertEquals(CyLevel.High, a.info(t.plusDays(1)).level); assertTrue(a.info(t.plusDays(1)).fertility > b.info(t.plusDays(1)).fertility)
        val r = log("2031-01-01", same(6)); val l = lastStart(r)
        assertFalse(after(r + lh(l.plusDays(12), "neg"), 13).pred.lhUsed, "ujemny test")
        val late = after(r + lh(l.plusDays(20)), 30)
        assertTrue(late.pred.nextPeriods.first().date >= l.plusDays(33)); assertEquals(0, late.pred.overdueDays)
    }

    @Test fun unreliableOvulationTestsAreIgnored() {
        val r = log("2031-01-01", same(6)); val l = lastStart(r)
        // w trakcie miesiączki
        val stray = after(r + lh(l.plusDays(1)), 10)
        assertFalse(stray.pred.lhUsed); assertEquals(l.plusDays(14), stray.pred.expectedOvulation)
        // wcześniejszy pojedynczy test i prawdziwa seria: liczy się początek ostatniej serii
        assertEquals(l.plusDays(15), after(r + listOf(8L, 14L, 15L).map { lh(l.plusDays(it)) }, 17).pred.expectedOvulation)
        // w ostatnich dniach zakończonego cyklu
        val day = l.minusDays(28).plusDays(13)
        assertEquals(after(r, 3).info(day).fertility, after(r + lh(l.minusDays(2)), 3).info(day).fertility)
    }

    @Test fun confidenceDependsOnHistoryAndAge() {
        fun c(n: Int, band: String = young) = after(log("2031-01-01", same(n)), 20, set(band)).pred.confidence
        assertEquals(listOf(CyConfidence.Low, CyConfidence.Mid, CyConfidence.High), listOf(c(2), c(3), c(6)))
        assertEquals(listOf(CyConfidence.High, CyConfidence.Mid, CyConfidence.Low), listOf(c(8, "42-45"), c(8, "46-50"), c(8, "51+")))
        fun width(band: String) = after(log("2031-01-01", same(8)), 5, set(band)).pred.nextPeriods.first().let { dd(it.from, it.to) }
        assertTrue(width("46-50") > width(young) && width("51+") >= width("46-50"))
        val none = after(log("2031-01-01", emptyList()), 4)
        assertTrue((0L until 40).none { none.info(none.today.plusDays(it)).level == CyLevel.High }, "bez historii nie ma „wysokiego ryzyka”")
    }

    @Test fun modesSwitchForecastsOff() {
        val e = log("2031-01-01", same(6))
        val h = after(e, 13, set(mode = "hormonal"))
        assertEquals(3, h.pred.nextPeriods.size); assertTrue(h.pred.fertility.isEmpty()); assertNull(h.pred.expectedOvulation); assertNull(h.pred.nextRun)
        assertTrue((0L until 40).all { h.info(h.today.plusDays(it)).level == CyLevel.Low })
        val p = after(e, 166, set(mode = "pause"))
        assertTrue(p.pred.nextPeriods.isEmpty() && p.pred.fertility.isEmpty()); assertEquals(0, p.pred.overdueDays); assertEquals("Prognozy wyłączone", p.phase)
        assertFalse(p.figo.urgent); assertEquals(CyStrawStage.Off, p.straw.stage)
    }

    @Test fun fertileWindow() {
        assertEquals(listOf(CyLevel.High, CyLevel.Mid, CyLevel.Mid, CyLevel.Low), listOf(0.5, 0.49, 0.2, 0.19).map(CyPredict::level))
        val e = log("2031-01-01", same(7)); val l = lastStart(e); val a = after(e, 5)
        val high = (1..28).filter { a.info(l.plusDays(it - 1L)).level == CyLevel.High }
        assertTrue(high.first() in 9..11 && high.last() in 15..17, "$high")
        assertTrue((21..27).all { a.info(l.plusDays(it - 1L)).level == CyLevel.Low }, "faza lutealna bez oznaczeń")
        val q = a.pred.window.filterKeys { it >= l && it < l.plusDays(28) }.values
        assertTrue(q.all { it <= 1 + 1e-9 } && abs(q.sum() - 7) < 0.1, "okno = 7 dni: owulacja −5 … +1")
        for (band in listOf(young, "46-50", "51+")) {
            val u = after(log("2031-01-01", uneven), 5, set(band)); val s = lastStart(u.db.entries)
            val days = (0L until 45).map { u.info(s.plusDays(it)) }; val cut = days.indexOfFirst { it.predBleed }
            fun List<CyDayInfo>.n(v: CyLevel) = count { !it.bleed && !it.predBleed && it.level == v }
            assertTrue(cut > 0 && days.take(cut).n(CyLevel.High) in 3..9 && days.take(cut).n(CyLevel.Mid) in 8..20, band)
            assertEquals(0, days.drop(cut).let { it.n(CyLevel.High) + it.n(CyLevel.Mid) }, "$band: po prognozowanym okresie")
        }
    }

    @Test fun calendarMethod() {
        assertEquals(CyCalendarRule(10, 20, 6, true), CyPredict.calendarRule(same(5) + 31))
        assertNull(CyPredict.calendarRule(same(5)), "od 6 cykli")
        assertFalse(CyPredict.calendarRule(same(5) + 33)!!.standardDays)
        assertEquals(CyCalendarRule(9, 31, 7, false), CyPredict.calendarRule(uneven.take(7)))
    }

    // ---------- ocena ----------

    @Test fun trendNeedsSixCyclesAndARealDirection() {
        fun t(vararg l: Int) = CyHealth.trend(l.toList()).direction
        assertEquals(CyDirection.Longer, t(28, 30, 32, 34, 36, 38)); assertEquals(CyDirection.Shorter, t(38, 36, 34, 32, 30, 28))
        assertEquals(CyDirection.Stable, t(28, 28, 28, 28, 28, 28)); assertEquals(CyDirection.Stable, t(28, 33, 27, 31, 29, 32, 28, 30), "szum to nie trend")
        assertEquals(CyDirection.Unknown, t(28, 30)); assertEquals(CyDirection.Unknown, t(28, 30, 32, 34, 36))
        val u = CyHealth.trend(uneven)
        assertTrue(u.slope > 0 && u.recent3!! > u.prev3!!)
        assertTrue(abs(CyStat.theilSen(listOf(10.0, 12.0, 14.0, 16.0, 18.0, 20.0, 22.0, 100.0)).first - 2) < 1.5, "odporny na odstającą wartość")
    }

    private fun straw(first: String, lengths: List<Int>, today: String, band: String = young, mode: CyMode = CyMode.Normal) =
        CyHealth.straw(CyHistory.of(log(first, lengths)), d(today), band, mode)

    @Test fun strawStages() {
        val early = straw("2030-09-14", uneven, "2031-10-22")
        assertEquals(CyStrawStage.EarlyHint, early.stage); assertEquals(2, early.jumps)
        assertEquals(CyStrawStage.None, straw("2031-01-01", listOf(28, 29, 28, 27, 28), "2031-06-01").stage)
        assertEquals(CyStrawStage.LateHint, straw("2031-01-01", listOf(28, 70), "2031-06-01").stage)
        // jeden wyjątkowo długi cykl to jedno zdarzenie, nie dwa skoki
        val one = straw("2031-01-01", listOf(28, 28, 56, 28, 28, 28), "2031-07-25", "46-50")
        assertEquals(1, one.jumps); assertEquals(CyStrawStage.PossibleEarly, one.stage)
        for (m in listOf(CyMode.Hormonal, CyMode.Pause)) assertEquals(CyStrawStage.Off, straw("2030-09-14", uneven, "2031-10-22", "46-50", m).stage)
    }

    @Test fun strawTextDependsOnAge() {
        fun early(band: String) = straw("2030-09-14", uneven, "2031-10-22", band).text
        assertTrue("STRAW" !in early(young) && "PCOS" in early(young))
        assertTrue("STRAW+10" in early("42-45") && "okołomenopauzy" !in early("42-45")); assertTrue("okołomenopauzy" in early("46-50"))
        val old = straw("2030-01-01", same(2), "2031-06-01", "51+")
        assertEquals(CyStrawStage.MenopauseHint, old.stage); assertTrue("menopauzy" in old.text)
        assertTrue("menopauz" !in straw("2030-01-01", same(2), "2031-06-01", "18-25").text)
    }

    @Test fun figoRegularity() {
        assertEquals(listOf(9, 7, 9, null, null), CySettings.BANDS.map(CyHealth::regularityLimit))
        val e = log("2030-09-14", uneven); val today = d("2031-10-22")
        val f = at(e, today).figo
        assertFalse(f.regOk); assertEquals(15, f.variation); assertTrue(f.freqOk); assertEquals("26-41", f.band)
        assertTrue(f.clinic.any { "wahanie długości cykli 15 dni" in it } && f.clinic.none { it.startsWith("cykle poza") })
        val older = at(e, today, set("46-50")).figo
        assertNull(older.lim); assertFalse(older.enoughReg); assertTrue(older.clinic.none { "wahanie" in it })
        // pojedynczy cykl poza 24–38 dniami nie daje flagi, dwa już tak
        fun out(vararg l: Int) = at(log("2031-01-01", l.toList()), d("2031-05-10")).figo
        assertTrue(out(23, 28, 28, 28).let { x -> !x.enoughReg && x.clinic.none { it.startsWith("cykle poza") } })
        assertTrue(out(23, 41, 28, 28).clinic.any { it.startsWith("cykle poza") })
    }

    @Test fun figoUrgentFlags() {
        fun test(day: String) = log("2031-01-01", same(3), CyEntry(CyType.TEST, d(day), result = "pos"))
        assertTrue(at(test("2031-03-20"), d("2031-03-21")).figo.urgent)
        assertTrue(at(test("2031-01-20"), d("2031-05-20")).figo.clinic.none { "dodatni test" in it }, "test sprzed ponad 100 dni")
        assertFalse(at(test("2031-01-20"), d("2031-06-01")).figo.urgent)
        val gap = at(log("2030-01-01", same(2), CyEntry(CyType.START, d("2031-06-01"))), d("2031-06-10")).figo
        assertTrue(gap.clinic.any { "po ponad 12 miesiącach" in it })
    }

    @Test fun anemiaAndHeavyBleeding() {
        val one = CyEntry(CyType.CLOT, d("2031-01-02")); val e = log("2031-01-01", same(4), one, CyEntry(CyType.CLOT, d("2031-01-30"))); val today = d("2031-05-10")
        assertFalse(at(log("2031-01-01", same(4), one), today).figo.hmb, "jeden skrzep to nie sygnał"); assertTrue(at(e, today).figo.hmb)
        fun anemia(c: String?) = at(e, today, set(conditions = c)).figo.let { f -> f.anemia.also { assertEquals(it, f.clinic.any { x -> x.startsWith("anemia") }, "$c") } }
        for (c in listOf("choroba A, anemia", "niedokrwistość", "niedobór żelaza", "Anemia")) assertTrue(anemia(c), c)
        for (c in listOf(null, "brak anemii, ferrytyna w normie", "bez niedokrwistości", "anemia wykluczona")) assertFalse(anemia(c), "$c")
    }

    // ---------- zestawienia i raport ----------

    @Test fun summariesAndReport() {
        val e = log("2030-09-14", uneven, CyEntry(CyType.SEX, d("2030-09-22")), CyEntry(CyType.SEX, d("2030-10-25")), CyEntry(CyType.PROT, d("2030-10-25")), CyEntry(CyType.HIM, d("2030-10-26")))
        val s = set().withHealth(mapOf("conditions" to "choroba A, choroba B", "labs" to "wynik X")); val a = at(e, d("2031-10-22"), s)
        assertEquals(listOf(2, 1, 1, 50), a.intimacy().let { listOf(it.sex, it.secured, it.solo, it.pct) })
        assertTrue(a.months().first { it.month.toString() == "2030-09" }.bleed >= 5)
        val lanes = a.lanes()
        assertEquals(uneven.size + 1, lanes.size); assertTrue(lanes.last().open); assertEquals(33 - 14 - 5..33 - 14 + 1, lanes[0].win); assertEquals(8, lanes[0].events[0].day)
        assertTrue(at(e + CyEntry(CyType.START, d("2031-12-01")), a.today).lanes().all { it.length >= 1 }, "początek okresu w przyszłości")
        val plain = a.brief(); val full = a.brief(withSex = true)
        assertTrue("Choroby: choroba A, choroba B" in plain && "Morfologia / ferrytyna: wynik X" in plain && "STRAW+10" in plain && Regex("[Tt]rendu? długości cykli") in plain)
        assertFalse(Regex("stosunk|zabezpiecz|intymn|protected|\\bsex\\b", RegexOption.IGNORE_CASE).containsMatchIn(plain))
        assertTrue("wpisów: ${e.size - 4} " in plain, "liczba wpisów nie zdradza intymnych")
        assertTrue("## Stosunki" in full && "2030-09-22: stosunek" in full)
        for (t in listOf(plain, full)) assertFalse(Regex("solo|masturb|him\\b", RegexOption.IGNORE_CASE).containsMatchIn(t))
    }

    @Test fun savingADayKeepsTheImportedSoloTypeAndUnknownEntries() {
        val day = d("2031-05-01"); val base = listOf(CyEntry(CyType.SOLO, day), CyEntry("custom_thing", day))
        assertEquals(setOf(CyType.SOLO, "custom_thing", CyType.SPOT), CyLog.save(base, day, CyDay(solo = true, soloType = CyType.SOLO, spot = true)).map { it.type }.toSet())
        assertTrue(CyLog.toggle(base.take(1), day, CyType.HIM).isEmpty(), "solo przełącza oba typy")
    }
}
