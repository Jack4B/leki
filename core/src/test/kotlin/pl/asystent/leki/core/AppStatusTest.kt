package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Dane zmyślone. */
class AppStatusTest {
    private val today = LocalDate.of(2030, 10, 21)
    private val now = today.atTime(9, 7)
    private val zone = ZoneId.of("Europe/Warsaw")
    private fun state(backupDaysAgo: Int?, on: Boolean = true, slot: String = "dinner") = AppState(
        created = today.minusDays(60), meds = listOf(Med("a", "Lek A", unit = "tabl.", phases = listOf(Phase(today.minusDays(5), mapOf(slot to 1.0), Defaults.allDow)))),
        settings = Settings(remindOn = on), lastBackup = backupDaysAgo?.let { today.minusDays(it.toLong()) },
    )
    private fun AppState.status(n: NotifyState = NotifyState.Ok, lock: Int? = null, at: LocalDateTime = now) = appStatus(at, zone, n, lock)

    @Test fun everythingWorks() {
        val s = state(3); val st = s.status(lock = 1)
        assertEquals("Wszystko w porządku", st.title)
        assertEquals("przypomnienia działają, kopia zrobiona 3 dni temu", st.sentence)
        assertTrue(st.items.all { it.ok })
        assertEquals("następne dziś o " + s.slot("dinner")!!.time.hhmm(), st.items[0].text)
        assertEquals("włączona, po 30 s od wyjścia", st.items[2].text)
        assertEquals("wyłączona", s.status().items[2].text)
        assertEquals("włączona, od razu po wyjściu", s.status(lock = 0).items[2].text)
    }

    @Test fun nextReminderTomorrowWhenTodaysSlotPassed() = assertEquals("następne jutro o " + state(1).slot("morning")!!.time.hhmm(), state(1, slot = "morning").status(at = today.atTime(23, 0)).items[0].text)

    @Test fun oldBackupIsTheThingToDo() {
        val st = state(34).status()
        assertEquals("Czas na kopię", st.title); assertEquals("ostatnia 34 dni temu, przypomnienia działają", st.sentence)
        assertEquals("Zrób kopię", st.items[1].action); assertTrue(st.items[0].ok)
        assertEquals("jeszcze nie zrobiona", state(null).status().items[1].text)
    }

    @Test fun blockedNotificationsAreAProblemOnlyWhenRemindersAreOn() {
        assertEquals("Przypomnienia nie dzwonią", state(1).status(NotifyState.Blocked).title)
        assertEquals("Dwie sprawy do poprawy", state(34).status(NotifyState.Blocked).title)
        assertEquals("Popraw", state(1).status(NotifyState.Late).items[0].action)
        val off = state(1, on = false).status(NotifyState.Blocked)
        assertEquals("Przypomnienia wyłączone", off.title); assertTrue(off.items[0].ok)
    }

    @Test fun emptyAppHasNothingToFix() {
        val st = AppState(created = today).status(NotifyState.Blocked)
        assertEquals("Wszystko w porządku", st.title); assertTrue(st.items.all { it.ok })
    }
}
