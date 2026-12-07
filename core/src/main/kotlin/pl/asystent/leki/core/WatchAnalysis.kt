package pl.asystent.leki.core

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Zakres odniesienia dla dorosłych w spoczynku z opublikowanego źródła. Służy tylko do opisu („w typowym zakresie”, „poniżej typowego zakresu”)
 * i do pasma na wykresie; aplikacja nie stawia rozpoznań. Zmiana wartości wymaga źródła i testu (CLAUDE.md).
 */
data class WatchRef(val lo: Double, val hi: Double, val text: String, val source: String)

object WatchRefs {
    /** Mayo Clinic, „Heart rate: What's normal?”: u dorosłych 60–100/min, u bardzo wytrenowanych sportowców bliżej 40/min. */
    val RESTING_HR = WatchRef(60.0, 100.0, "typowe tętno spoczynkowe dorosłych: 60–100/min (u osób wytrenowanych bywa bliżej 40/min)", "Mayo Clinic, Heart rate: What's normal?")
    /** Mayo Clinic, „Hypoxemia”: zdrowe odczyty pulsoksymetru 95–100%, poniżej 90% to wartość niska. */
    val SPO2 = WatchRef(95.0, 100.0, "typowa saturacja: 95–100%, poniżej 90% to wartość niska", "Mayo Clinic, Hypoxemia")
    const val SPO2_LOW = 90.0
    /** American Lung Association: typowa częstość oddechu dorosłego w spoczynku 12–20/min. */
    val RESP = WatchRef(12.0, 20.0, "typowa częstość oddechu dorosłych w spoczynku: 12–20/min", "American Lung Association")
}

/** Jedno spostrzeżenie: [note] = wartość poza typowym zakresem albo coś do pokazania lekarzowi (wyróżnione), inaczej informacja. */
data class WatchFinding(val title: String, val text: String, val note: Boolean = false)

/** Seria dzienna do wykresu (te same wykresy co wyniki badań, z pasmem typowego zakresu, jeśli jest). */
data class WatchSeries(val title: String, val source: String, val unit: String, val ref: WatchRef?, val points: List<Pair<LocalDate, Double>>) {
    fun marker(): Marker = Marker("watch", title, unit, ref?.lo, ref?.hi)
    fun labs(): List<Lab> = points.map { (d, v) -> Lab("w" + d, d, "watch", v) }
    fun chart(): LabChartGeo? = if (points.size >= 2) labChart(labs(), marker()) else null
}

/**
 * Opis danych z zegarka: porównanie z opublikowanymi zakresami dla dorosłych ([WatchRefs]) i z własną średnią z poprzednich 4 tygodni,
 * różnice między zegarkami. Tylko opis liczb z kontekstem; bez rozpoznań i zaleceń leczenia.
 */
object WatchAnalysis {
    /** Okno bieżące i okres odniesienia (własna średnia). */
    const val WINDOW = 7
    const val BASELINE = 28
    /** Od jakiej różnicy średnich (uderzeń/min) zegarki uznajemy za rozbieżne w opisie. */
    const val SOURCES_DIFF = 8

    private fun avg(l: List<Double>) = if (l.isEmpty()) null else l.average()
    private fun n0(v: Double) = v.roundToInt().toString()
    private fun signed(d: Double, dec: Boolean = false): String {
        val r = if (dec) Vitals.r1(d) else d.roundToInt().toDouble()
        return (if (r > 0) "+" else if (r < 0) "−" else "±") + (if (dec) lnum(abs(r)) else abs(r).roundToInt().toString())
    }

    private fun baselineText(cur: Double?, base: Double?, unit: String, dec: Boolean = false): String {
        if (cur == null || base == null) return ""
        val c = if (dec) lnum(Vitals.r1(cur)) else n0(cur)
        val b = if (dec) lnum(Vitals.r1(base)) else n0(base)
        return " Ostatnie $WINDOW dni: $c$unit, 4 tygodnie wcześniej: $b$unit (${signed(cur - base, dec)})."
    }

    /** Spostrzeżenia dla okna [WINDOW] dni kończącego się [today], osobno dla każdego źródła. */
    fun findings(s: AppState, today: LocalDate): List<WatchFinding> {
        val from = today.minusDays(WINDOW - 1L)
        val bFrom = from.minusDays(BASELINE.toLong())
        fun inWin(d: LocalDate) = d >= from && d <= today
        fun inBase(d: LocalDate) = d >= bFrom && d < from
        val out = ArrayList<WatchFinding>()

        s.hr.groupBy { it.source }.toSortedMap(compareBy { HeartRate.sourceLabel(it) }).forEach { (src, days) ->
            val label = HeartRate.sourceLabel(src)
            val win = days.filter { inWin(it.date) }
            if (win.isEmpty()) return@forEach
            val base = days.filter { inBase(it.date) }
            val rest = avg(win.mapNotNull { it.resting?.toDouble() })
            if (rest != null) {
                val r = WatchRefs.RESTING_HR
                val where = when {
                    rest < r.lo -> "poniżej typowego zakresu"
                    rest > r.hi -> "powyżej typowego zakresu"
                    else -> "w typowym zakresie"
                }
                val extra = when {
                    rest < r.lo -> " Niskie tętno spoczynkowe jest częste u osób aktywnych fizycznie i w czasie snu; obniżają je też niektóre leki, m.in. część leków na nadciśnienie. Warto pokazać lekarzowi, zwłaszcza przy zawrotach głowy, osłabieniu albo omdleniach."
                    rest > r.hi -> " Warto pokazać lekarzowi."
                    else -> ""
                }
                out.add(WatchFinding("Tętno spoczynkowe · $label", "Średnio ${n0(rest)}/min: $where (${r.text}; ${r.source}).$extra" +
                    baselineText(rest, avg(base.mapNotNull { it.resting?.toDouble() }), "/min"), rest < r.lo || rest > r.hi))
            }
            val a = avg(win.map { it.avg.toDouble() })!!
            out.add(WatchFinding("Tętno w ciągu dnia · $label", "Średnia dzienna ${n0(a)}/min, najniżej ${win.minOf { it.min }}, najwyżej ${win.maxOf { it.max }}. " +
                "Średnia z całej doby obejmuje ruch i sen, więc nie ma dla niej jednej normy." + baselineText(a, avg(base.map { it.avg.toDouble() }), "/min")))
        }

        // dwa zegarki tego samego dnia: różnice czujników i pory noszenia
        val bySrc = s.hr.filter { inWin(it.date) }.groupBy { it.source }
        if (bySrc.size >= 2) {
            val avgs = bySrc.mapValues { (_, l) -> l.map { it.avg }.average() }
            val hi = avgs.maxBy { it.value }; val lo = avgs.minBy { it.value }
            if (hi.value - lo.value >= SOURCES_DIFF) out.add(WatchFinding("Różnice między zegarkami",
                "${HeartRate.sourceLabel(hi.key)} pokazuje średnio ${n0(hi.value)}/min, a ${HeartRate.sourceLabel(lo.key)} ${n0(lo.value)}/min. " +
                    "Część różnicy wynika z innych czujników i z tego, kiedy który zegarek jest noszony (np. tylko w nocy albo tylko w dzień)."))
        }

        s.vitals.groupBy { it.kind to it.source }.toSortedMap(compareBy<Pair<VitalKind, String>>({ it.first.ordinal }, { HeartRate.sourceLabel(it.second) })).forEach { (k, days) ->
            val (kind, src) = k
            val label = HeartRate.sourceLabel(src)
            val win = days.filter { inWin(it.date) }
            if (win.isEmpty()) return@forEach
            val base = days.filter { inBase(it.date) }
            val a = avg(win.map { it.avg })!!
            val b = avg(base.map { it.avg })
            when (kind) {
                VitalKind.Spo2 -> {
                    val r = WatchRefs.SPO2
                    val low = win.sumOf { it.low }; val n = win.sumOf { it.n }; val mn = win.minOf { it.min }
                    val where = if (a < r.lo) "poniżej typowego zakresu" else "w typowym zakresie"
                    val lowText = if (low > 0) " Odczyty poniżej ${n0(WatchRefs.SPO2_LOW)}%: $low z $n (najniżej ${lnum(mn)}%). Zegarek mierzy saturację mniej dokładnie niż pulsoksymetr na palec; powtarzające się nocne spadki warto omówić z lekarzem (bywają związane m.in. z bezdechem w czasie snu)." else ""
                    out.add(WatchFinding("${kind.label} · $label", "Średnio ${lnum(Vitals.r1(a))}%: $where (${r.text}; ${r.source}).$lowText" + baselineText(a, b, "%", dec = true), a < r.lo || low > 0))
                }
                VitalKind.Resp -> {
                    val r = WatchRefs.RESP
                    val over = win.count { it.max > r.hi }
                    val where = when { a < r.lo -> "poniżej typowego zakresu"; a > r.hi -> "powyżej typowego zakresu"; else -> "w typowym zakresie" }
                    val overText = if (over > 0 && a <= r.hi) " W $over ${plN(over, "dniu", "dniach", "dniach")} najwyższy odczyt przekroczył ${n0(r.hi)}/min." else ""
                    out.add(WatchFinding("${kind.label} · $label", "Średnio ${lnum(Vitals.r1(a))}/min: $where (${r.text}; ${r.source}). Zegarki mierzą oddech zwykle w czasie snu.$overText" +
                        baselineText(a, b, "/min", dec = true), a < r.lo || a > r.hi))
                }
                VitalKind.Hrv -> out.add(WatchFinding("${kind.label} · $label",
                    "Średnio ${lnum(Vitals.r1(a))} ms. HRV jest bardzo indywidualna i zależy m.in. od wieku i pory pomiaru, więc nie ma jednej normy; sens ma porównanie z własną średnią." +
                        baselineText(a, b, " ms", dec = true)))
            }
        }
        return out
    }

    /** Serie do wykresów z okresu [from]..[to]: tętno spoczynkowe, średnie dzienne, saturacja, oddech i HRV (każde źródło osobno, od 2 dni). */
    fun series(s: AppState, from: LocalDate, to: LocalDate): List<WatchSeries> {
        fun ok(d: LocalDate) = d >= from && d <= to
        val out = ArrayList<WatchSeries>()
        s.hr.filter { ok(it.date) }.groupBy { it.source }.toSortedMap(compareBy { HeartRate.sourceLabel(it) }).forEach { (src, l) ->
            val rest = l.mapNotNull { d -> d.resting?.let { d.date to it.toDouble() } }
            if (rest.size >= 2) out.add(WatchSeries("Tętno spoczynkowe", src, "/min", WatchRefs.RESTING_HR, rest))
            if (l.size >= 2) out.add(WatchSeries("Średnie tętno dzienne", src, "/min", null, l.map { it.date to it.avg.toDouble() }))
        }
        s.vitals.filter { ok(it.date) }.groupBy { it.kind to it.source }.toSortedMap(compareBy<Pair<VitalKind, String>>({ it.first.ordinal }, { HeartRate.sourceLabel(it.second) })).forEach { (k, l) ->
            if (l.size < 2) return@forEach
            val ref = when (k.first) { VitalKind.Spo2 -> WatchRefs.SPO2; VitalKind.Resp -> WatchRefs.RESP; VitalKind.Hrv -> null }
            out.add(WatchSeries(k.first.label, k.second, k.first.unit, ref, l.map { it.date to it.avg }))
        }
        return out
    }

    const val NOTE = "Opis porównuje liczby z typowymi zakresami dla dorosłych i z własną średnią; nie jest oceną lekarską ani rozpoznaniem."

    /** Część raportu dla lekarza: spostrzeżenia i wykresy z okresu raportu (puste bez danych). */
    fun reportHtml(s: AppState, per: Period): String {
        val series = series(s, per.from, per.to)
        val found = findings(s, per.to)
        if (series.isEmpty() && found.isEmpty()) return ""
        val h = StringBuilder("<h4>Dane z zegarka: porównanie z zakresami i wykresy</h4>")
        if (found.isNotEmpty()) {
            h.append("<ul style=\"margin:4px 0 8px;padding-left:18px\">")
            found.forEach { f -> h.append("<li class=\"li\">").append(if (f.note) "<b>" else "").append(esc(f.title)).append(if (f.note) "</b>" else "").append(": ").append(esc(f.text)).append("</li>") }
            h.append("</ul>")
        }
        if (series.isNotEmpty()) {
            h.append("<div class=\"imgs\" style=\"gap:10px\">")
            series.forEach { sr ->
                sr.chart()?.let { g ->
                    h.append("<figure style=\"width:86mm\"><div class=\"rp-lab\" style=\"margin:4px 0 2px\">").append(esc(sr.title)).append(" · ").append(esc(HeartRate.sourceLabel(sr.source)))
                        .append(" (").append(esc(if (sr.unit == "/min") "na minutę" else sr.unit)).append(")</div>").append(labChartSvg(g, sr.title)).append("</figure>")
                }
            }
            h.append("</div>")
            h.append("<p class=\"muted\" style=\"margin:4px 0 0\">Zielone pasmo: typowy zakres dla dorosłych (źródła w opisie). Punkty poza pasmem są wyróżnione.</p>")
        }
        h.append("<p class=\"muted\" style=\"margin:4px 0 0\">").append(esc(NOTE)).append("</p>")
        return h.toString()
    }

    /** Część tekstu dla AI: spostrzeżenia z ostatnich dni okresu; null bez danych. */
    fun aiLines(s: AppState, per: Period): List<String>? {
        val found = findings(s, per.to)
        if (found.isEmpty()) return null
        return listOf("### Dane z zegarka: porównanie z typowymi zakresami (opis, nie ocena)", "") +
            found.map { "- ${it.title}: ${it.text}" } + listOf("- Uwaga: $NOTE")
    }
}
