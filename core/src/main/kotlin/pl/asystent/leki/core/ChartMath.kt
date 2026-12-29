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

    /** Liczba wartości z [xs] (rosnąco) w oknie [a]..[b], wyszukiwaniem binarnym. */
    fun countIn(xs: DoubleArray, a: Double, b: Double): Int {
        fun lower(v: Double): Int { var lo = 0; var hi = xs.size; while (lo < hi) { val m = (lo + hi) ushr 1; if (xs[m] < v) lo = m + 1 else hi = m }; return lo }
        fun upper(v: Double): Int { var lo = 0; var hi = xs.size; while (lo < hi) { val m = (lo + hi) ushr 1; if (xs[m] <= v) lo = m + 1 else hi = m }; return lo }
        return if (b < a) 0 else upper(b) - lower(a)
    }

    /**
     * Indeks najdrobniejszego poziomu (poziomy od najdrobniejszego), którego widocznych punktów ([counts]) jest najwyżej [maxPoints];
     * inaczej ostatni. Liczenie faktycznych punktów (a nie szerokości okna) sprawdza się też przy rzadkich pomiarach, np. ciśnienia.
     */
    fun pickByCount(counts: List<Int>, maxPoints: Int): Int {
        require(counts.isNotEmpty())
        return counts.indexOfFirst { it <= max(1, maxPoints) }.takeIf { it >= 0 } ?: counts.lastIndex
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

    /**
     * Grupy zdarzeń do paska pod wykresem: kolejne zdarzenia nie dalej niż [tol] od pierwszego w grupie. W odróżnieniu od [cluster] gęsty ciąg
     * (dawka codziennie rano i wieczorem) nie zlewa się w jedną grupę, tylko w równo rozłożone znaczniki.
     */
    fun thin(xs: List<Double>, tol: Double): List<List<Int>> {
        val out = ArrayList<MutableList<Int>>()
        var first = 0.0
        xs.indices.sortedBy { xs[it] }.forEach { i ->
            if (out.isEmpty() || xs[i] - first > tol) { out.add(mutableListOf(i)); first = xs[i] } else out.last().add(i)
        }
        return out
    }

    /** Indeks wartości z [xs] (rosnąco) najbliższej [x], tylko spośród leżących w oknie [a]..[b]; -1, gdy żadna w nim nie leży. */
    fun nearest(xs: DoubleArray, x: Double, a: Double, b: Double): Int {
        var best = -1
        for (i in xs.indices) if (xs[i] in a..b && (best < 0 || abs(xs[i] - x) < abs(xs[best] - x))) best = i
        return best
    }

    /**
     * Wartości krzywej ([monotoneSlopes]) w [n] równych odstępach okna [v0]..[v1]; NaN przed pierwszym punktem, za ostatnim i w przerwach
     * dłuższych niż [gap]. Służy do płynnego przejścia między poziomami szczegółowości i zakresami. [straight] = zwykła łamana.
     */
    fun sample(xs: DoubleArray, ys: DoubleArray, gap: Double, v0: Double, v1: Double, n: Int, straight: Boolean = false): DoubleArray {
        require(xs.size == ys.size && n >= 2)
        val out = DoubleArray(n) { Double.NaN }
        // nachylenia osobno dla każdego odcinka bez przerw, tak samo jak przy rysowaniu
        val m = DoubleArray(xs.size)
        var s = 0
        for (i in 1..xs.size) if (i == xs.size || xs[i] - xs[i - 1] > gap) { monotoneSlopes(xs.copyOfRange(s, i), ys.copyOfRange(s, i)).copyInto(m, s); s = i }
        var j = 0
        for (k in 0 until n) {
            val x = v0 + (v1 - v0) * k / (n - 1)
            while (j < xs.size - 1 && xs[j + 1] <= x) j++
            if (xs.isEmpty() || x < xs[j]) continue
            if (x == xs[j]) { out[k] = ys[j]; continue }
            if (j == xs.size - 1 || xs[j + 1] - xs[j] > gap) continue
            val h = xs[j + 1] - xs[j]
            if (straight) { out[k] = ys[j] + (ys[j + 1] - ys[j]) * (x - xs[j]) / h; continue }
            val t = (x - xs[j]) / h; val t2 = t * t; val t3 = t2 * t
            out[k] = (2 * t3 - 3 * t2 + 1) * ys[j] + (t3 - 2 * t2 + t) * h * m[j] + (-2 * t3 + 3 * t2) * ys[j + 1] + (t3 - t2) * h * m[j + 1]
        }
        return out
    }

    /** Wartość wejściowa do grupowania: położenie [x] i zakres [lo]..[hi] z wartością główną [mid]. */
    data class Value(val x: Double, val lo: Double, val mid: Double, val hi: Double)

    /** Grupa wartości z przedziału [start], [start] + szerokość: najniższa, średnia z wartości głównych, najwyższa i liczba wartości [n]. */
    data class Bin(val start: Double, val x: Double, val lo: Double, val mid: Double, val hi: Double, val n: Int)

    /**
     * Grupowanie wartości w przedziały szerokości [step] liczone od [origin] (np. dni w tygodnie albo 30-dniowe okresy): najniższa z najniższych,
     * średnia z wartości głównych, najwyższa z najwyższych; [Bin.x] to środek przedziału, a w ostatnim, niepełnym środek części przed [end], żeby
     * punkt nie wypadł za końcem osi. Puste przedziały są pomijane.
     */
    fun bin(values: List<Value>, origin: Double, step: Double, end: Double = Double.POSITIVE_INFINITY): List<Bin> {
        require(step > 0)
        return values.groupBy { floor((it.x - origin) / step + 1e-9).toLong() }.toSortedMap().map { (k, l) ->
            val start = origin + k * step
            Bin(start, (start + min(start + step, max(end, l.maxOf { it.x }))) / 2, l.minOf { it.lo }, l.map { it.mid }.average(), l.maxOf { it.hi }, l.size)
        }
    }

    /**
     * Nachylenia krzywej monotonicznej (Fritsch–Carlson) przez punkty ([xs] rosnąco): krzywa przechodzi dokładnie przez wartości, a między
     * nimi nie wychodzi poza sąsiednie wartości (bez sztucznych „górek” i „dołków”), w lokalnym szczycie lub dołku jest płaska.
     * Służy tylko do rysowania gładkiej linii; same wartości się nie zmieniają.
     */
    fun monotoneSlopes(xs: DoubleArray, ys: DoubleArray): DoubleArray {
        val n = xs.size
        require(ys.size == n)
        if (n < 2) return DoubleArray(n)
        val d = DoubleArray(n - 1) { i -> (ys[i + 1] - ys[i]) / max(1e-12, xs[i + 1] - xs[i]) }
        val m = DoubleArray(n)
        m[0] = d[0]; m[n - 1] = d[n - 2]
        for (i in 1 until n - 1) m[i] = if (d[i - 1] * d[i] <= 0) 0.0 else (d[i - 1] + d[i]) / 2
        for (i in 0 until n - 1) {
            if (d[i] == 0.0) { m[i] = 0.0; m[i + 1] = 0.0; continue }
            val a = m[i] / d[i]; val b = m[i + 1] / d[i]
            val s = a * a + b * b
            if (s > 9) { val t = 3 / kotlin.math.sqrt(s); m[i] = t * a * d[i]; m[i + 1] = t * b * d[i] }
        }
        return m
    }
}
