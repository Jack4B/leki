package pl.asystent.leki.core

import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CyTextTest {
    private val first = LocalDate.of(2030, 1, 1)
    private fun starts(vararg gaps: Int): List<CyEntry> {
        var d = first; val out = ArrayList<CyEntry>()
        fun add() { out += CyEntry(CyType.START, d); out += CyEntry(CyType.END, d.plusDays(4)) }
        add(); gaps.forEach { d = d.plusDays(it.toLong()); add() }
        return out
    }
    private fun at(day: Int, extra: List<CyEntry> = emptyList(), settings: CySettings = CySettings(), vararg gaps: Int): CyAnalysis {
        val e = starts(*gaps); val last = e.filter { it.type == CyType.START }.maxOf { it.date }
        return CyAnalysis(CyDb(e + extra, settings = settings), last.plusDays(day - 1L))
    }
    private val regular = intArrayOf(28, 28, 29, 28, 27, 28, 28)

    @Test fun savingKeepsSettingsAndUnknownEntries() {
        val text = """{"entries":[{"type":"okrzyk","date":"2030-01-02","id":7},{"type":"flow","date":"2030-01-01","value":3}],"cycles":{"a":1},"settings":{"ageBand":"42-45","obce":"zostaje","health":{"meds":"Lek A"}}}"""
        val db = CyDb.parse(text)
        assertEquals("42-45", db.settings.ageBand); assertEquals("Lek A", db.settings.health("meds"))
        val again = CyDb.parse(db.withEntries(CyLog.save(db.entries, LocalDate.of(2030, 1, 2), CyDay(sex = true))).encode())
        assertEquals(listOf("flow", "okrzyk", "sex"), again.entries.map { it.type }.sorted())
        assertTrue("\"obce\":\"zostaje\"" in again.encode() && "\"cycles\":{\"a\":1}" in again.encode())
        assertTrue(Cykl.isDb(again.encode()))
    }

    @Test fun removingTheLastEntryDoesNotDropSettings() {
        val s = CySettings().with("lutealDays", JsonPrimitive(13)).withHealth(mapOf("tsh" to " 2,1 "))
        val db = CyDb.parse(CyDb(emptyList(), settings = s).encode())
        assertEquals(13, db.settings.lutealDays); assertEquals("2,1", db.settings.health("tsh")); assertTrue(db.entries.isEmpty())
        assertEquals(0, CyDb.parse("").entries.size); assertEquals(0, CyDb.parse("nie json").entries.size)
    }

    @Test fun editKeepsUnreadableTextAsPreviousVersionAndRefusesHugeResults() {
        val add = { d: CyDb -> d.withEntries(CyLog.toggle(d.entries, first, CyType.START)) }
        val c = Cykl.edit(CyklData("uszkodzone", "dawne"), add)!!
        assertEquals("uszkodzone", c.prev); assertEquals(1, CyDb.parse(c.db).entries.size)
        assertEquals("dawne", Cykl.edit(CyklData(c.db, "dawne"), add)!!.prev)
        assertNull(Cykl.edit(CyklData()) { d -> d.withEntries(listOf(CyEntry(CyType.NOTE, first, text = "x".repeat(Cykl.MAX_CHARS)))) })
    }

    @Test fun oddSettingsFallBackToDefaults() {
        val s = CySettings().with("lutealDays", JsonPrimitive("x")).with("mode", JsonPrimitive("obcy")).with("averageCycleLength", JsonPrimitive(900))
        assertEquals(Triple(14, CyMode.Normal, 29), Triple(s.lutealDays, s.mode, s.averageCycleLength))
    }

    @Test fun protectionImpliesIntercourseAndGoesAwayWithIt() {
        val d = first; val a = CyLog.toggle(emptyList(), d, CyType.PROT)
        assertTrue(CyLog.day(a, d).let { it.sex && it.prot })
        assertTrue(CyLog.day(CyLog.toggle(a, d, CyType.SEX), d).isEmpty)
        assertTrue(CyLog.day(CyLog.save(emptyList(), d, CyDay(prot = true)), d).sex)
    }

    @Test fun ranges() {
        assertEquals("25–29 mar", CyText.rangeShort(LocalDate.of(2030, 3, 25), LocalDate.of(2030, 3, 29)))
        assertEquals("28 lut – 3 mar", CyText.rangeShort(LocalDate.of(2030, 2, 28), LocalDate.of(2030, 3, 3)))
        assertEquals("9–17 marca", CyText.range(LocalDate.of(2030, 3, 9), LocalDate.of(2030, 3, 17)))
        assertEquals("28 lutego – 3 marca", CyText.range(LocalDate.of(2030, 2, 28), LocalDate.of(2030, 3, 3)))
        assertEquals("12 marca", CyText.range(LocalDate.of(2030, 3, 12), LocalDate.of(2030, 3, 12)))
    }

    @Test fun curveCoversTheCycleWithTheNextPeriodAndPeaksBeforeOvulation() {
        val a = at(12, gaps = regular); val c = CyText.curve(a)
        assertEquals(a.hist.lastStart, c.first().date); assertEquals(1, c.first().no)
        assertTrue(c.last().info.predBleed && a.today < c.last().date)
        assertTrue(c.all { it.chance in 0.0..1.0 })
        val top = c.maxBy { it.chance }; assertTrue(top.no in 11..15, "szczyt w dniu ${top.no}")
        assertTrue(c[11].tip.head.startsWith("dziś, ")); assertEquals("12. dzień", c[11].tip.value)
    }

    @Test fun windowInProgressKeepsItsBeginning() {
        // to samo okno oglądane przed jego początkiem i w środku
        val before = CyText.window(at(6, gaps = regular)); val inside = CyText.window(at(14, gaps = regular))
        assertEquals("trwa", inside[1]); assertEquals(before[0].substringBefore('–'), inside[0].substringBefore('–')); assertEquals(before[2], inside[2])
    }

    @Test fun curveReachesTodayWhenThePeriodIsLate() {
        val a = at(41, gaps = regular); val c = CyText.curve(a)
        assertTrue(c.last().date >= a.today)
        assertTrue("poza własnym typowym zakresem" in CyText.sentence(a)); assertTrue(CyText.overdueHint(a) != null)
        val neg = at(41, listOf(CyEntry(CyType.TEST, a.today, result = "neg")), gaps = regular)
        assertNull(CyText.overdueHint(neg))
    }

    @Test fun statesAndModes() {
        assertEquals(CyState.Empty, CyText.state(CyAnalysis(CyDb(), first))); assertTrue(CyText.curve(CyAnalysis(CyDb(), first)).isEmpty())
        assertEquals(CyState.Ready, CyText.state(at(91, gaps = regular))); assertEquals(CyState.Stale, CyText.state(at(92, gaps = regular)))
        val pause = at(12, settings = CySettings().with("mode", JsonPrimitive("pause")), gaps = regular)
        assertTrue("wyłączone" in CyText.sentence(pause)); assertEquals("—", CyText.nextPeriod(pause)[0]); assertEquals("—", CyText.window(pause)[0])
        assertTrue(CyText.curve(pause).all { it.chance == 0.0 })
        val horm = at(12, settings = CySettings().with("mode", JsonPrimitive("hormonal")), gaps = regular)
        assertTrue(CyText.nextPeriod(horm)[0] != "—"); assertFalse(CyText.notes(horm).any { "Metoda kalendarzowa" in it })
    }

    @Test fun dayDescriptions() {
        val a = at(12, gaps = regular); val last = a.hist.lastStart!!
        assertEquals("1. dzień cyklu, okres", CyText.dayInfo(a, last))
        assertTrue("okna płodnego" in CyText.dayInfo(a, last.plusDays(12)))
        assertEquals("", CyText.dayInfo(a, first.minusDays(40)))
        assertEquals("początek okresu, obfitość 3 z 5, ból 2 z 10, test LH dodatni", CyText.saved(CyDay(start = true, flow = 3, pain = 2, lh = true)))
        assertEquals("", CyText.saved(CyDay()))
    }

    @Test fun chartTexts() {
        val a = at(5, gaps = intArrayOf(28, 28, 45))
        assertEquals(listOf("o 17 dni dłuższy niż poprzedni", "poza typowym zakresem 24–38 dni"), CyText.cycleTip(a, 2).lines)
        assertEquals("28 dni", CyText.cycleTip(a, 0).value)
        assertEquals("od 28 do 45 dni", CyText.lengths(a.hist.cycles, a.trend)); assertEquals("wszystkie po 28 dni", CyText.lengths(a.hist.cycles.take(2), a.trend))
        val ax = CyText.axes(a.figo); assertEquals(listOf<Boolean?>(true, null, true, true), ax.map { it.ok })
        assertTrue("Za mało cykli" in CyText.trend(a.trend))
    }

    @Test fun reportNeverMentionsSoloAndIntercourseOnlyOnRequest() {
        val d = first.plusDays(3)
        val a = at(12, listOf(CyEntry(CyType.HIM, d), CyEntry(CyType.SEX, d), CyEntry(CyType.PROT, d)), gaps = regular)
        assertFalse("stosun" in a.brief()); assertTrue("- $d: stosunek" in a.brief(true)); assertFalse("solo" in a.brief(true).lowercase())
        assertEquals(at(12, gaps = regular).brief(), a.brief())
    }
}
