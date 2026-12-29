package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Koniec zapasu kończy lek (na życzenie) i odhaczanie „O czasie”. Dane zmyślone, daty 2030. */
class EmptyStockTest {
    private val today = LocalDate.of(2030, 9, 12)
    private fun at(h: Int, m: Int = 0) = LocalDateTime.of(today, LocalTime.of(h, m))
    private val morning = "a|morning"
    private val dinner = "a|dinner"

    /** Lek A: 1 kapsułka rano i 1 wieczorem, zostały [left] sztuki; Lek B bez śledzenia zapasu. */
    private fun state(left: Double, stop: Boolean, prn: Boolean = false): AppState {
        val a = Med("a", "Lek A", unit = "kaps.", phases = listOf(Phase(today.minusDays(10), if (prn) emptyMap() else mapOf("morning" to 1.0, "dinner" to 1.0), Defaults.allDow)), stopEmpty = stop, prn = prn)
        val b = Med("b", "Lek B", phases = listOf(Phase(today.minusDays(10), mapOf("morning" to 1.0), Defaults.allDow)))
        val s = AppState(created = today.minusDays(10), meds = listOf(a, b), settings = Settings(lateMin = 60, stockWarnDays = 7), lastBackup = today)
        return s.copy(meds = listOf(a.withStockLeft(s, left, today), b))
    }
    private fun AppState.keys(d: LocalDate) = scheduleFor(d).map { it.key }
    private fun edit(s: AppState, stock: Double?, day: LocalDate, stop: Boolean = true, from: LocalDate = s.meds[0].phases.first().from) = s.meds[0].let { m ->
        (s.saveMed(MedEdit(m.id, m.name, "", "", m.unit, 0, 0.0, m.end, from, mapOf("morning" to 1.0, "dinner" to 1.0), Defaults.allDow,
            stockLeft = stock, stockEdited = stock != s.stockLeft(m, day), today = day, stopEmpty = stop)) as MedSave.Ok).state
    }

    @Test fun `ostatnia kapsulka konczy lek, cofniecie go przywraca`() {
        val s = state(1.0, stop = true)
        assertNull(s.meds[0].emptyOn)
        val done = s.toggleDose(today, morning, today, at(8))
        assertEquals(today, done.meds[0].emptyOn)
        assertEquals(today, done.meds[0].lastDay)
        // wieczornej dawki nie ma już skąd wziąć; poranna, odhaczona, zostaje na liście
        assertEquals(listOf(morning, "b|morning"), done.keys(today))
        assertEquals(listOf("b|morning"), done.keys(today.plusDays(1)))
        assertEquals(1, done.dayStats(today).n)
        // cofnięcie z listy, z komunikatu i wyczyszczenie dnia
        assertEquals(s, done.toggleDose(today, morning, today, at(9)))
        assertEquals(s, done.unmarkDoses(today, listOf(morning)))
        assertEquals(s, done.resetDay(today))
        // pominięcie dawki też oddaje kapsułkę
        assertNull(done.skipDose(today, morning, "", "").meds[0].emptyOn)
    }

    @Test fun `domyslnie lek zostaje w planie, a karta pyta co dalej`() {
        val s = state(1.0, stop = false).toggleDose(today, morning, today, at(8))
        assertTrue(dinner in s.keys(today) && morning in s.keys(today.plusDays(1)), "pomyłka w liczbie nie może ukryć leku")
        assertTrue(s.isOutOfStock(s.meds[0], today))
        val t = s.todoItems(today, 9 * 60).single { it.kind == TodoKind.Stock }
        assertTrue(t.empty && t.urgent); assertEquals("Skończył się: Lek A", t.title)
        // „Zakończ lek” z karty: jeden dotyk, a „Cofnij” przywraca
        val ended = s.endWhenEmpty("a")
        assertEquals(today, ended.meds[0].lastDay)
        assertEquals(listOf("b|morning"), ended.keys(today.plusDays(1)))
        assertTrue(ended.todoItems(today, 9 * 60).none { it.kind == TodoKind.Stock })
        assertEquals(s, ended.keepWhenEmpty("a"))
    }

    @Test fun `zakonczenie po kilku dniach liczy sie od ostatniej wzietej dawki`() {
        val s = state(1.0, stop = false).toggleDose(today, morning, today, at(8))
        val later = s.endWhenEmpty("a")
        assertEquals(today, later.meds[0].emptyOn, "dni bez kapsułek nie są pominiętymi dawkami")
        // zapas wpisany jako 0 bez żadnej dawki: ostatni dzień to dzień przed wpisem
        assertEquals(today.minusDays(1), state(0.0, stop = false).endWhenEmpty("a").meds[0].emptyOn)
    }

    @Test fun `lek do wyczerpania nie prosi o zakup`() {
        val zone = ZoneId.of("Europe/Warsaw")
        fun stockAsked(s: AppState) = s.lowStock(today).isNotEmpty() to s.housekeepingReminders(zone, today.atTime(8, 0).atZone(zone).toInstant().toEpochMilli(), today).any { it.id == REMINDER_STOCK }
        assertEquals(true to true, stockAsked(state(2.0, stop = false)))
        assertEquals(false to false, stockAsked(state(2.0, stop = true)))
        val prn = state(1.0, stop = true, prn = true).logPrnDose(today, "a", LocalTime.of(9, 0), 1.0)
        assertEquals(today, prn.meds[0].emptyOn)
        assertFalse(prn.meds[0].isActive(today.plusDays(1)))
        assertNull(prn.stockForecast(prn.meds[0], today)!!.daysLeft)
        assertEquals(1.0, prn.deletePrnDose(today, prn.day(today).prn.single().id).let { it.stockLeft(it.meds[0], today) })
    }

    @Test fun `nowe opakowanie po przerwie nie robi z niej pominietych dawek`() {
        val s = state(1.0, stop = true).toggleDose(today, morning, today, at(8))
        val back = today.plusDays(5)
        val r = edit(s, 30.0, back)
        assertNull(r.meds[0].emptyOn)
        assertEquals(30.0, r.stockLeft(r.meds[0], back))
        for (i in 1L..4L) assertEquals(listOf("b|morning"), r.keys(today.plusDays(i)), "przerwa bez dawek")
        assertEquals(listOf(morning, "b|morning", dinner), r.keys(back))
        assertEquals(1, r.dayStats(today).n)
        // zmiana czegokolwiek bez nowego zapasu nie wznawia leku; uzupełnienie tego samego dnia nie tworzy przerwy
        assertEquals(today, edit(s, 0.0, back).meds[0].emptyOn)
        assertEquals(1, edit(s, 30.0, today).meds[0].phases.size)
        assertEquals(1, edit(s, 30.0, today.plusDays(1)).meds[0].phases.size)
        // przestawienie z powrotem na zwykły lek (bez liczenia zapasu) też wznawia
        val plain = edit(s, null, back)
        assertNull(plain.meds[0].lastDay); assertFalse(plain.meds[0].stopEmpty)
        assertTrue(morning in plain.keys(back) && morning !in plain.keys(back.minusDays(1)))
    }

    @Test fun `wznowienie leku zakonczonego data tez zostawia przerwe`() {
        val s = state(9.0, stop = false).let { x -> x.copy(meds = x.meds.map { if (it.id == "a") it.copy(end = today) else it }) }
        val m = s.meds[0]
        val r = (s.saveMed(MedEdit("a", m.name, "", "", m.unit, 0, 0.0, null, m.phases.first().from, m.phases.first().doses, Defaults.allDow, stockLeft = 9.0, today = today.plusDays(3))) as MedSave.Ok).state
        assertEquals(listOf("b|morning"), r.keys(today.plusDays(2)))
        assertTrue(morning in r.keys(today.plusDays(3)) && morning in r.keys(today))
    }

    @Test fun `data zakonczenia i koniec zapasu sa niezalezne`() {
        val plan = today.plusDays(20)
        val s = state(1.0, stop = true).let { x -> x.copy(meds = x.meds.map { if (it.id == "a") it.copy(end = plan) else it }) }.toggleDose(today, morning, today, at(8))
        assertEquals(today, s.meds[0].lastDay); assertEquals(plan, s.meds[0].end)
        assertEquals(plan, s.toggleDose(today, morning, today, at(9)).meds[0].lastDay)
    }

    @Test fun `kopia zapasowa zachowuje koniec leku, a stare pliki go nie maja`() {
        val s = state(1.0, stop = true).toggleDose(today, morning, today, at(8))
        val back = Backup.parseState(Backup.export(s))
        assertEquals(s.meds, back.meds)
        val plain = Backup.export(state(5.0, stop = false))
        assertFalse("stopEmpty" in plain || "emptyOn" in plain, "pola tylko wtedy, gdy są ustawione")
        // emptyOn bez włączonej opcji (ręcznie zmieniony plik) nie ukrywa leku
        assertNull(Backup.parseState(Backup.export(s).replace(Regex("\"stopEmpty\": ?true,?"), "")).meds[0].emptyOn)
    }

    @Test fun `o czasie zapisuje pore z planu`() {
        val s = state(30.0, stop = false)
        assertEquals(LocalTime.of(8, 0), s.toggleDose(today, morning, today, at(20, 35), onTime = true).day(today).times[morning])
        assertEquals(LocalTime.of(20, 35), s.toggleDose(today, morning, today, at(20, 35)).day(today).times[morning])
        // pora dopiero będzie: nie zapisujemy godziny z przyszłości
        assertEquals(LocalTime.of(18, 50), s.toggleDose(today, dinner, today, at(18, 50), onTime = true).day(today).times[dinner])
        assertEquals(setOf(LocalTime.of(8, 0)), s.markSlot(today, "morning", today, at(9), onTime = true).day(today).times.values.toSet())
        // wszystkie dawki naraz: każda o swojej porze
        assertEquals(mapOf(morning to LocalTime.of(8, 0), "b|morning" to LocalTime.of(8, 0), dinner to LocalTime.of(19, 0)), s.markAll(today, today, at(23)).day(today).times)
        assertEquals(1, state(1.0, stop = true).markAll(today, today, at(23)).day(today).taken.count { it.startsWith("a|") }, "druga dawka nie ma z czego powstać")
        assertTrue(offerOnTime(today, LocalTime.of(8, 0), today, LocalTime.of(8, 15)))
        assertFalse(offerOnTime(today, LocalTime.of(8, 0), today, LocalTime.of(8, 14)))
        assertFalse(offerOnTime(today, LocalTime.of(8, 0), today, LocalTime.of(7, 0)))
        assertFalse(offerOnTime(today.minusDays(1), LocalTime.of(8, 0), today, LocalTime.of(20, 0)))
    }

    @Test fun `stoper po dawce o czasie liczy od pory z planu`() {
        val s = state(30.0, stop = false).let { x -> x.copy(meds = x.meds.map { if (it.id == "a") it.copy(timerMin = 30) else it }) }
        assertEquals(nowMillis(at(8, 30)), s.toggleDose(today, morning, today, at(8, 20), onTime = true).timerEnd)
        assertEquals(0L, s.toggleDose(today, morning, today, at(9), onTime = true).timerEnd, "czas już minął")
        assertEquals(nowMillis(at(9, 30)), s.toggleDose(today, morning, today, at(9)).timerEnd)
    }
}
