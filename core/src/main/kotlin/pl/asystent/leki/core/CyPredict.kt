package pl.asystent.leki.core

import java.time.LocalDate

/** Rozkład dyskretny: wartość → prawdopodobieństwo. */
typealias Pmf = Map<Int, Double>

/** Poziom okna płodnego dla dnia. */
enum class CyLevel { High, Mid, Low }
enum class CyConfidence { Low, Mid, High }

/**
 * Metoda kalendarzowa (np. Mayo Clinic, Family Planning Handbook): pierwszy dzień płodny = najkrótszy cykl − 18, ostatni = najdłuższy − 11
 * (z co najmniej 6 ostatnich cykli). [standardDays]: ostatnie 6 cykli mają 26–32 dni.
 */
data class CyCalendarRule(val from: Int, val to: Int, val n: Int, val standardDays: Boolean)
data class CyNext(val date: LocalDate, val from: LocalDate, val to: LocalDate)
data class CyRun(val from: LocalDate, val to: LocalDate, val peak: LocalDate)

class CyPrediction(
    /** Względna szansa poczęcia dla każdej daty (suma po cyklach). */
    val fertility: Map<LocalDate, Double>,
    /** Prawdopodobieństwo, że dzień należy do okna płodnego; z niego wynikają poziomy w kalendarzu. */
    val window: Map<LocalDate, Double>,
    val calendar: CyCalendarRule?, val nextPeriods: List<CyNext>,
    val lengthMedian: Int, val lengthLow: Int, val lengthHigh: Int, val lengthSd: Double,
    val confidence: CyConfidence, val expectedOvulation: LocalDate?, val lhUsed: Boolean, val overdueDays: Int, val nextRun: CyRun?,
    /** Brak prognozy bieżącego cyklu: historia nie ma tak długich cykli albo prognozy są wyłączone w ustawieniach. */
    val noForecast: Boolean, val mode: CyMode,
)

/**
 * Prognoza z dziennika. To przeniesiona bez zmian logika dawnego modułu TypeScript; pilnują jej `CyRulesTest` (reguły po kolei) i `CyParityTest` (zapisane wyniki wzorca).
 * Progi i wagi zmieniać tylko ze źródłem i testem.
 */
object CyPredict {
    /** Względna szansa poczęcia przy stosunku w dniu względem owulacji (−5..+1); wartości orientacyjne wg Wilcox i wsp., NEJM 1995 (dzień +1 ustawiony ostrożnie). */
    private val FERTILITY = doubleArrayOf(0.10, 0.16, 0.14, 0.27, 0.31, 0.33, 0.05)
    const val MAX_FERTILITY = 0.33
    /** „Wysokie ryzyko”: co najmniej 50% szans, że dzień jest w oknie płodnym; „możliwe”: 20–50%. */
    const val WIN_HIGH = 0.5
    const val WIN_MID = 0.2

    fun level(q: Double): CyLevel = if (q >= WIN_HIGH) CyLevel.High else if (q >= WIN_MID) CyLevel.Mid else CyLevel.Low

    /** Parametry zależne od wieku: po 45. roku życia cykle są mniej przewidywalne, więc rozkłady są szersze, a pewność prognozy ograniczona. */
    private class Profile(val kernel: List<Int>, val prior: Int, val lutealSpread: Int, val cap: CyConfidence)
    private fun profile(band: String) = when (band) {
        "51+" -> Profile(listOf(1, 2, 3, 4, 3, 2, 1), 14, 4, CyConfidence.Low)
        "46-50" -> Profile(listOf(1, 2, 3, 2, 1), 10, 3, CyConfidence.Mid)
        else -> Profile(listOf(1, 2, 1), 7, 2, CyConfidence.High)
    }

    fun calendarRule(lengths: List<Int>): CyCalendarRule? {
        val l = lengths.takeLast(12)
        if (l.size < 6) return null
        return CyCalendarRule(maxOf(1, l.min() - 18), maxOf(1, l.max() - 11), l.size, l.takeLast(6).all { it in 26..32 })
    }

    private fun <K> MutableMap<K, Double>.add(k: K, v: Double) { this[k] = (this[k] ?: 0.0) + v }
    private fun normalize(p: Pmf): Pmf { val s = p.values.sum(); return if (s <= 0) emptyMap() else p.mapValues { it.value / s } }
    private fun convolve(a: Pmf, b: Pmf): Pmf { val out = LinkedHashMap<Int, Double>(); for ((x, px) in a) for ((y, py) in b) out.add(x + y, px * py); return out }
    private fun quantile(p: Pmf, q: Double): Int {
        var acc = 0.0
        val keys = p.keys.sorted()
        for (k in keys) { acc += p.getValue(k); if (acc >= q - 1e-12) return k }
        return keys.lastOrNull() ?: 0
    }
    private fun sd(p: Pmf): Double { val m = p.entries.sumOf { it.key * it.value }; return Math.sqrt(p.entries.sumOf { it.value * (it.key - m) * (it.key - m) }) }

    /**
     * Rozkład długości cyklu: ostatnie 8 cykli z wagą malejącą z wiekiem (0,85 na cykl), rozmyte jądrem; przy mniej niż 3 cyklach
     * dokładany jest łagodny rozkład a priori (szerszy, bo rozrzut długości cyklu między osobami jest duży).
     */
    private fun lengthPmf(lengths: List<Int>, fallback: Int, prof: Profile): Pmf {
        val recent = lengths.takeLast(8)
        val p = LinkedHashMap<Int, Double>()
        val half = (prof.kernel.size - 1) / 2; val ksum = prof.kernel.sum()
        recent.forEachIndexed { i, len ->
            val w = Math.pow(0.85, (recent.size - 1 - i).toDouble())
            prof.kernel.forEachIndexed { j, kw -> p.add(len + j - half, w * kw / ksum) }
        }
        val missing = maxOf(0, 3 - recent.size); val norm = (prof.prior + 1) * (prof.prior + 1)
        if (missing > 0) for (d in -prof.prior..prof.prior) p.add(fallback + d, missing.toDouble() * (prof.prior + 1 - Math.abs(d)) / norm)
        return normalize(p)
    }

    /** Faza lutealna zwykle 12–16 dni (środek 14); rozrzut rośnie z wiekiem. */
    private fun lutealPmf(center: Int, spread: Int): Pmf = normalize((-spread..spread).associate { center + it to (spread + 1.0 - Math.abs(it)) })

    /** Rozkład ograniczony do wartości ≥ [min]; null, gdy zostaje zaniedbywalna masa. */
    private fun conditionOn(p: Pmf, min: Int): Pmf? { val f = p.filterKeys { it >= min }; return if (f.values.sum() < 0.02) null else normalize(f) }

    /** Początek ostatniej serii dodatnich testów LH (testy w odstępie ≤2 dni to jedna seria). */
    private fun lhRunStart(ds: List<LocalDate>): LocalDate? {
        var i = ds.size - 1
        while (i > 0 && dd(ds[i - 1], ds[i]) <= 2) i--
        return ds.getOrNull(i)
    }

    private val LH_OFFSETS: Pmf = mapOf(0 to 0.25, 1 to 0.5, 2 to 0.25)

    fun predict(hist: CyHistory, entries: List<CyEntry>, settings: CySettings, today: LocalDate): CyPrediction {
        val fert = HashMap<LocalDate, Double>(); val win = HashMap<LocalDate, Double>()
        /** Dokłada wagi dni dla owulacji w dniu [base] + przesunięcie z rozkładu [off]. */
        fun ovulations(base: LocalDate, off: Pmf, sign: Int = 1) {
            for ((o, p) in off) for (k in -5..1) { val d = base.plusDays((sign * o + k).toLong()); fert.add(d, p * FERTILITY[k + 5]); win.add(d, p) }
        }
        val prof = profile(settings.ageBand); val mode = settings.mode
        val luteal = lutealPmf(settings.lutealDays, prof.lutealSpread)
        val lhAll = entries.filter { it.type == CyType.LH && it.result != "neg" }.map { it.date }.distinct().sorted()
        /*
         * Wiarygodny test LH w cyklu: nie w trakcie miesiączki ani tuż po niej (to zwykle słaby, przypadkowy wynik), nie później niż 9 dni przed
         * następnym okresem (faza lutealna jest dłuższa) i nie w przyszłości; przy kilku seriach liczy się ostatnia.
         */
        fun lhIn(start: LocalDate, end: LocalDate?): LocalDate? = lhRunStart(lhAll.filter { d ->
            d >= start && (end == null || d < end) && d <= today && dd(start, d) >= hist.bleedLen + 3 && (end == null || dd(d, end) >= 9)
        })

        // 1) cykle zakończone: owulacja wstecz od rzeczywistego następnego okresu albo od testu LH
        for (c in hist.cycles) {
            val lh = lhIn(c.start, c.end)
            if (lh != null) ovulations(lh, LH_OFFSETS) else ovulations(c.end, luteal, -1)
        }

        val lengths = hist.cycles.map { it.days }
        val base = lengthPmf(lengths, settings.averageCycleLength, prof)
        val n = minOf(8, lengths.size)
        val med = quantile(base, 0.5); val low = quantile(base, 0.1); val high = quantile(base, 0.9); val spread = sd(base)
        // pewność: „wysoka” dopiero od 6 cykli, a po 45. roku życia ograniczona (cykle bywają bezowulacyjne i nieregularne)
        val conf = minOf(prof.cap, when {
            n < 3 -> CyConfidence.Low
            spread <= 2.5 -> if (n >= 6) CyConfidence.High else CyConfidence.Mid
            spread <= 4.5 -> CyConfidence.Mid
            else -> CyConfidence.Low
        })
        var calendar: CyCalendarRule? = null; val next = ArrayList<CyNext>(); var ovulation: LocalDate? = null
        var lhUsed = false; var overdue = 0; var run: CyRun? = null; var noForecast = false
        fun done(clear: Boolean = false): CyPrediction {
            if (clear) { fert.clear(); win.clear() }
            return CyPrediction(fert, win, calendar, next, med, low, high, spread, conf, ovulation, lhUsed, overdue, run, noForecast, mode)
        }
        if (mode == CyMode.Pause) { noForecast = true; return done(clear = true) }
        if (mode == CyMode.Normal) calendar = calendarRule(lengths)
        val last = hist.lastStart ?: return done(clear = mode == CyMode.Hormonal)

        // 2) bieżący cykl: okresu jeszcze nie ma, więc może zacząć się dopiero dziś lub później
        val since = maxOf(0, dd(last, today))
        val lh0 = lhIn(last, null)
        var s0: Pmf? = null
        // „spóźnienie” liczymy od końca własnego zakresu (80%): z rozkładu długości cykli albo, przy wiarygodnym teście LH, z prognozy opartej na owulacji
        val ownLimit = maxOf(high, med + 1)
        var overdueFrom = ownLimit
        if (lh0 != null) {
            // owulacja ≈ dzień testu + 1, następny okres po fazie lutealnej
            val s = convolve(LH_OFFSETS.mapKeys { dd(last, lh0) + it.key }, luteal)
            overdueFrom = quantile(s, 0.9)
            s0 = conditionOn(s, since)
        }
        if (s0 == null) { if (lh0 != null) overdueFrom = maxOf(overdueFrom, ownLimit); s0 = conditionOn(base, since) }
        overdue = maxOf(0, since - overdueFrom)
        if (s0 == null) { noForecast = true; return done(clear = mode == CyMode.Hormonal) }

        // 3) kolejne okresy: rozkład przesunięcia (dni od ostatniego startu)
        var s: Pmf = s0
        for (k in 0 until 3) {
            if (k > 0) s = convolve(s, base)
            next.add(CyNext(last.plusDays(quantile(s, 0.5).toLong()), last.plusDays(quantile(s, 0.1).toLong()), last.plusDays(quantile(s, 0.9).toLong())))
            if (k == 0 && lh0 != null) { lhUsed = true; ovulations(lh0, LH_OFFSETS); continue }
            val ov = convolve(s, luteal.mapKeys { -it.key })
            // owulacja nie może wypaść w trakcie miesiączki
            val use = normalize(ov.filterKeys { it >= hist.bleedLen }).ifEmpty { ov }
            ovulations(last, use)
            if (k == 0) ovulation = last.plusDays(quantile(use, 0.5).toLong())
        }
        // bez testu LH i przy dużym rozrzucie cykli jedna data owulacji byłaby zgadywaniem
        if (lhUsed) ovulation = lh0!!.plusDays(1) else if (spread > 2.5) ovulation = null
        if (mode == CyMode.Hormonal) { calendar = null; ovulation = null; lhUsed = false; return done(clear = true) }

        // 4) najbliższe okno: pierwszy ciągły przedział dni z oknem co najmniej „możliwym”, który nie skończył się przed dziś
        val days = ArrayList<LocalDate>()
        for (i in 0..90L) { val d = today.plusDays(i); if ((win[d] ?: 0.0) >= WIN_MID) days.add(d) else if (days.isNotEmpty()) break }
        if (days.isNotEmpty()) {
            var peak = days[0]
            for (d in days) if ((fert[d] ?: 0.0) > (fert[peak] ?: 0.0)) peak = d
            run = CyRun(days.first(), days.last(), peak)
        }
        return done()
    }
}
