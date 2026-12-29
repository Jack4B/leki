package pl.asystent.leki.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Terminy przy lekach: ważność opakowania w użyciu ([Med.expires]) i do kiedy można zrealizować receptę ([Med.rxUntil]).
 * Ostrzeżenie pojawia się, gdy do terminu zostało [Settings.expiryWarnDays] dni lub mniej; leki zakończone są pomijane.
 * O opakowaniu po terminie aplikacja przypomina do skutku (do zmiany daty albo usunięcia jej z leku), o recepcie jeszcze
 * przez [RX_GRACE_DAYS] dni po utracie ważności (potem przestaje być aktualna).
 */
enum class ExpiryKind { Package, Prescription }

data class ExpiryAlert(val med: Med, val kind: ExpiryKind, val date: LocalDate, /** Ujemne: termin minął tyle dni temu. */ val daysLeft: Int)

/** Ile dni po utracie ważności recepty jeszcze o niej przypominamy. */
const val RX_GRACE_DAYS = 7

private fun Med.expiryDates(): List<Pair<ExpiryKind, LocalDate>> =
    listOfNotNull(expires?.let { ExpiryKind.Package to it }, rxUntil?.let { ExpiryKind.Prescription to it })

private fun Med.watchedOn(d: LocalDate) = lastDay.let { it == null || it >= d }

/** Terminy, o których trzeba przypomnieć na dzień [today]: najpierw najpilniejsze. */
fun AppState.expiryAlerts(today: LocalDate, warnDays: Int = settings.expiryWarnDays): List<ExpiryAlert> {
    if (warnDays <= 0) return emptyList()
    return meds.filter { it.watchedOn(today) }.flatMap { m ->
        m.expiryDates().mapNotNull { (k, d) ->
            val left = ChronoUnit.DAYS.between(today, d).toInt()
            when {
                left > warnDays -> null
                k == ExpiryKind.Prescription && left < -RX_GRACE_DAYS -> null
                else -> ExpiryAlert(m, k, d, left)
            }
        }
    }.sortedWith(compareBy<ExpiryAlert> { it.daysLeft }.thenBy { it.med.name.lowercase() })
}

/** Najbliższy dzień (od [today]), w którym jakiś termin będzie w ostrzeżeniu; null, gdy żaden nie będzie (albo ostrzeżenia są wyłączone). */
fun AppState.expiryWatchFrom(today: LocalDate, warnDays: Int = settings.expiryWarnDays): LocalDate? {
    if (warnDays <= 0) return null
    return meds.flatMap { m ->
        m.expiryDates().mapNotNull { (k, d) ->
            val start = maxOf(today, d.minusDays(warnDays.toLong()))
            val stop = if (k == ExpiryKind.Prescription) d.plusDays(RX_GRACE_DAYS.toLong()) else LocalDate.MAX
            start.takeIf { it <= stop && m.watchedOn(it) }
        }
    }.minOrNull()
}

/** Opis terminu dla powiadomienia, listy leków i raportów (bez nazwy leku). */
fun expiryText(a: ExpiryAlert): String {
    val n = a.daysLeft
    return when (a.kind) {
        ExpiryKind.Package -> when {
            n < 0 -> "termin ważności opakowania minął ${plDate(a.date)}"
            n == 0 -> "termin ważności opakowania mija dziś"
            else -> "termin ważności opakowania za $n ${plN(n, "dzień", "dni", "dni")} (${plDate(a.date)})"
        }
        ExpiryKind.Prescription -> when {
            n < 0 -> "recepta straciła ważność ${plDate(a.date)}"
            n == 0 -> "dziś ostatni dzień ważności recepty"
            else -> "recepta ważna jeszcze $n ${plN(n, "dzień", "dni", "dni")} (do ${plDate(a.date)})"
        }
    }
}
