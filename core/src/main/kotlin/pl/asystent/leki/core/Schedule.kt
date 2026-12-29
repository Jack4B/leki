package pl.asystent.leki.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Jedna zaplanowana dawka: lek w danej porze dnia. [key] identyfikuje ją w zapisach dni. */
data class Item(val med: Med, val slot: Slot, val dose: Double) {
    val key: String get() = key(med.id, slot.id)

    companion object {
        fun key(medId: String, slotId: String) = "$medId|$slotId"
    }
}

fun daysBetween(a: LocalDate, b: LocalDate): Int = ChronoUnit.DAYS.between(a, b).toInt()

fun Med.phaseAt(d: LocalDate): Phase? = phases.lastOrNull { it.from <= d }
fun Med.isActive(d: LocalDate): Boolean = phases.isNotEmpty() && d >= phases.first().from && lastDay.let { it == null || d <= it }

/** Dawki zaplanowane na dzień, pora po porze, w kolejności pór. */
fun AppState.scheduleFor(d: LocalDate): List<Item> {
    val wd = d.jsDow
    val out = ArrayList<Item>()
    for (slot in sortedSlots()) {
        for (m in meds) {
            if (m.prn || !m.isActive(d)) continue
            val p = m.phaseAt(d) ?: continue
            if (wd !in p.dow) continue
            val dose = p.doses[slot.id] ?: continue
            if (dose <= 0) continue
            val x = Item(m, slot, dose)
            // w dniu, w którym skończył się zapas, zostają tylko dawki już rozliczone: na kolejne nie ma z czego wziąć
            if (m.emptyOn == d) { val r = day(d); if (x.key !in r.taken && x.key !in r.skipped) continue }
            out.add(x)
        }
    }
    return out
}

/**
 * Czy odhaczenie [key] („lek|pora”) z dnia [d] jest dawką z planu leku obowiązującego tego dnia (jak w [takenUnits]).
 * Odhaczenia spoza planu zostają w zapisie dnia (np. stara pora po przeniesieniu leku do innej), ale nie są liczone
 * jako przyjęta dawka: inaczej ta sama dawka pojawiałaby się dwa razy. Pora usunięta z listy pór nadal się liczy
 * w dniach, w których była w planie (historia).
 */
fun AppState.isPlannedDose(d: LocalDate, key: String): Boolean {
    val sep = key.indexOf('|')
    if (sep <= 0) return false
    val m = med(key.substring(0, sep)) ?: return false
    val slotId = key.substring(sep + 1)
    if (m.prn || !m.isActive(d)) return false
    val p = m.phaseAt(d) ?: return false
    return d.jsDow in p.dow && (p.doses[slotId] ?: 0.0) > 0
}

/** Odhaczone dawki dnia [d], które są w planie tego dnia (bez pozostałości po zmianie pory, zob. [isPlannedDose]). */
fun AppState.plannedTaken(d: LocalDate): List<String> = days[d]?.taken.orEmpty().filter { isPlannedDose(d, it) }

data class DayStats(val items: List<Item>, val n: Int, val skipped: Int, val mmolTaken: Double, val mmolPlan: Double, val hasMmol: Boolean) {
    val tot get() = items.size
    val complete get() = tot > 0 && n == tot
}

fun AppState.dayStats(d: LocalDate): DayStats {
    val items = scheduleFor(d)
    val r = day(d)
    var n = 0; var sk = 0; var mt = 0.0; var mp = 0.0; var hasM = false
    for (x in items) {
        val on = x.key in r.taken
        if (on) n++ else if (x.key in r.skipped) sk++
        if (x.med.mmol > 0) {
            hasM = true; mp += x.dose * x.med.mmol
            if (on) mt += x.dose * x.med.mmol
        }
    }
    return DayStats(items, n, sk, mt, mp, hasM)
}

/** Najwcześniejsza data, od której są jakiekolwiek dane. */
fun AppState.firstDate(today: LocalDate): LocalDate {
    var d = today
    meds.forEach { m -> m.phases.firstOrNull()?.let { if (it.from < d) d = it.from } }
    if (created < d) d = created
    days.keys.forEach { if (it < d) d = it }
    bp.forEach { if (it.date < d) d = it.date }
    labs.forEach { if (it.date < d) d = it.date }
    ecgs.forEach { if (it.date < d) d = it.date }
    return d
}

fun AppState.phaseText(m: Med, p: Phase): String {
    if (m.prn) return "doraźnie (${num(m.prnDose)} ${m.unit}, w razie potrzeby)"
    val parts = sortedSlots().mapNotNull { sl -> p.doses[sl.id]?.takeIf { it > 0 }?.let { sl.name + " " + num(it) + " " + m.unit } }
    var s = parts.joinToString(", ").ifEmpty { "bez dawek" }
    if (p.dow.size < 7) s += " (" + Defaults.dowOrder.filter { it in p.dow }.joinToString(", ") { Pl.dowShort[it] } + ")"
    return s
}

/** Dodaje lub zastępuje zmianę dawkowania od dnia [from]; nic nie robi, gdy obowiązuje już to samo. */
fun Med.upsertPhase(from: LocalDate, doses: Map<String, Double>, dow: List<Int>): Med {
    val eff = phaseAt(from)
    if (eff != null && eff.doses == doses && eff.dow == dow) return this
    val next = phases.filter { it.from != from } + Phase(from, doses, dow)
    return copy(phases = next.sortedBy { it.from })
}

/**
 * Dni od [from] do [to] włącznie. Zabezpieczenie przed absurdalnie długą listą (np. data z uszkodzonego pliku) obcina POCZĄTEK okresu,
 * a nie koniec: najnowsze dni są zawsze uwzględnione.
 */
fun dayList(from: LocalDate, to: LocalDate, max: Int = 4000): List<LocalDate> {
    val start = if (daysBetween(from, to) + 1 > max) to.minusDays((max - 1).toLong()) else from
    val out = ArrayList<LocalDate>()
    var d = start
    while (d <= to) { out.add(d); d = d.plusDays(1) }
    return out
}
