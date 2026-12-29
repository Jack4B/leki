package pl.asystent.leki.core

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

// ---------- Badania na jednej osi: normy wszystkich parametrów sprowadzone do wspólnego pola ----------

enum class LabSide { Below, In, Above }

/** Wynik na wspólnej osi: [at] to położenie 0..1, a zakres odniesienia każdego parametru zajmuje to samo pole [LabAxis.LO]..[LabAxis.HI]. */
data class LabDot(val row: LabRow, val side: LabSide, val at: Float) {
    val id: String get() = row.marker.id
    val out: Boolean get() = side != LabSide.In
}

/** Ostatnie wyniki parametrów od najniższego położenia na osi; [noRange] = ile parametrów nie ma zakresu, więc nie da się ich ocenić. */
data class LabAxis(val dots: List<LabDot>, val noRange: Int, val latest: LocalDate?) {
    val inNorm: Int get() = dots.count { !it.out }

    /** Kropka zaznaczona na początku: wynik najdalej od swojego zakresu, a gdy wszystkie są w normie, najnowszy. */
    val first: LabDot? get() = dots.filter { it.out }.maxByOrNull { abs(it.at - 0.5f) } ?: dots.maxByOrNull { it.row.last!!.date }

    companion object { const val LO = 0.2f; const val HI = 0.8f }
}

/** Zakres odniesienia obowiązujący dla wyniku: własny (z badania), a gdy go nie ma, zakres parametru. */
fun labBounds(l: Lab, m: Marker): Pair<Double?, Double?> = if (l.lo != null || l.hi != null) l.lo to l.hi else m.lo to m.hi

private fun labDot(r: LabRow): LabDot? {
    val l = r.last ?: return null
    val (lo, hi) = labBounds(l, r.marker)
    if (lo == null && hi == null) return null
    // zakres z jedną granicą („do 3”, „od 30”): brakująca strona to zero albo dwukrotność granicy, żeby kropka stała tym bliżej granicy, im bliżej niej jest wynik
    val a = lo ?: minOf(0.0, hi!! - abs(hi))
    val b = hi ?: (lo!! + max(abs(lo), 1e-9))
    val span = (b - a).takeIf { it > 0 } ?: max(abs(b), 1e-9)
    return when {
        lo != null && l.value < lo -> LabDot(r, LabSide.Below, (0.14 - ((lo - l.value) / span).coerceIn(0.0, 1.0) * 0.10).toFloat())
        hi != null && l.value > hi -> LabDot(r, LabSide.Above, (0.86 + ((l.value - hi) / span).coerceIn(0.0, 1.0) * 0.10).toFloat())
        // margines od krawędzi pola, żeby wynik równy granicy był wyraźnie w normie
        else -> LabDot(r, LabSide.In, (0.23 + ((l.value - a) / span).coerceIn(0.0, 1.0) * 0.54).toFloat())
    }
}

fun labAxis(rows: List<LabRow>): LabAxis {
    val with = rows.filter { it.last != null }
    val dots = with.mapNotNull(::labDot).sortedBy { it.at }
    return LabAxis(dots, with.size - dots.size, with.maxOfOrNull { it.last!!.date })
}

/**
 * Rozsunięcie kropek w pionie, żeby się nie zasłaniały: dla położeń [x] zwraca odległości od linii środkowej, z odstępem środków co najmniej [gap]
 * (kolejność jak w [x]). Null, gdy przy tym odstępie kropki nie mieszczą się w [half] w górę i w dół.
 */
fun swarm(x: List<Float>, gap: Float, half: Float): List<Float>? {
    val y = FloatArray(x.size); val done = ArrayList<Int>()
    for (i in x.indices.sortedBy { x[it] }) {
        val near = done.filter { abs(x[it] - x[i]) < gap }
        // miejsca tuż przy sąsiadach i środek; wybieramy najbliższe linii środkowej
        val spots = listOf(0f) + near.flatMap { j -> val d = x[i] - x[j]; val h = sqrt(gap * gap - d * d); listOf(y[j] + h, y[j] - h) }
        y[i] = spots.filter { c -> near.all { j -> val dx = x[i] - x[j]; val dy = c - y[j]; dx * dx + dy * dy >= gap * gap * 0.998f } }.minByOrNull { abs(it) } ?: return null
        if (abs(y[i]) > half) return null
        done += i
    }
    return y.toList()
}

private val spelled = mapOf(LabSide.Below to "poniżej normy", LabSide.In to "w normie", LabSide.Above to "powyżej normy")

/** „poniżej normy 136-146”, „w normie do 3”; bez zakresu: „bez zakresu odniesienia”. */
fun labNormText(l: Lab, m: Marker): String {
    val r = rangeText(l, m)
    if (r.isEmpty()) return "bez zakresu odniesienia"
    return spelled.getValue(when (labFlag(l, m)) { "poniżej zakresu" -> LabSide.Below; "powyżej zakresu" -> LabSide.Above; else -> LabSide.In }) + " " + r
}

/** Podpis wiersza na liście: zakres z jednostką, a przy wyniku poza zakresem strona i tendencja („powyżej 3 mmol/l, maleje od 3 badań”). */
fun labRowNote(r: LabRow): String {
    val l = r.last ?: return ""
    val unit = r.marker.unit.let { if (it.isEmpty()) "" else " $it" }
    val (lo, hi) = labBounds(l, r.marker)
    val side = when (labFlag(l, r.marker)) {
        "" -> return (rangeText(l, r.marker) + unit).trim()
        "poniżej zakresu" -> "poniżej " + if (hi != null) rangeText(l, r.marker) else lnum(lo!!)
        else -> "powyżej " + if (lo != null) rangeText(l, r.marker) else lnum(hi!!)
    }
    val trend = labTrend(r.marker, r.list)?.takeIf { it.dir == LabDir.Up || it.dir == LabDir.Down }
    return side + unit + (trend?.let { ", " + it.text.replace(" badań", "\u00A0badań") } ?: "")
}
