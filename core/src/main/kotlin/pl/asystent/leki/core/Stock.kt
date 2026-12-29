package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Zapas leku. W leku zapisany jest stan z początku dnia [Med.stockDate] ([Med.stock], w jednostkach leku, np. tabletkach); ile zostało dziś,
 * wynika z odjęcia dawek odhaczonych od tego dnia. Przy wpisaniu „zostało teraz” aplikacja dolicza dawki już odhaczone dzisiaj ([withStockLeft]),
 * więc wpisana liczba zgadza się z tym, co użytkownik widzi w opakowaniu.
 */
data class StockForecast(
    /** Ile zostało teraz. */
    val left: Double,
    /** Za ile dni zabraknie pełnej dawki (0 = już dziś); null, gdy według planu lek nie jest brany w najbliższym roku. */
    val daysLeft: Int?,
    val runsOutOn: LocalDate?,
    /** Prognoza leku doraźnego: z przeciętnego zużycia z ostatnich dni ([PRN_WINDOW_DAYS]), a nie z planu. */
    val estimated: Boolean = false,
)

/** Okno, z którego liczymy przeciętne zużycie leku doraźnego do prognozy zapasu. */
const val PRN_WINDOW_DAYS = 30

/** Suma dawek [m] odhaczonych (oraz przyjętych doraźnie) w dniach od [from] do [to] włącznie, według dawkowania obowiązującego tego dnia. */
fun AppState.takenUnits(m: Med, from: LocalDate, to: LocalDate): Double {
    if (to < from) return 0.0
    val prefix = m.id + "|"
    var sum = 0.0
    for (d in dayList(from, to)) {
        val r = days[d] ?: continue
        val phase = m.phaseAt(d)
        if (phase != null) {
            for (k in r.taken) if (k.startsWith(prefix)) sum += phase.doses[k.substring(prefix.length)] ?: 0.0
        }
        for (p in r.prn) if (p.medId == m.id) sum += p.dose
    }
    return sum
}

fun AppState.stockLeft(m: Med, today: LocalDate): Double? {
    val s = m.stock ?: return null
    val from = m.stockDate ?: return null
    return maxOf(0.0, s - takenUnits(m, from, today))
}

/** Lek z zapisanym stanem „zostało teraz” ([left]) na dzień [today]. */
fun Med.withStockLeft(s: AppState, left: Double, today: LocalDate): Med = copy(stock = maxOf(0.0, left) + s.takenUnits(this, today, today), stockDate = today)

fun Med.withoutStock(): Med = copy(stock = null, stockDate = null)

/**
 * Leki z włączonym „zakończ, gdy zapas się skończy” ([Med.stopEmpty]): przy zerowym zapasie zapisuje dzień ostatniej wziętej dawki w [Med.emptyOn]
 * (od następnego lek nie jest w planie), a gdy zapas wróci (cofnięte odhaczenie, nowe opakowanie), usuwa go. Wynika tylko ze stanu, więc
 * można wołać po każdej zmianie; robi to [AppState.updateDay].
 */
fun AppState.syncEmptied(): AppState {
    if (meds.none { it.stopEmpty || it.emptyOn != null }) return this
    var changed = false
    val next = meds.map { m ->
        val on = if (m.stopEmpty) emptiedOn(m) else null
        if (on == m.emptyOn) m else { changed = true; m.copy(emptyOn = on) }
    }
    return if (changed) copy(meds = next) else this
}

private fun AppState.emptiedOn(m: Med): LocalDate? {
    val from = m.stockDate ?: return null
    val stock = m.stock ?: return null
    val used = days.keys.filter { it >= from }.sorted().map { it to takenUnits(m, it, it) }.filter { it.second > 0 }
    if (stock - used.sumOf { it.second } > 1e-9) return null
    return used.lastOrNull()?.first ?: from.minusDays(1)
}

/** Zapas policzony do zera (nie „mało”, tylko nic): lek jest jeszcze w planie, ale nie ma z czego wziąć dawki. */
fun AppState.isOutOfStock(m: Med, today: LocalDate): Boolean = stockLeft(m, today)?.let { it <= 1e-9 } == true

/** Kończy lek, którego zapas się skończył (i każdy następny raz, gdy skończy się nowe opakowanie). Cofnięcie: [keepWhenEmpty]. */
fun AppState.endWhenEmpty(medId: String): AppState = copy(meds = meds.map { if (it.id == medId) it.copy(stopEmpty = true) else it }).syncEmptied()

fun AppState.keepWhenEmpty(medId: String): AppState = copy(meds = meds.map { if (it.id == medId) it.copy(stopEmpty = false) else it }).syncEmptied()

/**
 * Prognoza zapasu: dawki z planu (dziś tylko jeszcze nieodhaczone i niepominięte) są odejmowane aż do pierwszej, na którą nie starczy.
 * null, gdy lek nie ma zapisanego zapasu.
 */
fun AppState.stockForecast(m: Med, today: LocalDate, horizonDays: Int = 400): StockForecast? {
    val now = stockLeft(m, today) ?: return null
    if (m.prn) return prnForecast(m, now, today, horizonDays)
    var left = now
    val r0 = day(today)
    for (i in 0..horizonDays) {
        val d = today.plusDays(i.toLong())
        for (it in scheduleFor(d)) {
            if (it.med.id != m.id) continue
            if (i == 0 && (it.key in r0.taken || it.key in r0.skipped)) continue
            if (left + 1e-9 < it.dose) return StockForecast(now, i, d)
            left -= it.dose
        }
    }
    return StockForecast(now, null, null)
}

/**
 * Lek doraźny nie ma planu, więc prognoza wynika z przeciętnego zużycia z ostatnich [PRN_WINDOW_DAYS] dni (krócej, gdy lek dodano niedawno).
 * Gdy nie starcza już na jedną dawkę, zapas jest „na dziś” (0 dni); bez przyjęć w tym czasie prognozy nie ma.
 */
private fun AppState.prnForecast(m: Med, now: Double, today: LocalDate, horizonDays: Int): StockForecast {
    if (m.lastDay.let { it != null && (it < today || m.emptyOn != null) }) return StockForecast(now, null, null, estimated = true)
    if (now + 1e-9 < m.prnDose) return StockForecast(now, 0, today, estimated = true)
    val start = m.phases.firstOrNull()?.from ?: today
    val from = maxOf(today.minusDays(PRN_WINDOW_DAYS - 1L), minOf(start, today))
    val span = java.time.temporal.ChronoUnit.DAYS.between(from, today) + 1
    var used = 0.0
    for (d in dayList(from, today)) for (p in days[d]?.prn.orEmpty()) if (p.medId == m.id) used += p.dose
    if (used <= 0.0) return StockForecast(now, null, null, estimated = true)
    val days = ((now - m.prnDose) / (used / span)).toInt() + 1
    if (days > horizonDays) return StockForecast(now, null, null, estimated = true)
    return StockForecast(now, days, today.plusDays(days.toLong()), estimated = true)
}

fun stockText(f: StockForecast, unit: String): String {
    val daysTxt = when (f.daysLeft) {
        null -> ""
        0 -> if (f.estimated) ", nie starczy na kolejną dawkę" else ", nie starczy już na dzisiejsze dawki"
        else -> ", starczy na około ${f.daysLeft} ${plN(f.daysLeft, "dzień", "dni", "dni")}" + if (f.estimated) " (przy zużyciu z ostatnich tygodni)" else ""
    }
    return "zostało " + num(f.left) + " " + unit + daysTxt
}

/**
 * Leki, którym zapasu starczy na [warnDays] dni lub mniej (albo już zabrakło). Bez leków, które mają się skończyć razem z zapasem
 * ([Med.stopEmpty]): ich nie trzeba dokupić.
 */
fun AppState.lowStock(today: LocalDate, warnDays: Int = settings.stockWarnDays): List<Pair<Med, StockForecast>> {
    if (warnDays <= 0) return emptyList()
    return meds.filter { !it.stopEmpty }.mapNotNull { m -> stockForecast(m, today)?.takeIf { it.daysLeft != null && it.daysLeft <= warnDays }?.let { m to it } }
}

/** Poziom zapasu do kolorowania paska: zielony (wystarczy), pomarańczowy (poniżej progu ostrzeżenia), czerwony (krytycznie mało). */
enum class StockLevel { Ok, Low, Critical }

/** Próg „krytycznie”: połowa progu ostrzeżenia, ale nie więcej niż 3 dni i nie mniej niż 1 dzień. Przy wyłączonym ostrzeganiu ([warnDays] = 0) pasek jest zawsze zielony. */
fun stockLevel(f: StockForecast, warnDays: Int): StockLevel {
    val days = f.daysLeft ?: return StockLevel.Ok
    if (warnDays <= 0) return StockLevel.Ok
    val critical = (warnDays / 2).coerceIn(1, 3)
    return when {
        days <= critical -> StockLevel.Critical
        days <= warnDays -> StockLevel.Low
        else -> StockLevel.Ok
    }
}

data class StockRow(val med: Med, val forecast: StockForecast)

/** Stan zapasów wszystkich leków, którym śledzimy zapas (bez zakończonych): najpierw te, którym zabraknie najszybciej; bez prognozy na końcu. */
fun AppState.stockOverview(today: LocalDate): List<StockRow> =
    meds.filter { m -> m.lastDay.let { it == null || it >= today } }
        .mapNotNull { m -> stockForecast(m, today)?.let { StockRow(m, it) } }
        .sortedWith(compareBy<StockRow> { it.forecast.daysLeft ?: Int.MAX_VALUE }.thenBy { it.med.name.lowercase() })

const val REMINDER_BACKUP = 3
const val REMINDER_STOCK = 4
/** Termin ważności opakowania lub recepty (Expiry.kt). Id 5 i 2 zajmuje test powiadomień w aplikacji. */
const val REMINDER_EXPIRY = 6

/** Czy przypomnienie o tym identyfikatorze (bez przesunięcia osoby) to sprawa „porządkowa” (zapas, terminy, kopia), a nie dawka leku. */
fun isHousekeepingReminder(id: Int): Boolean = id == REMINDER_BACKUP || id == REMINDER_STOCK || id == REMINDER_EXPIRY

/** Godzina przypomnień o zapasie i terminach. */
private val REMIND_AT: LocalTime = LocalTime.of(9, 0)

private fun at(date: LocalDate, time: LocalTime, zone: ZoneId) = date.atTime(time).atZone(zone).toInstant().toEpochMilli()

/** Pierwsza chwila o [time] nie wcześniejsza niż dzień [from] i późniejsza niż teraz. */
private fun nextAt(from: LocalDate, time: LocalTime, zone: ZoneId, nowMillis: Long): Long = at(nextDay(from, time, zone, nowMillis), time, zone)

/** Dzień, w którym przypada [nextAt] (po godzinie [time] dzisiaj to już jutro: tekst przypomnienia musi być liczony na ten dzień). */
private fun nextDay(from: LocalDate, time: LocalTime, zone: ZoneId, nowMillis: Long): LocalDate {
    var d = from
    while (at(d, time, zone) <= nowMillis + 5000) d = d.plusDays(1)
    return d
}

/**
 * Przypomnienia „systemowe”, niezależne od przypomnień o dawkach: kopia zapasowa (gdy ostatnia jest starsza niż [Settings.backupRemindDays])
 * i kończący się zapas leków (gdy starczy na [Settings.stockWarnDays] dni lub mniej). Planowane są na dzień, w którym stają się aktualne,
 * a po wyświetleniu aplikacja planuje je od nowa, więc przypominają codziennie, dopóki sprawa nie zostanie załatwiona.
 */
fun AppState.housekeepingReminders(zone: ZoneId, nowMillis: Long, today: LocalDate): List<Reminder> {
    val out = ArrayList<Reminder>()
    val warn = settings.stockWarnDays
    if (warn > 0) {
        val due = meds.filter { !it.stopEmpty }.mapNotNull { m ->
            val f = stockForecast(m, today) ?: return@mapNotNull null
            val dl = f.daysLeft ?: return@mapNotNull null
            Triple(m, f, maxOf(0, dl - warn))
        }
        val first = due.minOfOrNull { it.third }
        if (first != null) {
            // dzień dzwonka: po 9:00 to już jutro, więc „starczy na N dni” liczymy względem tego dnia (wcześniej tekst był o dzień za długi)
            val date = nextDay(today.plusDays(first.toLong()), REMIND_AT, zone, nowMillis)
            val shift = java.time.temporal.ChronoUnit.DAYS.between(today, date).toInt()
            val lines = due.filter { it.third <= shift }.joinToString("; ") { (m, f, _) ->
                val left = f.daysLeft!! - shift
                m.name + ": " + if (f.left <= 1e-9) "zapas się skończył" else if (left <= 0) "zapas się kończy" else "starczy na około $left ${plN(left, "dzień", "dni", "dni")}"
            }
            out.add(Reminder(REMINDER_STOCK, "Kończą się leki", lines + ". Pora na receptę lub zakup.", at(date, REMIND_AT, zone)))
        }
    }
    if (settings.expiryWarnDays > 0) {
        val first = expiryWatchFrom(today)
        if (first != null) {
            // tekst liczony na dzień dzwonka (terminy przesuwają się z każdym dniem)
            val date = nextDay(first, REMIND_AT, zone, nowMillis)
            val lines = expiryAlerts(date)
            if (lines.isNotEmpty()) {
                val title = if (lines.all { it.kind == ExpiryKind.Prescription }) "Kończy się ważność recepty" else if (lines.all { it.kind == ExpiryKind.Package }) "Termin ważności leku" else "Terminy ważności leków i recept"
                out.add(Reminder(REMINDER_EXPIRY, title, lines.joinToString("; ") { it.med.name + ": " + expiryText(it) } + ".", at(date, REMIND_AT, zone)))
            }
        }
    }
    val bd = settings.backupRemindDays
    val hasData = meds.isNotEmpty() || bp.isNotEmpty() || labs.isNotEmpty() || ecgs.isNotEmpty() || studies.isNotEmpty() || analyses.isNotEmpty() || hr.isNotEmpty() || vitals.isNotEmpty() || !cykl.isEmpty
    if (bd > 0 && hasData) {
        val last = lastBackup ?: created
        val dueDate = last.plusDays(bd.toLong())
        out.add(Reminder(
            REMINDER_BACKUP, "Czas na kopię zapasową",
            "Ostatnia kopia: " + (lastBackup?.let { plDate(it) } ?: "jeszcze nie zrobiono") + ". Dane są tylko w tym telefonie: zrób kopię w Ustawieniach.",
            nextAt(maxOf(today, dueDate), LocalTime.of(10, 0), zone, nowMillis),
        ))
    }
    return out
}
