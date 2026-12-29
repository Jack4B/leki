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

/**
 * Jedno spostrzeżenie. [note]: odchylenie (wartość poza typowym zakresem albo wyraźna zmiana względem własnej średniej), wyróżniane.
 * [causes]: możliwe przyczyny takiego odchylenia według [causesSource] (wiedza ogólna, nie rozpoznanie; do omówienia z lekarzem).
 */
data class WatchFinding(val title: String, val text: String, val note: Boolean = false, val causes: List<String> = emptyList(), val causesSource: String = "")

/** Możliwe przyczyny odchyleń według źródeł medycznych (tylko lista do rozmowy z lekarzem). Zmiana wymaga źródła i testu. */
object WatchCauses {
    const val LOW_HR_SRC = "Mayo Clinic, Bradycardia"
    val LOW_HR = listOf(
        "sen i dobra kondycja (40–60/min w czasie snu i u osób wytrenowanych bywa normą)",
        "leki, m.in. na nadciśnienie i zaburzenia rytmu serca, uspokajające, opioidy",
        "niedoczynność tarczycy",
        "zaburzenia elektrolitów (np. potasu, wapnia)",
        "bezdech w czasie snu",
        "choroby serca, np. zmiany w układzie przewodzącym z wiekiem",
    )
    const val HIGH_HR_SRC = "Mayo Clinic, Tachycardia"
    val HIGH_HR = listOf(
        "wysiłek, stres", "gorączka, infekcja", "kofeina, alkohol", "niedokrwistość", "nadczynność tarczycy",
        "zaburzenia elektrolitów", "niektóre leki", "zaburzenia rytmu serca",
    )
    const val LOW_SPO2_SRC = "Mayo Clinic, Hypoxemia"
    val LOW_SPO2 = listOf(
        "bezdech w czasie snu", "choroby płuc (np. POChP, zapalenie płuc, astma)", "przebywanie na dużej wysokości",
        "błąd pomiaru zegarka (ruch, luźny pasek, chłodne dłonie, słabe krążenie)",
    )
    const val HIGH_RESP_SRC = "American Lung Association; MedlinePlus"
    val HIGH_RESP = listOf("wysiłek", "gorączka, infekcja", "lęk, stres", "choroby płuc lub serca")
    const val LOW_HRV_SRC = "Harvard Health, Heart rate variability"
    val LOW_HRV = listOf("przewlekły stres", "słaby lub krótki sen", "mało ruchu", "niezdrowa dieta")
    /** Wzrost tętna spoczynkowego względem własnej średniej: część przyczyn szybszego tętna (Mayo Clinic, Tachycardia). */
    val HR_RISE = listOf("infekcja, gorączka", "stres, słaby sen", "alkohol, kofeina", "zmiana leków")
}

/** Seria dzienna do wykresu (te same wykresy co wyniki badań, z pasmem typowego zakresu, jeśli jest). */
data class WatchSeries(val title: String, val source: String, val unit: String, val ref: WatchRef?, val points: List<Pair<LocalDate, Double>>) {
    fun marker(): Marker = Marker("watch", title, unit, ref?.lo, ref?.hi)
    fun labs(): List<Lab> = points.map { (d, v) -> Lab("w" + d, d, "watch", v) }
    fun chart(): LabChartGeo? = if (points.size >= 2) labChart(labs(), marker()) else null
}

/**
 * Opis danych z zegarka: porównanie z opublikowanymi zakresami dla dorosłych ([WatchRefs]) i z własną średnią z poprzednich 4 tygodni,
 * różnice między zegarkami; przy odchyleniach możliwe przyczyny ze źródłem ([WatchCauses]). Tylko opis z kontekstem; bez rozpoznań i zaleceń leczenia.
 */
object WatchAnalysis {
    /** Okno bieżące i okres odniesienia (własna średnia). */
    const val WINDOW = 7
    const val BASELINE = 28
    /** Od jakiej różnicy średnich (uderzeń/min) zegarki uznajemy za rozbieżne w opisie. */
    const val SOURCES_DIFF = 8
    /** Progi opisu zmiany względem własnej średniej (próg aplikacji, nie medyczny): tętno spoczynkowe +5/min, HRV −10%. */
    const val HR_RISE = 5
    const val HRV_DROP = 0.10
    /** Ile dni okresu odniesienia musi mieć dane, żeby porównywać z własną średnią. */
    const val BASELINE_MIN_DAYS = 7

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

    /** Spostrzeżenia dla okna [WINDOW] dni kończącego się [today], osobno dla każdego źródła; odchylenia najpierw. */
    fun findings(s: AppState, today: LocalDate): List<WatchFinding> {
        val from = today.minusDays(WINDOW - 1L)
        val bFrom = from.minusDays(BASELINE.toLong())
        fun inWin(d: LocalDate) = d >= from && d <= today
        fun inBase(d: LocalDate) = d >= bFrom && d < from
        val out = ArrayList<WatchFinding>()
        val activeMeds = s.meds.count { m -> m.lastDay.let { it == null || it >= today } }
        val medsHint = if (activeMeds > 0) "na Twojej liście jest $activeMeds ${plN(activeMeds, "aktywny lek", "aktywne leki", "aktywnych leków")}: zapytaj lekarza lub farmaceutę, czy któryś obniża tętno" else null

        s.hr.groupBy { it.source }.toSortedMap(compareBy { HeartRate.sourceLabel(it) }).forEach { (src, days) ->
            val label = HeartRate.sourceLabel(src)
            val win = days.filter { inWin(it.date) }
            if (win.isEmpty()) return@forEach
            val base = days.filter { inBase(it.date) }
            val rest = avg(win.mapNotNull { it.resting?.toDouble() })
            val baseRestDays = base.mapNotNull { it.resting?.toDouble() }
            val baseRest = if (baseRestDays.size >= BASELINE_MIN_DAYS) baseRestDays.average() else null
            if (rest != null) {
                val r = WatchRefs.RESTING_HR
                val low = rest < r.lo; val high = rest > r.hi
                val rise = !low && !high && baseRest != null && rest - baseRest >= HR_RISE
                val where = if (low) "poniżej typowego zakresu" else if (high) "powyżej typowego zakresu" else "w typowym zakresie"
                val extra = when {
                    low -> " Warto pokazać lekarzowi, zwłaszcza przy zawrotach głowy, osłabieniu, duszności albo omdleniach."
                    high -> " Warto pokazać lekarzowi; przy bólu w klatce piersiowej, duszności albo omdleniu wezwij pomoc (112)."
                    rise -> " To wyraźny wzrost względem Twojej średniej."
                    else -> ""
                }
                val causes = when {
                    low -> WatchCauses.LOW_HR + listOfNotNull(medsHint)
                    high -> WatchCauses.HIGH_HR
                    rise -> WatchCauses.HR_RISE
                    else -> emptyList()
                }
                val src2 = when { low -> WatchCauses.LOW_HR_SRC; high || rise -> WatchCauses.HIGH_HR_SRC; else -> "" }
                out.add(WatchFinding("Tętno spoczynkowe · $label", "Średnio ${n0(rest)}/min: $where (${r.text}; ${r.source}).$extra" +
                    baselineText(rest, baseRest, "/min"), low || high || rise, causes, src2))
            }
            val a = avg(win.map { it.avg.toDouble() })!!
            out.add(WatchFinding("Tętno w ciągu dnia · $label", "Średnia dzienna ${n0(a)}/min, najniżej ${win.minOf { it.min }}, najwyżej ${win.maxOf { it.max }}. " +
                "Średnia z całej doby obejmuje ruch i sen, więc nie ma dla niej jednej normy." + baselineText(a, avg(base.map { it.avg.toDouble() }).takeIf { base.size >= BASELINE_MIN_DAYS }, "/min")))
        }

        // dwa zegarki tego samego dnia: różnice czujników i pory noszenia
        val bySrc = s.hr.filter { inWin(it.date) }.groupBy { it.source }
        if (bySrc.size >= 2) {
            val avgs = bySrc.mapValues { (_, l) -> l.map { it.avg }.average() }
            val hi = avgs.maxBy { it.value }; val lo = avgs.minBy { it.value }
            if (hi.value - lo.value >= SOURCES_DIFF) out.add(WatchFinding("Różnice między zegarkami",
                "${HeartRate.sourceLabel(hi.key)} pokazuje średnio ${n0(hi.value)}/min, a ${HeartRate.sourceLabel(lo.key)} ${n0(lo.value)}/min. " +
                    "Część różnicy wynika z innych czujników i z tego, kiedy który zegarek jest noszony (np. tylko w nocy albo tylko w dzień). Do porównań w czasie używaj jednego zegarka."))
        }

        s.vitals.groupBy { it.kind to it.source }.toSortedMap(compareBy<Pair<VitalKind, String>>({ it.first.ordinal }, { HeartRate.sourceLabel(it.second) })).forEach { (k, days) ->
            val (kind, src) = k
            val label = HeartRate.sourceLabel(src)
            val win = days.filter { inWin(it.date) }
            if (win.isEmpty()) return@forEach
            val base = days.filter { inBase(it.date) }
            val a = avg(win.map { it.avg })!!
            val b = if (base.size >= BASELINE_MIN_DAYS) avg(base.map { it.avg }) else null
            when (kind) {
                VitalKind.Spo2 -> {
                    val r = WatchRefs.SPO2
                    val low = win.sumOf { it.low }; val n = win.sumOf { it.n }; val mn = win.minOf { it.min }
                    val dev = a < r.lo || low > 0
                    val where = if (a < r.lo) "poniżej typowego zakresu" else "w typowym zakresie"
                    val lowText = if (low > 0) " Odczyty poniżej ${n0(WatchRefs.SPO2_LOW)}%: $low z $n (najniżej ${lnum(mn)}%), w ${win.count { it.low > 0 }} ${plN(win.count { it.low > 0 }, "dniu", "dniach", "dniach")}. Zegarek mierzy saturację mniej dokładnie niż pulsoksymetr na palec; powtarzające się nocne spadki warto omówić z lekarzem." else ""
                    out.add(WatchFinding("${kind.label} · $label", "Średnio ${lnum(Vitals.r1(a))}%: $where (${r.text}; ${r.source}).$lowText" + baselineText(a, b, "%", dec = true),
                        dev, if (dev) WatchCauses.LOW_SPO2 else emptyList(), if (dev) WatchCauses.LOW_SPO2_SRC else ""))
                }
                VitalKind.Resp -> {
                    val r = WatchRefs.RESP
                    val over = win.count { it.max > r.hi }
                    val high = a > r.hi
                    val where = when { a < r.lo -> "poniżej typowego zakresu"; high -> "powyżej typowego zakresu"; else -> "w typowym zakresie" }
                    val overText = if (over > 0 && !high) " W $over ${plN(over, "dniu", "dniach", "dniach")} najwyższy odczyt przekroczył ${n0(r.hi)}/min." else ""
                    out.add(WatchFinding("${kind.label} · $label", "Średnio ${lnum(Vitals.r1(a))}/min: $where (${r.text}; ${r.source}). Zegarki mierzą oddech zwykle w czasie snu.$overText" +
                        baselineText(a, b, "/min", dec = true), a < r.lo || high, if (high || over > 0) WatchCauses.HIGH_RESP else emptyList(), if (high || over > 0) WatchCauses.HIGH_RESP_SRC else ""))
                }
                VitalKind.Hrv -> {
                    val drop = b != null && b > 0 && (b - a) / b >= HRV_DROP
                    val dropText = if (drop) " To spadek o ${n0((b!! - a) / b * 100)}% względem Twojej średniej." else ""
                    out.add(WatchFinding("${kind.label} · $label",
                        "Średnio ${lnum(Vitals.r1(a))} ms. HRV jest bardzo indywidualna i zależy m.in. od wieku i pory pomiaru, więc nie ma jednej normy; sens ma porównanie z własną średnią." +
                            baselineText(a, b, " ms", dec = true) + dropText, drop, if (drop) WatchCauses.LOW_HRV else emptyList(), if (drop) WatchCauses.LOW_HRV_SRC else ""))
                }
            }
        }
        correlation(s, today)?.let { out.add(it) }
        return out.sortedByDescending { it.note }
    }

    /** Ile dni wstecz liczyć zależność ciśnienia i tętna spoczynkowego. */
    const val CORR_DAYS = 30

    /**
     * Zależność średniego ciśnienia skurczowego z dnia i tętna spoczynkowego z zegarka (źródło z największą liczbą dni) z ostatnich [CORR_DAYS] dni,
     * od [Correlation.MIN_N] dni z obiema wartościami. Opis liczb ze współczynnikiem Pearsona; korelacja nie oznacza przyczyny.
     */
    fun correlation(s: AppState, today: LocalDate): WatchFinding? {
        val from = today.minusDays(CORR_DAYS - 1L)
        val rest = s.hr.filter { it.date >= from && it.date <= today && it.resting != null }
        val src = rest.groupingBy { it.source }.eachCount().maxByOrNull { it.value }?.key ?: return null
        val restBy = rest.filter { it.source == src }.associate { it.date to it.resting!!.toDouble() }
        val bpBy = s.bp.filter { it.date >= from && it.date <= today }.groupBy { it.date }.mapValues { (_, l) -> l.map { it.sys }.average() }
        val days = restBy.keys.filter { it in bpBy }.sorted()
        val r = Correlation.pearson(days.map { bpBy.getValue(it) }, days.map { restBy.getValue(it) }) ?: return null
        val rTxt = (if (r < 0) "−" else "") + lnum(Math.round(abs(r) * 100) / 100.0)
        return WatchFinding("Ciśnienie skurczowe a tętno spoczynkowe · ${HeartRate.sourceLabel(src)}",
            "Z ${days.size} dni z obiema wartościami (ostatnie $CORR_DAYS dni): r = $rTxt, ${Correlation.strength(r)} (konwencja Cohena). " +
                "Dodatnia oznacza, że w dniach z wyższym ciśnieniem tętno spoczynkowe też bywa wyższe. Korelacja nie oznacza, że jedno wpływa na drugie, a przy kilkunastu dniach bywa przypadkowa.")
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

    const val NOTE = "Opis porównuje liczby z typowymi zakresami dla dorosłych i z własną średnią, a przy odchyleniach podaje możliwe przyczyny według źródeł medycznych. To nie jest ocena lekarska ani rozpoznanie: przyczynę ustala lekarz."

    /** Część raportu dla lekarza: spostrzeżenia i wykresy z okresu raportu (puste bez danych). */
    fun reportHtml(s: AppState, per: Period): String {
        val series = series(s, per.from, per.to)
        val found = findings(s, per.to)
        if (series.isEmpty() && found.isEmpty()) return ""
        val h = StringBuilder("<h4>Dane z zegarka: porównanie z zakresami i wykresy</h4>")
        if (found.isNotEmpty()) {
            h.append("<ul style=\"margin:4px 0 8px;padding-left:18px\">")
            found.forEach { f ->
                h.append("<li class=\"li\">").append(if (f.note) "<b>" else "").append(esc(f.title)).append(if (f.note) "</b>" else "").append(": ").append(esc(f.text))
                if (f.causes.isNotEmpty()) h.append(" <i>Możliwe przyczyny (do omówienia z lekarzem; ").append(esc(f.causesSource)).append("):</i> ").append(esc(f.causes.joinToString("; "))).append(".")
                h.append("</li>")
            }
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
            found.map { f -> "- ${if (f.note) "**ODCHYLENIE** " else ""}${f.title}: ${f.text}" + (if (f.causes.isNotEmpty()) " Możliwe przyczyny (${f.causesSource}): ${f.causes.joinToString("; ")}." else "") } +
            listOf("- Uwaga: $NOTE")
    }

    /**
     * Tabela „dzień po dniu” dla AI: ciśnienie z dziennika obok danych z zegarka (tętno spoczynkowe i średnie, saturacja, oddech, HRV), do
     * [HeartRate.TABLE_DAYS] ostatnich dni. Gdy jest kilka zegarków, dla każdego parametru brane jest źródło z największą liczbą dni (wypisane nad tabelą).
     */
    fun aiDailyTable(s: AppState, per: Period): List<String>? {
        val hr = HeartRate.inPeriod(s, per)
        val vit = Vitals.inPeriod(s, per)
        if (hr.isEmpty() && vit.isEmpty()) return null
        val mainHr = hr.groupingBy { it.source }.eachCount().maxByOrNull { it.value }?.key
        fun mainOf(k: VitalKind) = vit.filter { it.kind == k }.groupingBy { it.source }.eachCount().maxByOrNull { it.value }?.key
        val main = VitalKind.values().associateWith { mainOf(it) }
        val bpBy = s.bp.filter { it.date >= per.from && it.date <= per.to }.groupBy { it.date }
        val dates = (hr.map { it.date } + vit.map { it.date }).distinct().sorted().takeLast(HeartRate.TABLE_DAYS)
        val src = listOfNotNull(
            mainHr?.let { "tętno – ${HeartRate.sourceLabel(it)}" },
            *VitalKind.values().mapNotNull { k -> main[k]?.let { "${k.label.substringBefore(" (")} – ${HeartRate.sourceLabel(it)}" } }.toTypedArray(),
        )
        val out = arrayListOf("### Dzień po dniu: ciśnienie i dane z zegarka", "", "Źródła: ${src.joinToString("; ")}.", "")
        out.add("| Data | Ciśnienie (średnia dnia, pomiary) | Tętno spocz. | Tętno śr. (min–max) | SpO₂ śr. / najniżej | Oddech | HRV, ms |")
        out.add("|---|---|---|---|---|---|---|")
        dates.forEach { d ->
            val bp = bpBy[d]?.let { l -> "${l.map { it.sys }.average().roundToInt()}/${l.map { it.dia }.average().roundToInt()} (${l.size})" }.orEmpty()
            val h = hr.firstOrNull { it.date == d && it.source == mainHr }
            fun v(k: VitalKind) = vit.firstOrNull { it.date == d && it.kind == k && it.source == main[k] }
            val sp = v(VitalKind.Spo2)?.let { x -> "${lnum(x.avg)} / ${lnum(x.min)}" + if (x.low > 0) " (${x.low} z ${x.n} poniżej ${n0(WatchRefs.SPO2_LOW)}%)" else "" }.orEmpty()
            out.add("| ${plDate(d)} | $bp | ${h?.resting ?: ""} | ${h?.let { "${it.avg} (${it.min}–${it.max})" }.orEmpty()} | $sp | ${v(VitalKind.Resp)?.let { lnum(it.avg) }.orEmpty()} | ${v(VitalKind.Hrv)?.let { lnum(it.avg) }.orEmpty()} |")
        }
        val all = (hr.map { it.date } + vit.map { it.date }).distinct().size
        if (all > dates.size) out.add("Pokazano ${dates.size} ostatnich z $all dni z danymi z zegarka.")
        return out
    }

    /** Czy w okresie są dane z zegarka (do zasad i nagłówków w tekście dla AI). */
    fun hasData(s: AppState, per: Period): Boolean = HeartRate.inPeriod(s, per).isNotEmpty() || Vitals.inPeriod(s, per).isNotEmpty()
}
