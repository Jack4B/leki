package pl.asystent.leki.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Zgody telefonu na przypomnienia: działają, mogą się spóźniać (bez dokładnych alarmów) albo powiadomienia są zablokowane. */
enum class NotifyState { Ok, Late, Blocked }

enum class StatusKind { Reminders, Backup, Lock }

/** Wiersz stanu na górze Ustawień; [action] jest tylko przy sprawie do załatwienia. */
data class StatusItem(val kind: StatusKind, val text: String, val action: String = "") { val ok: Boolean get() = action.isEmpty() }

data class AppStatus(val title: String, val sentence: String, val items: List<StatusItem>)

private fun whenText(at: LocalDateTime, today: LocalDate): String = when (daysBetween(today, at.toLocalDate())) {
    0 -> "dziś"; 1 -> "jutro"; else -> shortDate(at.toLocalDate())
} + " o " + at.toLocalTime().hhmm()

private fun daysAgo(n: Int): String = when { n <= 0 -> "dzisiaj"; n == 1 -> "wczoraj"; else -> "$n dni temu" }

/**
 * Stan przypomnień, kopii i blokady jednym zdaniem i w trzech wierszach. Sprawą do załatwienia są tylko rzeczy, które nie działają wbrew ustawieniom
 * (zablokowane powiadomienia) albo grożą utratą danych (stara kopia); wyłączone przypomnienia i blokada to wybór, więc tylko go opisujemy.
 * [lockGrace]: wybrane opóźnienie blokady ([AppLock.GRACE_LABELS]) albo null, gdy jest wyłączona.
 */
fun AppState.appStatus(now: LocalDateTime, zone: ZoneId, notify: NotifyState, lockGrace: Int?): AppStatus {
    val today = now.toLocalDate(); val on = settings.remindOn
    val next = if (on) reminders(zone, now.atZone(zone).toInstant().toEpochMilli(), today).filter { !isHousekeepingReminder(it.id) }.minByOrNull { it.atMillis } else null
    val remind = when {
        !on -> StatusItem(StatusKind.Reminders, "wyłączone")
        notify == NotifyState.Blocked -> StatusItem(StatusKind.Reminders, "zablokowane w telefonie", "Odblokuj")
        notify == NotifyState.Late -> StatusItem(StatusKind.Reminders, "mogą się spóźniać", "Popraw")
        next == null -> StatusItem(StatusKind.Reminders, "włączone, brak zaplanowanych")
        else -> StatusItem(StatusKind.Reminders, "następne " + whenText(LocalDateTime.ofInstant(Instant.ofEpochMilli(next.atMillis), zone), today))
    }
    val old = needBackup(today) != null
    val ago = lastBackup?.let { daysAgo(daysBetween(it, today)) }
    val last = ago?.let { "ostatnia $it" } ?: "jeszcze nie zrobiona"; val copy = if (ago == null) "kopii jeszcze nie ma" else "kopia zrobiona $ago"
    val backup = StatusItem(StatusKind.Backup, last, if (old) "Zrób kopię" else "")
    val lock = StatusItem(StatusKind.Lock, if (lockGrace == null) "wyłączona" else "włączona, " + if (AppLock.graceSeconds(lockGrace) == 0) "od razu po wyjściu" else "po ${AppLock.GRACE_LABELS[lockGrace]} od wyjścia")
    val (title, sentence) = when {
        !remind.ok && old -> "Dwie sprawy do poprawy" to "przypomnienia ${remind.text}, $copy"
        remind.ok && old -> "Czas na kopię" to last + if (on) ", przypomnienia działają" else ""
        !remind.ok -> (if (notify == NotifyState.Blocked) "Przypomnienia nie dzwonią" else "Przypomnienia bez dokładnej godziny") to remind.text
        !on && meds.isNotEmpty() -> "Przypomnienia wyłączone" to if (lastBackup == null) "aplikacja nie przypomni o dawkach" else copy
        else -> "Wszystko w porządku" to (if (on) "przypomnienia działają" else "przypomnienia wyłączone") + if (lastBackup == null) "" else ", $copy"
    }
    return AppStatus(title, sentence, listOf(remind, backup, lock))
}
