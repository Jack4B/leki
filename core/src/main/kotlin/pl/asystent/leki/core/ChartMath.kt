package pl.asystent.leki.core

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Obliczenia dla wykresów z przybliżaniem (oś czasu w minutach): okno widoku, podziałka osi, poziom szczegółowości (szerokość przedziału)
 * i grupowanie zdarzeń leżących blisko siebie. Bez zależności od Androida, żeby dało się to przetestować na JVM.
 */
object ChartMath {
    /** Szerokości przedziałów (minuty) dla szczegółowego wykresu tętna: od 1 minuty do 2 godzin. */
    val LEVEL_MINUTES = listOf(1, 2, 5, 10, 15, 30, 60, 120)

    /** Kroki podziałki osi czasu (minuty): od 5 minut do 90 dni; każdy jest wielokrotnością pełnej minuty i zaczyna się o północy. */
    val TIME_STEPS = listOf(5, 10, 15, 30, 60, 120, 180, 360, 720, 1440, 2 * 1440, 7 * 1440, 14 * 1440, 30 * 1440, 90 * 1440).map { it.toDouble() }

    /** Okno widoku [a]..[b] dociągnięte do zakresu [xMin]..[xMax] przy szerokości co najmniej [minSpan] (zachowuje środek przy poszerzaniu). */
    fun clamp(a: Double, b: Double, xMin: Double, xMax: Double, minSpan: Double): Pair<Double, Double> {
        val full = max(0.0, xMax - xMin)
        val span = (b - a).coerceIn(min(minSpan, full), full)
        val lo = (if (b - a != span) (a + b) / 2 - span / 2 else a).coerceIn(xMin, xMax - span)
        return lo to lo + span
    }

    /** Przybliżenie (k > 1) albo oddalenie (k < 1) wokół punktu [cx], z dociągnięciem do zakresu. */
    fun zoom(v0: Double, v1: Double, cx: Double, k: Double, xMin: Double, xMax: Double, minSpan: Double): Pair<Double, Double> {
        val span = v1 - v0
        if (span <= 0 || k <= 0) return v0 to v1
        val ns = (span / k).coerceIn(min(minSpan, xMax - xMin), xMax - xMin)
        val a = cx - (cx - v0) * ns / span
        return clamp(a, a + ns, xMin, xMax, minSpan)
    }

    /** Przesunięcie okna o [dx] minut z dociągnięciem do zakresu (szerokość bez zmian). */
    fun pan(v0: Double, v1: Double, dx: Double, xMin: Double, xMax: Double, minSpan: Double): Pair<Double, Double> =
        clamp(v0 + dx, v1 + dx, xMin, xMax, minSpan)

    /**
     * Początkowe okno: od pierwszego do ostatniego miejsca z danymi albo zdarzeniem ([xs]), z marginesem [pad] szerokości po obu stronach
     * i co najmniej [minSpan]. Bez danych: cały zakres. Dzięki temu doba, w której zegarek był założony kilka godzin, nie jest ściśnięta w rogu.
     */
    fun fit(xs: List<Double>, xMin: Double, xMax: Double, minSpan: Double, pad: Double = 0.04): Pair<Double, Double> {
        val l = xs.filter { it in xMin..xMax }
        if (l.isEmpty()) return xMin to xMax
        val lo = l.min(); val hi = l.max()
        val m = max((hi - lo) * pad, minSpan * 0.1)
        return clamp(lo - m, hi + m, xMin, xMax, minSpan)
    }

    /** Najdrobniejszy poziom z [levels] (rosnąco), przy którym w oknie [span] mieści się najwyżej [maxPoints] przedziałów; inaczej najgrubszy. */
    fun level(span: Double, maxPoints: Int, levels: List<Int> = LEVEL_MINUTES): Int {
        require(levels.isNotEmpty())
        return levels.firstOrNull { span / it <= max(1, maxPoints) } ?: levels.last()
    }

    /** Krok podziałki osi czasu: najmniejszy z [steps], przy którym w oknie [span] jest najwyżej [maxTicks] podpisów. */
    fun timeStep(span: Double, maxTicks: Int, steps: List<Double> = TIME_STEPS): Double =
        steps.firstOrNull { span / it <= max(1, maxTicks) } ?: steps.last()

    /** Położenia podziałki: wielokrotności [step] w oknie [v0]..[v1] (włącznie z końcami). */
    fun ticks(v0: Double, v1: Double, step: Double): List<Double> {
        if (step <= 0 || v1 < v0) return emptyList()
        val out = ArrayList<Double>()
        var t = ceil(v0 / step - 1e-9) * step + 0.0 // + 0.0 zamienia -0.0 na 0.0
        while (t <= v1 + 1e-9 && out.size < 1000) { out.add(t); t += step }
        return out
    }

    /** „Ładny” krok osi wartości (1, 2, 2,5 albo 5 razy potęga 10) nie mniejszy niż [raw]. */
    fun niceStep(raw: Double): Double {
        if (raw <= 0 || raw.isNaN()) return 1.0
        val mag = 10.0.pow(floor(log10(raw)))
        return listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * mag }.first { it >= raw - 1e-12 }
    }

    /**
     * Grupy zdarzeń leżących bliżej niż [tol] od poprzedniego (w jednostkach osi, np. minutach odpowiadających kilku pikselom). Wynik: listy
     * indeksów do [xs], posortowane po położeniu. Na gęstej osi zamiast kilkunastu linii obok siebie rysuje się jeden znacznik z liczbą.
     */
    fun cluster(xs: List<Double>, tol: Double): List<List<Int>> {
        val order = xs.indices.sortedBy { xs[it] }
        val out = ArrayList<MutableList<Int>>()
        var last = Double.NEGATIVE_INFINITY
        order.forEach { i ->
            if (out.isEmpty() || abs(xs[i] - last) > tol) out.add(mutableListOf(i)) else out.last().add(i)
            last = xs[i]
        }
        return out
    }
}
