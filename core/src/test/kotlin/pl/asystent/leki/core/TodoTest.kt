package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Karta „Do załatwienia”. Dane zmyślone, daty 2030. */
class TodoTest {
    private val today = LocalDate.of(2030, 9, 12)
    private fun at(h: Int, m: Int = 0) = LocalTime.of(h, m).minutes

    private fun state(): AppState {
        val a = Med("a", "Lek A", phases = listOf(Phase(today.minusDays(10), mapOf("morning" to 1.0, "dinner" to 2.0), Defaults.allDow)))
        val b = Med("b", "Lek B", phases = listOf(Phase(today.minusDays(10), mapOf("morning" to 0.5), Defaults.allDow)), expires = today.minusDays(1))
        var s = AppState(created = today.minusDays(10), lastBackup = today.minusDays(2), meds = listOf(a, b), settings = Settings(lateMin = 60, stockWarnDays = 7, expiryWarnDays = 14))
        // Lek A: 1 rano i 2 wieczorem, zostało 6 tabletek (dziś 3, jutro 3): krytycznie mało
        s = s.copy(meds = listOf(a.withStockLeft(s, 6.0, today), b))
        return s
    }

    @Test fun `spoznione pory, zapas, terminy i kopia w kolejnosci od pilnych`() {
        val s = state()
        val morning = s.slots.first { it.id == "morning" }
        // przed czasem spóźnienia porannej pory brak spóźnionych dawek
        assertTrue(s.todoItems(today, morning.time.minutes + 60).none { it.kind == TodoKind.LateDoses })
        val l = s.todoItems(today, morning.time.minutes + 61)
        val late = l.first { it.kind == TodoKind.LateDoses }
        assertEquals("morning", late.slotId)
        assertEquals(2, late.count)
        assertTrue(late.detail.contains("Lek A 1 tabl.") && late.detail.contains("Lek B 0,5 tabl."), late.detail)
        val stock = l.first { it.kind == TodoKind.Stock }
        assertEquals("a", stock.medId); assertTrue(stock.urgent, "krytycznie mało")
        val exp = l.first { it.kind == TodoKind.Expiry }
        assertEquals("b", exp.medId); assertTrue(exp.urgent && exp.detail.startsWith("Termin ważności opakowania minął"), exp.detail)
        assertTrue(l.none { it.kind == TodoKind.Backup }, "kopia sprzed 2 dni")
        // pilne najpierw, w kolejności rodzajów
        assertEquals(listOf(TodoKind.LateDoses, TodoKind.Stock, TodoKind.Expiry), l.map { it.kind })
        // odhaczona pora znika z listy; pominięta dawka też
        val done = s.toggleDose(today, "a|morning", today, today.atTime(9, 0)).let { it.skipDose(today, "b|morning", "inny powód", "") }
        assertTrue(done.todoItems(today, morning.time.minutes + 61).none { it.kind == TodoKind.LateDoses })
    }

    @Test fun `kopia zapasowa na koncu, wylaczone spoznienia bez por`() {
        val s = state().copy(lastBackup = today.minusDays(30), settings = state().settings.copy(lateMin = 0))
        val l = s.todoItems(today, at(23))
        assertTrue(l.none { it.kind == TodoKind.LateDoses }, "lateMin = 0: bez spóźnień")
        assertEquals(TodoKind.Backup, l.last().kind)
        assertEquals("Ostatnia kopia: 30 dni temu. Dane są tylko w tym telefonie.", l.last().detail)
        assertTrue(AppState().todoItems(today, at(12)).isEmpty())
    }
}
