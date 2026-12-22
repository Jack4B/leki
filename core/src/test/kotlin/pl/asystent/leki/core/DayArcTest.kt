package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Łuk dnia. Dane zmyślone, daty 2030. */
class DayArcTest {
    private val today = LocalDate.of(2030, 3, 12)
    private val slots = listOf(
        Slot("rano", "Śniadanie", LocalTime.of(8, 0)), Slot("obiad", "Obiad", LocalTime.of(14, 0)),
        Slot("wieczor", "Kolacja", LocalTime.of(19, 0)), Slot("noc", "Przed snem", LocalTime.of(22, 0)),
    )
    private fun med(id: String, vararg slot: String) = Med(id, "Lek $id", phases = listOf(Phase(today.minusDays(5), slot.associateWith { 1.0 }, Defaults.allDow)))
    private val s = AppState(created = today.minusDays(5), slots = slots, meds = listOf(med("A", "rano", "wieczor"), med("B", "obiad"), med("C", "wieczor"), med("D", "rano"), med("E", "noc")), settings = Settings(lateMin = 60))
    private fun AppState.take(d: LocalDate, vararg k: String) = k.fold(this) { a, x -> a.toggleDose(d, x, d, d.atTime(9, 0)) }
    private fun at(h: Int, m: Int) = h * 60 + m

    @Test fun `poludnie po sniadaniu, nastepny obiad`() {
        val a = s.take(today, "A|rano", "D|rano").dayArc(today, today, at(12, 10))
        assertEquals(listOf(ArcState.Done, ArcState.Next, ArcState.Open, ArcState.Open), a.nodes.map { it.state })
        assertEquals("Obiad za 1 godz. 50 min", a.status)
        assertEquals(2 to 6, a.taken to a.total)
        assertEquals((at(12, 10) - 360) / 1080.0, a.now!!, 1e-9)
        assertEquals(a.now!!, a.fill)
        assertTrue(!a.warn && a.nodes[0].pos < a.now!! && a.now!! < a.nodes[1].pos)
        assertTrue(a.description.startsWith("08:00 Śniadanie: komplet; 14:00 Obiad: następna pora, do wzięcia 1"), a.description)
    }

    @Test fun `spoznienie ma pierwszenstwo, w porze i w granicy tolerancji jest teraz`() {
        val x = s.take(today, "A|rano", "D|rano", "B|obiad")
        val late = x.dayArc(today, today, at(20, 20))
        assertEquals(ArcState.Late, late.nodes[2].state)
        assertEquals(ArcState.Next, late.nodes[3].state)
        assertEquals("Spóźnienie: Kolacja, 1 godz. 20 min", late.status)
        assertTrue(late.warn)
        assertEquals("Teraz: Kolacja", x.dayArc(today, today, at(19, 0)).status)
        assertEquals("Teraz: Kolacja", x.dayArc(today, today, at(20, 0)).status, "60 min to jeszcze nie spóźnienie")
        assertEquals("Teraz: Kolacja", x.copy(settings = Settings(lateMin = 0)).dayArc(today, today, at(23, 0)).status, "wyłączone spóźnienia")
    }

    @Test fun `koniec dnia, pominiecia, inne dni i pusty plan`() {
        val all = arrayOf("A|rano", "D|rano", "B|obiad", "A|wieczor", "C|wieczor", "E|noc")
        assertEquals("Wszystkie dawki wzięte", s.take(today, *all).dayArc(today, today, at(22, 30)).status)
        val sk = s.take(today, *all.dropLast(1).toTypedArray()).skipDose(today, "E|noc", "Inny powód", "").dayArc(today, today, at(22, 30))
        assertEquals("Wszystko odnotowane, pominięte: 1", sk.status)
        assertEquals(ArcState.Skipped, sk.nodes.last().state)
        val y = today.minusDays(1)
        val past = s.take(y, "A|rano").dayArc(y, today, at(12, 0))
        assertNull(past.now); assertEquals(1.0, past.fill)
        assertEquals("Bez odhaczenia: 5", past.status); assertTrue(past.warn && past.nodes.all { it.state == ArcState.Missed })
        val fut = s.dayArc(today.plusDays(1), today, at(12, 0))
        assertEquals("Zaplanowane dawki: 6", fut.status); assertEquals(0.0, fut.fill); assertTrue(!fut.warn && fut.nodes.all { it.state == ArcState.Open })
        assertEquals("Brak dawek w planie", AppState().dayArc(today, today, at(12, 0)).status)
    }

    @Test fun `punkty nie nachodza na siebie i nie wychodza poza luk`() {
        for (raw in listOf(listOf(0.1, 0.11, 0.12, 0.5), listOf(0.9, 0.97, 0.99, 1.0), listOf(0.0, 0.0), List(20) { 0.5 })) {
            val p = DayArc.spread(raw)
            val gap = minOf(DayArc.MIN_GAP, 0.94 / (raw.size - 1))
            assertTrue(p.zipWithNext().all { (a, b) -> b - a >= gap - 1e-9 }, "$raw -> $p")
            assertTrue(p.all { it in -1e-9..1.0 }, "$raw -> $p")
        }
        assertEquals(listOf(0.2, 0.6), DayArc.spread(listOf(0.2, 0.6)), "odległe punkty bez zmian")
        val early = s.copy(slots = slots.map { if (it.id == "rano") it.copy(time = LocalTime.of(4, 30)) else it }).dayArc(today, today, at(12, 0))
        assertTrue(early.nodes.first().pos in 0.0..0.05, "pora przed 6:00 mieści się na początku łuku")
        assertEquals("45 min", durationText(45)); assertEquals("2 godz.", durationText(120))
    }
}
