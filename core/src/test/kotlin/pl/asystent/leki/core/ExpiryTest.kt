package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Terminy ważności opakowań i recept, zapas leków doraźnych i dzień przypomnienia o zapasie. Dane zmyślone, daty 2030. */
class ExpiryTest {
    private val today = LocalDate.of(2030, 3, 10)
    private val zone = ZoneId.of("Europe/Warsaw")
    private fun ms(d: LocalDate, t: LocalTime) = d.atTime(t).atZone(zone).toInstant().toEpochMilli()

    private fun med(id: String, name: String, expires: LocalDate? = null, rx: LocalDate? = null, end: LocalDate? = null) =
        Med(id, name, phases = listOf(Phase(today.minusDays(20), mapOf("morning" to 1.0), Defaults.allDow)), expires = expires, rxUntil = rx, end = end)

    private fun state(vararg m: Med, warn: Int = 14) = AppState(created = today.minusDays(20), meds = m.toList(), settings = Settings(expiryWarnDays = warn, backupRemindDays = 0, stockWarnDays = 0))

    @Test fun `terminy w ostrzezeniu tylko w oknie, recepta jeszcze 7 dni po terminie, leki zakonczone pominiete`() {
        val s = state(
            med("a", "Lek A", expires = today.plusDays(10)),
            med("b", "Lek B", expires = today.plusDays(30)),
            med("c", "Lek C", rx = today.minusDays(3)),
            med("d", "Lek D", rx = today.minusDays(8)),
            med("e", "Lek E", expires = today.minusDays(40)),
            med("f", "Lek F", expires = today.plusDays(2), end = today.minusDays(1)),
        )
        val a = s.expiryAlerts(today)
        assertEquals(listOf("e", "c", "a"), a.map { it.med.id }, "najpierw najpilniejsze")
        assertEquals("termin ważności opakowania minął ${plDate(today.minusDays(40))}", expiryText(a[0]))
        assertEquals("recepta straciła ważność ${plDate(today.minusDays(3))}", expiryText(a[1]))
        assertEquals("termin ważności opakowania za 10 dni (${plDate(today.plusDays(10))})", expiryText(a[2]))
        assertTrue(s.expiryAlerts(today, warnDays = 0).isEmpty())
        assertEquals("dziś ostatni dzień ważności recepty", expiryText(ExpiryAlert(s.meds[0], ExpiryKind.Prescription, today, 0)))
        assertEquals("recepta ważna jeszcze 1 dzień (do ${plDate(today.plusDays(1))})", expiryText(ExpiryAlert(s.meds[0], ExpiryKind.Prescription, today.plusDays(1), 1)))
    }

    @Test fun `przypomnienie o terminie w dniu wejscia w okno o 9, po 9 nastepnego dnia, tekst liczony na dzien dzwonka`() {
        val s = state(med("a", "Lek A", expires = today.plusDays(20)))
        // okno 14 dni: od 26.03 (20 - 14 = 6 dni od dziś)
        assertEquals(today.plusDays(6), s.expiryWatchFrom(today))
        val r = s.housekeepingReminders(zone, ms(today, LocalTime.of(8, 0)), today).single()
        assertEquals(REMINDER_EXPIRY, r.id)
        assertTrue(isHousekeepingReminder(r.id))
        assertEquals(ms(today.plusDays(6), LocalTime.of(9, 0)), r.atMillis)
        assertEquals("Termin ważności leku", r.title)
        assertTrue(r.body.contains("Lek A: termin ważności opakowania za 14 dni"), r.body)
        // już w oknie, po 9:00: jutro, z liczbą dni na jutro
        val late = state(med("a", "Lek A", expires = today.plusDays(5), rx = today.plusDays(3)))
        val r2 = late.housekeepingReminders(zone, ms(today, LocalTime.of(10, 0)), today).single()
        assertEquals(ms(today.plusDays(1), LocalTime.of(9, 0)), r2.atMillis)
        assertEquals("Terminy ważności leków i recept", r2.title)
        assertTrue(r2.body.contains("recepta ważna jeszcze 2 dni") && r2.body.contains("za 4 dni"), r2.body)
        // recepta po okresie przypominania i lek zakończony: brak przypomnienia
        assertNull(state(med("d", "Lek D", rx = today.minusDays(8))).expiryWatchFrom(today))
        assertTrue(state(med("d", "Lek D", rx = today.minusDays(8))).housekeepingReminders(zone, ms(today, LocalTime.of(8, 0)), today).isEmpty())
        assertNull(state(med("f", "Lek F", expires = today.plusDays(30), end = today.plusDays(5))).expiryWatchFrom(today), "lek kończy się przed oknem ostrzeżenia")
        assertTrue(state(med("a", "Lek A", expires = today.plusDays(2)), warn = 0).housekeepingReminders(zone, ms(today, LocalTime.of(8, 0)), today).isEmpty())
    }

    @Test fun `terminy przechodza przez kopie, domyslne nie sa zapisywane, stare pliki bez pol`() {
        val s = state(med("a", "Lek A", expires = today.plusDays(10), rx = today.plusDays(25)), warn = 21).let { it.copy(settings = it.settings.copy(printBw = true, dynamicColor = true)) }
        val json = Backup.serialize(s)
        val back = Backup.parseState(json)
        assertEquals(today.plusDays(10), back.meds[0].expires)
        assertEquals(today.plusDays(25), back.meds[0].rxUntil)
        assertEquals(21, back.settings.expiryWarnDays)
        assertTrue(back.settings.printBw)
        assertTrue(back.settings.dynamicColor, "kolory z tapety (0.29)")
        val plain = Backup.serialize(state(med("a", "Lek A")).copy(settings = Settings()))
        assertFalse("expires" in plain || "rxUntil" in plain || "\"expiry\"" in plain || "printBw" in plain || "dynamicColor" in plain, "nowe pola tylko, gdy różne od domyślnych")
        val old = Backup.parseState(plain)
        assertNull(old.meds[0].expires); assertEquals(14, old.settings.expiryWarnDays); assertFalse(old.settings.printBw); assertFalse(old.settings.dynamicColor)
        // zapis z edytora
        val saved = state(med("a", "Lek A")).saveMed(MedEdit("a", "Lek A", "", "", "tabl.", 0, 0.0, null, today, mapOf("morning" to 1.0), Defaults.allDow, today = today, expires = today.plusDays(40), rxUntil = today.plusDays(9))) as MedSave.Ok
        assertEquals(today.plusDays(40), saved.state.meds[0].expires)
        assertEquals(today.plusDays(9), saved.state.meds[0].rxUntil)
    }

    @Test fun `lek dorazny ma prognoze zapasu z przecietnego zuzycia`() {
        val m = Med("p", "Lek P", unit = "tabl.", prn = true, prnDose = 1.0, phases = listOf(Phase(today.minusDays(40), emptyMap(), Defaults.allDow)))
        var s = AppState(created = today.minusDays(40), meds = listOf(m.copy(stock = 20.0, stockDate = today.minusDays(30))), settings = Settings(stockWarnDays = 7, backupRemindDays = 0))
        assertNull(s.stockForecast(s.meds[0], today)!!.daysLeft, "bez przyjęć brak prognozy")
        // 12 tabletek w 30 dni: 0,4 dziennie; zostaje 8, czyli ok. 7 dni na kolejne dawki po pierwszej i jeszcze jedna
        for (i in 0 until 12) s = s.logPrnDose(today.minusDays(i * 2L), "p", LocalTime.of(12, 0), 1.0)
        val f = s.stockForecast(s.meds[0], today)!!
        assertEquals(8.0, f.left)
        assertTrue(f.estimated)
        assertEquals(18, f.daysLeft)
        assertTrue(stockText(f, "tabl.").contains("starczy na około 18 dni (przy zużyciu z ostatnich tygodni)"), stockText(f, "tabl."))
        assertTrue(s.lowStock(today).isEmpty())
        // ostatnia tabletka połówkowej dawki: nie starczy na kolejną
        val half = s.copy(meds = listOf(s.meds[0].copy(prnDose = 2.0).withStockLeft(s, 1.0, today)))
        val f2 = half.stockForecast(half.meds[0], today)!!
        assertEquals(0, f2.daysLeft)
        assertTrue(stockText(f2, "tabl.").contains("nie starczy na kolejną dawkę"))
        assertEquals(1, half.lowStock(today).size)
        assertNotNull(half.housekeepingReminders(zone, ms(today, LocalTime.of(8, 0)), today).singleOrNull { it.id == REMINDER_STOCK })
    }

    @Test fun `przypomnienie o zapasie po 9 liczy dni na jutro`() {
        // Lek A: 3 tabletki dziennie, zostało 6: starczy na dziś i jutro (2 dni); dzwonek po 9:00 to jutro, wtedy zostaje 1 dzień
        val m = Med("a", "Lek A", unit = "tabl.", phases = listOf(Phase(today.minusDays(5), mapOf("morning" to 2.0, "dinner" to 1.0), Defaults.allDow)))
        var s = AppState(created = today.minusDays(5), meds = listOf(m), settings = Settings(stockWarnDays = 7, backupRemindDays = 0, expiryWarnDays = 0))
        s = s.copy(meds = listOf(m.withStockLeft(s, 6.0, today)))
        assertTrue(s.housekeepingReminders(zone, ms(today, LocalTime.of(8, 0)), today).single().body.contains("starczy na około 2 dni"))
        val r = s.housekeepingReminders(zone, ms(today, LocalTime.of(10, 0)), today).single()
        assertEquals(ms(today.plusDays(1), LocalTime.of(9, 0)), r.atMillis)
        assertTrue(r.body.contains("starczy na około 1 dzień"), r.body)
    }
}
