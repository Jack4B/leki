package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Treść widżetów. Dane zmyślone, daty 2030. */
class WidgetsTest {
    private val today = LocalDate.of(2030, 3, 12)
    private val slots = listOf(
        Slot("rano", "Rano", LocalTime.of(8, 0)), Slot("pol", "Południe", LocalTime.of(13, 0)),
        Slot("wiecz", "Wieczór", LocalTime.of(20, 0)), Slot("noc", "Na noc", LocalTime.of(22, 0)),
    )
    private fun med(id: String, vararg slot: String) = Med(id, "Lek $id", phases = listOf(Phase(today.minusDays(5), slot.associateWith { 1.0 }, Defaults.allDow)))
    private val s = AppState(
        created = today.minusDays(5), slots = slots, settings = Settings(lateMin = 60),
        meds = listOf(med("A", "rano", "wiecz"), med("B", "rano"), med("C", "pol", "wiecz"), med("D", "wiecz"), med("E", "noc")),
    )
    private fun at(h: Int, m: Int): LocalDateTime = today.atTime(h, m)
    private fun AppState.mark(slot: String, h: Int, m: Int = 0) = markSlot(today, slot, today, at(h, m))
    private fun tick(slot: String, vararg keys: String, h: Int, m: Int) = WidgetTick(today, slot, keys.toList(), at(h, m))

    @Test fun `pora teraz ma przycisk i nie zdradza nazw`() {
        val w = Widgets.doses(s.mark("rano", 8), at(13, 5))
        assertEquals(WidgetMood.Slot, w.mood)
        assertEquals("Południe, 13:00", w.title)
        assertEquals("teraz, 1 lek", w.sub)
        assertEquals("1 lek, dziś 1 z 4 pór", w.subBar)
        assertEquals("teraz, dziś 1 z 4 pór", w.subBig)
        assertEquals("13:00" to "Południe, 1 lek", w.small to w.subSmall)
        assertEquals("pol", w.takeSlot); assertEquals("pol", w.focusId)
        assertEquals(listOf("2 leki, wzięte", "1 lek, teraz", "3 leki", "1 lek"), w.rows.map { it.detail })
        assertEquals(listOf(WidgetAction.None, WidgetAction.Take, WidgetAction.None, WidgetAction.None), w.rows.map { it.action })
        val all = w.toString()
        assertFalse("Lek A" in all || "Lek C" in all, all)
    }

    @Test fun `nazwy i imie tylko na zyczenie`() {
        val w = Widgets.doses(s.mark("rano", 8), at(13, 5), WidgetOptions(names = true, person = true), who = "Osoba A")
        assertEquals("Osoba A: teraz, Lek C 1 " + s.meds[2].unit, w.sub)
        assertTrue(w.rows[0].detail.startsWith("Lek A 1 "), w.rows[0].detail)
        assertFalse("Osoba" in Widgets.doses(s, at(13, 5), who = "Osoba A").sub)
    }

    @Test fun `daleka pora nie ma przycisku, godzine przed juz tak`() {
        val x = s.mark("rano", 8).mark("pol", 13)
        val far = Widgets.doses(x, at(18, 59))
        assertEquals("następna pora, 3 leki", far.sub); assertNull(far.takeSlot); assertNull(far.focusId)
        assertEquals(19 * 60, far.refreshAt)
        val soon = Widgets.doses(x, at(19, 0))
        assertEquals("niedługo, 3 leki", soon.sub); assertEquals("wiecz", soon.takeSlot)
        assertEquals(WidgetAction.Take, soon.rows[2].action); assertEquals(WidgetAction.None, soon.rows[3].action)
    }

    @Test fun `spoznienie i pierwszenstwo ostatniej minionej pory`() {
        val x = s.mark("rano", 8)
        val late = Widgets.doses(x, at(14, 20))
        assertEquals(WidgetMood.Late, late.mood); assertEquals("Południe czeka", late.title); assertEquals("od 13:00, spóźnione, 1 lek", late.sub)
        // zaległe rano nie zasłania południa, a po jego odhaczeniu wraca
        assertEquals("pol", Widgets.doses(s, at(13, 0)).takeSlot)
        assertEquals("rano", Widgets.doses(s, at(12, 30)).takeSlot)
        assertEquals("rano", Widgets.doses(s.mark("pol", 13), at(13, 10)).takeSlot)
        // próg spóźnienia wyłączony: nigdy nie jest spóźnione
        assertEquals("teraz, 1 lek", Widgets.doses(x.copy(settings = Settings(lateMin = 0)), at(16, 0)).sub)
    }

    @Test fun `cofniecie tylko po odhaczeniu z widzetu`() {
        val x = s.mark("rano", 8).mark("pol", 13, 5)
        val t = tick("pol", "C|pol", h = 13, m = 5)
        val w = Widgets.doses(x, at(13, 6), ticks = listOf(t))
        assertEquals("pol" to "Południe", w.undoSlot to w.undoName)
        assertNull(w.takeSlot)
        assertEquals(listOf(WidgetAction.None, WidgetAction.Undo), w.rows.take(2).map { it.action })
        assertEquals(13 * 60 + 21, w.refreshAt)
        // po kwadransie duży przycisk znika, ale wiersz dużego widżetu nadal można cofnąć
        val later = Widgets.doses(x, at(13, 21), ticks = listOf(t))
        assertNull(later.undoSlot); assertEquals(WidgetAction.Undo, later.rows[1].action)
        // cofnięte w aplikacji, z innego dnia albo przy wyłączonym odhaczaniu: nie ma czego cofać
        assertNull(Widgets.doses(x.unmarkDoses(today, listOf("C|pol")), at(13, 6), ticks = listOf(t)).undoSlot)
        assertNull(Widgets.doses(x, at(13, 6), ticks = listOf(t.copy(date = today.minusDays(1)))).undoSlot)
        val off = Widgets.doses(x, at(13, 6), WidgetOptions(tick = false), listOf(t))
        assertNull(off.undoSlot); assertTrue(off.rows.all { it.action == WidgetAction.None })
        assertNull(Widgets.doses(s, at(13, 6), WidgetOptions(tick = false)).takeSlot)
    }

    @Test fun `koniec dnia, dzien bez lekow i brak planu`() {
        val x = s.mark("rano", 8).mark("pol", 13).mark("wiecz", 20)
        val done = Widgets.doses(x.mark("noc", 22), at(22, 5))
        assertEquals(WidgetMood.Done, done.mood); assertEquals("4 z 4 pór wzięte", done.sub)
        assertEquals("odnotowane, pominięte dawki: 1", Widgets.doses(x.skipDose(today, "E|noc", "", ""), at(22, 5)).sub)
        val later = s.copy(meds = listOf(Med("A", "Lek A", phases = listOf(Phase(today.plusDays(1), mapOf("rano" to 1.0), Defaults.allDow)))))
        assertEquals("następna dawka jutro o 08:00", Widgets.doses(later, at(10, 0)).sub)
        assertEquals("brak dawek w planie", Widgets.doses(s.copy(meds = emptyList()), at(10, 0)).sub)
        assertEquals(Widgets.DAY, Widgets.doses(s.copy(meds = emptyList()), at(10, 0)).refreshAt)
    }

    @Test fun `chwile odswiezania`() {
        val n = s.mark("rano", 8).dayArc(today, today, 0).nodes
        assertEquals(12 * 60, Widgets.refreshAt(n, 60, 11 * 60 + 45))
        assertEquals(14 * 60 + 1, Widgets.refreshAt(n, 60, 14 * 60))
        assertEquals(13 * 60 + 10, Widgets.refreshAt(n, 60, 13 * 60 + 2, 13 * 60 + 10))
        assertEquals(Widgets.DAY, Widgets.refreshAt(n, 60, 23 * 60 + 40))
    }

    @Test fun `cisnienie bez wyniku, z wynikiem i ukryty modul`() {
        val x = s.copy(bp = listOf(Bp("1", today.minusDays(1), LocalTime.of(20, 10), 122, 78, null), Bp("2", today.minusDays(2), LocalTime.of(8, 0), 130, 82, null)))
        val hidden = Widgets.bp(x, today, false)
        assertEquals("Ostatni pomiar wczoraj 20:10", hidden.sub); assertNull(hidden.value); assertTrue(hidden.sys.isEmpty())
        val shown = Widgets.bp(x, today, true)
        assertEquals("122/78" to "wczoraj 20:10", shown.value to shown.sub); assertEquals(listOf(130.0, 122.0), shown.sys)
        assertEquals("Brak pomiarów", Widgets.bp(s, today, true).sub)
        assertFalse(Widgets.bp(x.copy(settings = Settings(bpOn = false)), today, true).canAdd)
        assertFalse(Widgets.bp(null, today, true).canAdd)
    }

    @Test fun `linia ma wspolna skale i nie rozciaga drobnych wahan`() {
        val p = Widgets.spark(listOf(120.0, 123.0), listOf(120.0, 123.0))
        assertEquals(listOf(0f, 1f), p.map { it.first }); assertTrue(p.all { it.second in 0.4f..0.6f })
        assertEquals(1f, Widgets.spark(listOf(120.0), listOf(120.0)).single().first)
        assertTrue(Widgets.spark(emptyList(), emptyList()).isEmpty())
    }
}
