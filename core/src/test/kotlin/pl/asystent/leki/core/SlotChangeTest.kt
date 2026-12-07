package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Zmiana pory dawkowania (np. nowa pora „przed jedzeniem” zamiast śniadania) i usunięcie pory nie mogą dublować dawek
 * ani zmieniać wstecz zapasu i historii. Dane zmyślone, daty w 2030 r.
 */
class SlotChangeTest {
    private val today = LocalDate.of(2030, 3, 14)
    private val now = LocalDateTime.of(today, LocalTime.of(9, 30))
    private val start = today.minusDays(20)
    private val slots = Defaults.slots() + Slot("pre", "Przed jedzeniem", LocalTime.of(7, 0))

    private fun med(id: String, name: String, bp: Boolean = false) =
        Med(id, name, phases = listOf(Phase(start, mapOf("morning" to 1.0, "night" to 1.0), Defaults.allDow)), bpRelated = bp)

    private fun base(): AppState {
        val a = med("a", "Lek A", bp = true).withStockLeft(AppState(), 30.0, start)
        return AppState(created = start, slots = slots, meds = listOf(a, med("b", "Lek B")))
    }

    private fun taken(s: AppState, d: LocalDate, vararg kt: Pair<String, LocalTime>): AppState =
        s.updateDay(d) { r -> r.copy(taken = r.taken + kt.map { it.first }, times = r.times + kt) }

    private fun edit(s: AppState, from: LocalDate, doses: Map<String, Double>): AppState {
        val m = s.med("a")!!
        val e = MedEdit(
            id = m.id, name = m.name, substance = "", note = "", unit = m.unit, timerMin = 0, mmol = 0.0, end = null,
            from = from, doses = doses, dow = Defaults.allDow, stockLeft = s.stockLeft(m, today), stockEdited = false,
            today = today, bpRelated = m.bpRelated,
        )
        return (s.saveMed(e) as MedSave.Ok).state
    }

    private val moved = mapOf("pre" to 1.0, "night" to 1.0)

    /** Dane zapisane przed poprawką: dziś stara pora i nowa pora odhaczone dla tej samej dawki. */
    private fun legacyDuplicate(): AppState {
        val s = base().copy(meds = base().meds.map { it.upsertPhase(today, moved, Defaults.allDow) })
        return taken(s, today, "a|morning" to LocalTime.of(6, 45), "a|pre" to LocalTime.of(7, 0))
    }

    @Test fun `stara pora po zmianie planu nie dubluje dawki na wykresie ani przy cisnieniu`() {
        val s = legacyDuplicate().copy(bp = listOf(Bp("p1", today, LocalTime.of(7, 20), 128, 80, 66)))
        assertTrue(s.isPlannedDose(today, "a|pre"))
        assertFalse(s.isPlannedDose(today, "a|morning"), "pora wypadła z planu od dziś")
        assertTrue(s.isPlannedDose(today.minusDays(1), "a|morning"), "wczoraj obowiązywał stary plan")
        assertEquals(listOf("a|pre"), s.plannedTaken(today))

        val ev = WatchTimeline.events(s, today.atStartOfDay(), today.plusDays(1).atStartOfDay()).filter { it.kind == TimelineEvent.Kind.Dose }
        assertEquals(listOf(LocalTime.of(7, 0)), ev.map { it.at.toLocalTime() })
        assertEquals(1, BpChart.doses(s, today.atStartOfDay(), today.plusDays(1).atStartOfDay()).first.size)
        assertEquals(listOf("pre"), BpMedLink.find(s, s.bp.single()).map { it.slotId })
        // zapas i plan dnia liczą tylko dawkę z planu
        assertEquals(1.0, s.takenUnits(s.med("a")!!, today, today))
        assertEquals(1, s.dayStats(today).n)
    }

    @Test fun `zmiana pory od dzis przenosi dzisiejsze odhaczenie z godzina`() {
        val s0 = taken(base(), today, "a|morning" to LocalTime.of(6, 45), "b|morning" to LocalTime.of(8, 5))
        val left = s0.stockLeft(s0.med("a")!!, today)
        val s = edit(s0, today, moved)
        val r = s.day(today)
        assertEquals(setOf("a|pre", "b|morning"), r.taken)
        assertEquals(LocalTime.of(6, 45), r.times["a|pre"])
        assertNull(r.times["a|morning"])
        assertEquals(left, s.stockLeft(s.med("a")!!, today), "zapas bez zmian")
        assertEquals(2, s.dayStats(today).n, "dawka nadal odhaczona, nic nie wygląda na pominięte")
    }

    @Test fun `gdy nowa pora jest juz odhaczona stary wpis znika`() {
        val clash = taken(base(), today, "a|morning" to LocalTime.of(6, 45), "a|pre" to LocalTime.of(7, 0))
        val r = edit(clash, today, moved).day(today)
        assertEquals(setOf("a|pre"), r.taken)
        assertEquals(mapOf("a|pre" to LocalTime.of(7, 0)), r.times, "zostaje godzina z nowej pory")
        // ponowny zapis tego samego planu na danych z duplikatem sprzed poprawki niczego nie rusza (plan się nie zmienia)
        val dup = legacyDuplicate()
        assertEquals(dup, dup.moveMarksToNewSlots(dup.med("a")!!, dup.med("a")!!, today, today).first)
    }

    @Test fun `zmiana od daty wstecz przenosi historie i nie zmienia zapasu ani przestrzegania`() {
        var s0 = taken(base(), today.minusDays(5), "a|morning" to LocalTime.of(7, 55))
        for (i in 1..3) s0 = taken(s0, today.minusDays(i.toLong()), "a|morning" to LocalTime.of(6, 50), "a|night" to LocalTime.of(22, 0))
        s0 = s0.skipDose(today.minusDays(4), "a|morning", "Zapomniałem", "")
        val left = s0.stockLeft(s0.med("a")!!, today)
        val from = today.minusDays(4)
        val s = edit(s0, from, moved)
        for (i in 1..3) {
            val d = today.minusDays(i.toLong())
            assertEquals(setOf("a|pre", "a|night"), s.day(d).taken)
            assertTrue(s.dayStats(d).items.filter { it.med.id == "a" }.all { it.key in s.day(d).taken }, "dzień $d: lek A nadal przyjęty")
        }
        assertTrue("a|pre" in s.day(from).skipped && "a|morning" !in s.day(from).skipped, "pominięcie też przeniesione")
        assertEquals(setOf("a|morning"), s.day(from.minusDays(1)).taken, "dni sprzed zmiany nietknięte")
        assertEquals(left, s.stockLeft(s.med("a")!!, today))
    }

    @Test fun `zmiana samej dawki albo leku bez odhaczen niczego nie przenosi`() {
        val s0 = taken(base(), today, "a|morning" to LocalTime.of(8, 0))
        val s = edit(s0, today, mapOf("morning" to 2.0, "night" to 1.0))
        assertEquals(s0.days, s.days)
        // przyszła zmiana planu nie rusza dzisiejszych odhaczeń
        assertEquals(s0.days, edit(s0, today.plusDays(1), moved).days)
    }

    @Test fun `usunieta pora bez zastepstwa zostaje w zapisie dnia ale nie jest dawka`() {
        val s0 = taken(base(), today, "a|morning" to LocalTime.of(8, 0), "a|night" to LocalTime.of(22, 0))
        val s = edit(s0, today, mapOf("night" to 1.0))
        assertTrue("a|morning" in s.day(today).taken, "zapis zostaje (np. do cofnięcia zmiany)")
        assertEquals(listOf("a|night"), s.plannedTaken(today))
        assertEquals(1, WatchTimeline.events(s, today.atStartOfDay(), today.plusDays(1).atStartOfDay()).size)
    }

    @Test fun `usuniecie pory dnia nie zmienia wstecz zapasu ani historii`() {
        var s0 = base()
        for (i in 0..2) s0 = taken(s0, today.minusDays(i.toLong()), "a|morning" to LocalTime.of(8, 0))
        val left = s0.stockLeft(s0.med("a")!!, today)
        val s = s0.deleteSlot("morning")!!
        val m = s.med("a")!!
        assertEquals(left, s.stockLeft(m, today), "odhaczone dawki z usuniętej pory nadal zmniejszają zapas")
        assertTrue(s.scheduleFor(today).none { it.slot.id == "morning" }, "od teraz pory nie ma w planie")
        assertEquals(3, WatchTimeline.events(s, today.minusDays(2).atStartOfDay(), today.plusDays(1).atStartOfDay()).size, "przyjęte dawki zostają na wykresie")
        // prognoza zapasu liczy już tylko pozostałe pory (1 tabl. dziennie wieczorem)
        assertEquals(1.0, s.scheduleFor(today.plusDays(1)).filter { it.med.id == "a" }.sumOf { it.dose })
    }

    @Test fun `nowy lek nie przenosi niczego`() {
        val e = MedEdit(
            id = null, name = "Lek N", substance = "", note = "", unit = "tabl.", timerMin = 0, mmol = 0.0, end = null,
            from = today, doses = mapOf("pre" to 1.0), dow = Defaults.allDow, today = today,
        )
        val s0 = taken(base(), today, "a|morning" to LocalTime.of(8, 0))
        assertEquals(s0.days, (s0.saveMed(e) as MedSave.Ok).state.days)
    }
}
