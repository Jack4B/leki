package pl.asystent.leki.core

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** Odcinek osi czasu [from]..[to] (minuty) z jednym zakresem odniesienia; brak granicy = pas sięga do krawędzi wykresu. */
data class NormBand(val from: Double, val to: Double, val lo: Double?, val hi: Double?, val label: String)

/** Podpis osi czasu w miejscu [x]. */
data class AxisMark(val x: Double, val text: String)

/**
 * Wykres jednego parametru w czasie: wyniki [points] (poza normą z [ChartPt.flag]), wyniki sprzed roku przesunięte o rok [ghost] i pasy
 * norm [bands]. Każdy wynik ma swoją normę (własną z badania albo parametru), więc pas zmienia się tam, gdzie zmieniło ją laboratorium:
 * w połowie drogi między wynikami.
 */
data class LabTimeline(val points: List<ChartPt>, val ghost: List<ChartPt>, val bands: List<NormBand>, val xMin: Double, val xMax: Double) {
    /** Zakres osi wartości dla okna [v0]..[v1]: widoczne wyniki i granice ich norm, z marginesem; bez ujemnych podpisów, gdy nie ma ujemnych wartości. */
    fun scale(v0: Double, v1: Double): Pair<Double, Double> = scale((points + ghost).filter { it.x in v0..v1 }.map { it.mid }, bands.filter { it.to > v0 && it.from < v1 })

    companion object {
        const val DAY = 1440.0

        fun scale(values: List<Double>, bands: List<NormBand>): Pair<Double, Double> {
            val all = values + bands.flatMap { listOfNotNull(it.lo, it.hi) }
            if (all.isEmpty()) return 0.0 to 1.0
            val mn = all.min(); val mx = all.max()
            val pad = ((mx - mn) * 0.12).takeIf { it > 0 } ?: (abs(mx) * 0.1).takeIf { it > 0 } ?: 1.0
            return (if (mn >= 0) max(0.0, mn - pad) else mn - pad) to mx + pad
        }

        /**
         * Podziałka czasu w oknie [v0]..[v1], najwyżej [most] podpisów: pierwsze dni miesięcy („lip 2030”), przy wielu latach same lata, a w oknie
         * krótszym niż dwa miesiące dni („12.05”).
         */
        fun axis(v0: Double, v1: Double, most: Int): List<AxisMark> {
            if (v1 <= v0 || most < 1) return emptyList()
            val a = LocalDate.ofEpochDay(ceil(v0 / DAY).toLong()); val b = LocalDate.ofEpochDay(floor(v1 / DAY).toLong())
            if (v1 - v0 < 60 * DAY) {
                val step = listOf(7L, 14L, 30L).firstOrNull { (v1 - v0) / (it * DAY) + 1 <= most } ?: 30L
                return generateSequence(a) { it.plusDays(step) }.takeWhile { it <= b }.take(most).map { AxisMark(it.toEpochDay() * DAY, shortDate(it)) }.toList()
            }
            val first = if (a.dayOfMonth == 1) a else a.withDayOfMonth(1).plusMonths(1)
            for (step in listOf(1, 2, 3, 6, 12, 24, 60, 120, 240)) {
                val at = generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= b }.filter { (it.year * 12 + it.monthValue - 1) % step == 0 }.toList()
                if (at.size <= most) return at.map { AxisMark(it.toEpochDay() * DAY, if (step >= 12) "${it.year}" else "${Pl.monthsShort[it.monthValue - 1]} ${it.year}") }
            }
            return emptyList()
        }
    }
}

/** Położenia wyników na osi czasu: środek dnia, a kilka wyników z jednego dnia obok siebie w kolejności dodania. */
private fun labXs(list: List<Lab>): List<Double> {
    val n = list.groupingBy { it.date }.eachCount(); val seen = HashMap<LocalDate, Int>()
    return list.map { l -> val k = seen.merge(l.date, 1, Int::plus)!! - 1; (l.date.toEpochDay() + (k + 0.5) / n.getValue(l.date)) * LabTimeline.DAY }
}

/** Wykres wyników [list] (rosnąco po dacie) parametru [m]; [ghost] z [labGhost]. Bez wyników: null. */
fun labTimeline(list: List<Lab>, m: Marker, ghost: List<Lab> = emptyList()): LabTimeline? {
    if (list.isEmpty()) return null
    fun full(d: LocalDate) = "${d.dayOfMonth} ${Pl.months[d.monthValue - 1]} ${d.year}"
    // do dymka: wynik sprzed roku najbliższy tej samej porze roku, nie dalej niż 45 dni
    fun yearAgo(d: LocalDate) = ghost.minByOrNull { abs(it.date.toEpochDay() - d.toEpochDay()) }?.takeIf { abs(it.date.toEpochDay() - d.toEpochDay()) <= 45 }
    fun pts(l: List<Lab>, yearBack: Boolean) = labXs(l).mapIndexed { i, x ->
        val r = l[i]; val note = if (yearBack) null else yearAgo(r.date)?.let { ", rok temu ${lnum(it.value)}" }
        ChartPt(x, r.value, r.value, r.value, ChartTip(full(if (yearBack) r.date.minusYears(1) else r.date), lnum(r.value), m.unit, listOf(labNormText(r, m) + note.orEmpty())), labFlag(r, m).isNotEmpty())
    }
    val p = pts(list, false)
    val span = p.last().x - p.first().x
    // jeden wynik (albo wyniki z jednego dnia): kwartał w obie strony, żeby oś miała sens
    val pad = if (span < LabTimeline.DAY) 90 * LabTimeline.DAY else max(span * 0.035, 3 * LabTimeline.DAY)
    val x0 = p.first().x - pad; val x1 = p.last().x + pad
    val bands = ArrayList<NormBand>()
    var from = 0
    for (i in 1..list.size) if (i == list.size || labBounds(list[i], m) != labBounds(list[from], m)) {
        val (lo, hi) = labBounds(list[from], m)
        if (lo != null || hi != null) bands.add(NormBand(
            if (from == 0) x0 else (p[from - 1].x + p[from].x) / 2, if (i == list.size) x1 else (p[i - 1].x + p[i].x) / 2, lo, hi, "norma ${rangeText(list[from], m)}",
        ))
        from = i
    }
    return LabTimeline(p, pts(ghost.sortedBy { it.date }, true), bands, x0, x1)
}

/** Najniższy i najwyższy wynik oraz ile z [ranged] wyników mających zakres odniesienia jest w normie. */
data class LabFacts(val min: Double, val max: Double, val inNorm: Int, val ranged: Int)

fun labFacts(list: List<Lab>, m: Marker): LabFacts? = if (list.isEmpty()) null else {
    val ranged = list.filter { rangeText(it, m).isNotEmpty() }
    LabFacts(list.minOf { it.value }, list.maxOf { it.value }, ranged.count { labFlag(it, m).isEmpty() }, ranged.size)
}

/**
 * Zdanie pod wynikiem: różnica względem poprzedniego wyniku i względem wyniku sprzed roku („1 mniej niż 22 maja, 3 więcej niż rok temu”).
 * Samo porównanie liczb. [day] zapisuje datę poprzedniego wyniku.
 */
fun labSinceText(list: List<Lab>, day: (LocalDate) -> String): String {
    val last = list.lastOrNull() ?: return ""
    val prev = list.getOrNull(list.size - 2) ?: return "pierwszy wynik, linia pojawi się po drugim"
    fun than(from: Double, whenText: String): String {
        val by = Math.round((last.value - from) * 1000) / 1000.0
        return if (by == 0.0) "tyle samo co $whenText" else "${lnum(abs(by))} ${if (by > 0) "więcej" else "mniej"} niż $whenText"
    }
    val year = labYearAgo(list)?.takeIf { it.id != prev.id }
    return than(prev.value, day(prev.date)) + if (year != null) ", ${than(year.value, "rok temu")}" else ""
}
