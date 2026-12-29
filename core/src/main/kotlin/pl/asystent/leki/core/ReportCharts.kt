package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Wykresy pełnego raportu (SVG do druku, jeden styl): wykres, a pod osią liczby dokładnie w miejscu, którego dotyczą. Wartość poza zakresem ma puste
 * kółko albo pusty słupek i trójkąt w stronę odchylenia, zakres to dwie linie (w kolorze także pas), więc wydruk czarno-biały niczego nie gubi.
 * Kolory i czcionki są w [DoctorReport.CSS]; jednostka wykresu to piksel, a szerokość [W] odpowiada szerokości druku na A4.
 */
object ReportCharts {
    const val W = 704f
    /** Szerokość wykresu parametru z najwyżej [HALF_MAX] wynikami; dwa takie wykresy stoją obok siebie. */
    const val HALF = 340f
    const val HALF_MAX = 4
    /** Do tylu dni linia łączy średnie dnia, a w dłuższym okresie średnie z kolejnych 7 dni. */
    const val DAILY_MAX = 200
    private const val LEFT = 62f
    /** Lewa krawędź osi, gdy pod ciśnieniem są dane z zegarka: miejsce na ich opisy, a oś czasu jest wspólna. */
    private const val LANE_LEFT = 124f
    private const val RIGHT = W - 2
    private const val LANE = 58f
    private const val ROW = 16f

    // ---------- odcinki czasu ----------

    /** Odcinek okresu z jedną kolumną liczb pod wykresem. */
    data class Block(val from: LocalDate, val to: LocalDate) { val days get() = daysBetween(from, to) + 1 }

    /**
     * Podział okresu na najwyżej [most] równych odcinków liczonych od końca (dni, tygodnie, wielokrotności tygodnia), żeby ostatni odcinek był pełny.
     * Resztka na początku krótsza niż pół odcinka dołącza do następnego.
     */
    fun blocks(from: LocalDate, to: LocalDate, most: Int): List<Block> {
        val n = daysBetween(from, to) + 1
        return listOf(1, 7, 14, 28, 56, 91, 182, 364).firstNotNullOfOrNull { split(from, to, it).takeIf { l -> l.size <= most } } ?: split(from, to, ceil(n / most.toDouble()).toInt())
    }

    private fun split(from: LocalDate, to: LocalDate, days: Int): List<Block> {
        val step = days.toLong(); val out = ArrayList<Block>()
        var end = to
        while (end >= from) {
            var a = maxOf(from, end.minusDays(step - 1))
            if (daysBetween(from, a) * 2 < step) a = from
            out.add(0, Block(a, end))
            end = a.minusDays(1)
        }
        return out
    }

    private class Axis(val from: LocalDate, val to: LocalDate, val x0: Float, val x1: Float) {
        val n = daysBetween(from, to) + 1
        val day = (x1 - x0) / n
        val blocks = blocks(from, to, floor((x1 - x0) / 44f).toInt())
        fun x(d: LocalDate, part: Float = 0.5f) = x0 + (daysBetween(from, d) + part) * day
        fun x(d: LocalDate, t: LocalTime) = x(d, t.toSecondOfDay() / 86400f)
        /** Tygodnie liczone od końca okresu (jak [blocks]), żeby ostatni był pełny: numer tygodnia dla dnia [d] i jego pierwszy dzień. */
        fun week(d: LocalDate) = -(daysBetween(d, to) / 7)
        fun weekStart(w: Int): LocalDate = maxOf(from, to.plusDays(w * 7L - 6))
        fun weekX(w: Int) = max(x0, (x(to.plusDays(w * 7L - 6), 0f) + x(to.plusDays(w * 7L), 1f)) / 2)
        fun mid(b: Block) = (x(b.from, 0f) + x(b.to, 1f)) / 2
        /** Podpis odcinka: zakres dat, gdy się mieści, inaczej pierwszy dzień; w okresie dłuższym niż rok miesiąc z rokiem. */
        fun label(b: Block): String = when {
            n > 366 -> "${Pl.monthsShort[b.from.monthValue - 1]} %02d".format(Locale.ROOT, b.from.year % 100)
            ranged(b) -> "${shortDate(b.from)}–${shortDate(b.to)}"
            else -> shortDate(b.from)
        }
        private fun ranged(b: Block) = b.days > 1 && b.days * day >= 84f
        val head get() = if (blocks.all { it.days == 1 }) "dzień" else if (n <= 366 && ranged(blocks.last())) "dni" else "od dnia"
    }

    /** Co obejmuje jedna kolumna liczb pod wykresem ciśnienia („7 dni”). */
    fun blockText(per: Period, watch: Boolean): String = Axis(per.from, per.to, if (watch) LANE_LEFT else LEFT, RIGHT).blocks.last().days.let { "$it ${plN(it, "dzień", "dni", "dni")}" }

    /** Co pokazują linie wykresu ciśnienia w okresie [per]. */
    fun bpNote(per: Period): String = (daysBetween(per.from, per.to) + 1).let { n ->
        if (n <= Trend.DETAIL_MAX_DAYS) "mmHg, każdy pomiar" else "mmHg, linia: średnia ${if (n > DAILY_MAX) "z 7 dni" else "dnia"}, jasna kreska: od najniższego do najwyższego"
    }

    // ---------- elementy SVG ----------

    private fun f(v: Float) = "%.1f".format(Locale.ROOT, v)
    private fun line(c: String, x1: Float, y1: Float, x2: Float, y2: Float) = "<line class=\"$c\" x1=\"${f(x1)}\" x2=\"${f(x2)}\" y1=\"${f(y1)}\" y2=\"${f(y2)}\"/>"
    private fun hline(c: String, x1: Float, x2: Float, y: Float) = line(c, x1, y, x2, y)
    private fun text(c: String, x: Float, y: Float, s: String, anchor: String = "start", size: Float? = null) =
        "<text class=\"$c\" x=\"${f(x)}\" y=\"${f(y)}\" text-anchor=\"$anchor\"${size?.let { " style=\"font-size:${f(it)}px\"" } ?: ""}>${esc(s)}</text>"
    private fun poly(c: String, p: List<Pair<Float, Float>>) = if (p.size < 2) "" else "<polyline class=\"$c\" points=\"${p.joinToString(" ") { "${f(it.first)},${f(it.second)}" }}\"/>"
    private fun dot(c: String, x: Float, y: Float, out: Boolean, r: Float = 3.4f) = "<circle class=\"$c${if (out) " out" else ""}\" cx=\"${f(x)}\" cy=\"${f(y)}\" r=\"${f(if (out) r + 0.6f else r)}\"/>"
    private fun rect(c: String, x: Float, y: Float, w: Float, h: Float) = "<rect class=\"$c\" x=\"${f(x)}\" y=\"${f(y)}\" width=\"${f(w)}\" height=\"${f(max(h, 0f))}\"/>"
    private fun tri(x: Float, y: Float, up: Boolean): String {
        val a = if (up) y else y - 7f; val b = if (up) y - 7f else y
        return "<path class=\"tr\" d=\"M${f(x - 3.5f)} ${f(a)}L${f(x + 3.5f)} ${f(a)}L${f(x)} ${f(b)}Z\"/>"
    }
    private fun svg(w: Float, h: Float, label: String, body: String) = "<svg class=\"chart\" viewBox=\"0 0 ${f(w)} ${f(h)}\" role=\"img\" aria-label=\"${esc(label)}\">$body</svg>"

    /** Zakres [lo]..[hi] (współrzędne; null = bez granicy, pas do krawędzi pola): pas i linie granic. */
    private fun norm(x1: Float, x2: Float, hi: Float?, lo: Float?, top: Float, bottom: Float): String =
        rect("band", x1, hi ?: top, x2 - x1, (lo ?: bottom) - (hi ?: top)) + listOfNotNull(hi, lo).joinToString("") { hline("nl", x1, x2, it) }

    /** Liczba pod wykresem; [up]: poza zakresem, w górę albo w dół. */
    data class Cell(val text: String, val up: Boolean? = null)

    /** Wiersze liczb pod wykresem ([rows]: nazwa i komórki); [xs] = środki kolumn, [colW] = ich szerokość. Za długie teksty dostają mniejszą czcionkę. */
    private fun strip(rows: List<Pair<String, List<Cell>>>, xs: List<Float>, colW: Float, y: Float, w: Float): String {
        val sb = StringBuilder()
        rows.forEachIndexed { i, (name, cells) ->
            val yy = y + i * ROW
            if (i > 0) sb.append(hline("gr", 0f, w, yy))
            sb.append(text("cap", 0f, yy + 12, name))
            val base = if (i == 0) 11.5f else 11f
            val per = if (i == 0) 0.6f else 0.55f // przybliżona szerokość znaku względem rozmiaru czcionki
            val longest = cells.maxOf { it.text.length * per * base + if (it.up != null) 9f else 0f }
            val size = if (longest > colW - 3) max(8.5f, base * (colW - 3) / longest) else null
            cells.forEachIndexed { k, c ->
                sb.append(text(if (i == 0) "vl" else "vt", xs[k], yy + 12, c.text, "middle", size))
                c.up?.let { sb.append(tri(xs[k] + c.text.length * per * (size ?: base) / 2 + 6, yy + 11.5f, it)) }
            }
        }
        return sb.toString()
    }

    /** Kolejne ciągłe odcinki dat (indeksy); przerwa co najmniej [gap] dni urywa linię. */
    private fun runs(dates: List<LocalDate>, gap: Int): List<IntRange> {
        val cut = listOf(0) + (1 until dates.size).filter { daysBetween(dates[it - 1], dates[it]) - 1 >= gap } + dates.size
        return cut.zipWithNext { a, b -> a until b }
    }

    // ---------- ciśnienie ----------

    private class P(val date: LocalDate, val x: Float, val sys: Double, val dia: Double, val sys2: IntRange? = null, val dia2: IntRange? = null)

    /**
     * Ciśnienie z okresu [per] na jednym wykresie, niezależnie od długości okresu: pomiary (do [Trend.DETAIL_MAX_DAYS] dni), średnie dnia
     * (do [DAILY_MAX]) albo średnie z 7 dni, z zakresem min–max. Pod osią średnie, liczba pomiarów i liczba pomiarów na progu w odcinkach.
     * [events]: pionowe linie z podpisem (zmiany leków). [watch]: oś zostawia miejsce na opisy danych z zegarka rysowanych niżej ([watch]).
     */
    fun bp(list: List<Bp>, per: Period, c: Settings, events: List<Pair<LocalDate, String>> = emptyList(), watch: Boolean = false): String {
        if (list.isEmpty()) return ""
        val ax = Axis(per.from, per.to, if (watch) LANE_LEFT else LEFT, RIGHT)
        val x0 = ax.x0; val x1 = ax.x1
        val sorted = list.sortedWith(bpOrder)
        val detail = ax.n <= Trend.DETAIL_MAX_DAYS; val weekly = ax.n > DAILY_MAX
        fun agg(l: List<Bp>, d: LocalDate, x: Float) = P(d, x, l.map { it.sys }.average(), l.map { it.dia }.average(), l.minOf { it.sys }..l.maxOf { it.sys }, l.minOf { it.dia }..l.maxOf { it.dia })
        val pts = when {
            detail -> sorted.map { P(it.date, ax.x(it.date, it.time), it.sys.toDouble(), it.dia.toDouble()) }
            weekly -> sorted.groupBy { ax.week(it.date) }.toSortedMap().map { (w, l) -> agg(l, ax.weekStart(w), ax.weekX(w)) }
            else -> sorted.groupBy { it.date }.toSortedMap().map { (d, l) -> agg(l, d, ax.x(d)) }
        }

        // podpisy zmian leków nad wykresem, bliskie w kolejnych rzędach
        class Ev(val x: Float, val left: Boolean, val row: Int, val text: String)
        val ends = ArrayList<Float>()
        val evs = events.filter { it.first in per.from..per.to }.sortedBy { it.first }.map { (d, t) ->
            val x = ax.x(d, 0f); val w = t.length * 5.9f + 6
            val left = x + 5 + w > x1; val a = if (left) x - 5 - w else x + 5
            val row = ends.indexOfFirst { it <= a }.let { if (it >= 0) it else ends.size.also { ends.add(0f) } }
            ends[row] = a + w
            Ev(x, left, row, t)
        }
        val top = 14f + ends.size * 13f; val bottom = top + 172f
        val lo = floor((min(sorted.minOf { it.dia }, c.hiDia) - 5) / 20.0) * 20; val hi = ceil((max(sorted.maxOf { it.sys }, c.hiSys) + 5) / 10.0) * 10
        fun y(v: Double) = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
        val rows = strips(sorted, ax.blocks, c)
        val h = bottom + 18f + rows.size * ROW
        val sb = StringBuilder()
        ax.blocks.drop(1).forEach { sb.append(line("gr", ax.x(it.from, 0f), top, ax.x(it.from, 0f), h)) }
        var v = lo
        while (v <= hi) {
            sb.append(hline(if (v == lo) "base" else "gr", x0, x1, y(v)))
            if (listOf(c.hiSys, c.hiDia).none { abs(y(it.toDouble()) - y(v)) < 11f }) sb.append(text("ax", x0 - 8, y(v) + 4, lnum(v), "end"))
            v += 20
        }
        listOf(c.hiSys, c.hiDia).forEach { r -> sb.append(hline("ref", x0, x1, y(r.toDouble()))).append(text("axref", x0 - 8, y(r.toDouble()) + 4, "$r", "end")) }
        ax.blocks.forEach { sb.append(text("ax", ax.mid(it), bottom + 14, ax.label(it), "middle")) }
        sb.append(text("cap", 0f, bottom + 14, ax.head))

        // przerwy bez pomiarów: linia się urywa, a szersza przerwa jest podpisana
        val dates = sorted.map { it.date }.distinct()
        (listOf(per.from.minusDays(1)) + dates + per.to.plusDays(1)).zipWithNext().filter { (a, b) -> daysBetween(a, b) - 1 >= Trend.GAP_DAYS }.forEach { (a, b) ->
            val g1 = ax.x(a, 1f); val g2 = ax.x(b, 0f)
            val t = if (g2 - g1 >= 84f) "brak pomiarów" else if (g2 - g1 >= 30f) "brak" else return@forEach
            sb.append(text("gaptx", (g1 + g2) / 2, y((c.hiSys + c.hiDia) / 2.0) + 4, t, "middle"))
        }
        val bw = (ax.day * (if (weekly) 7 else 1) * 0.45f).coerceIn(1.6f, 5f)
        pts.forEach { p ->
            p.sys2?.takeIf { it.last > it.first }?.let { sb.append("<line class=\"rng-sys\" x1=\"${f(p.x)}\" x2=\"${f(p.x)}\" y1=\"${f(y(it.first.toDouble()))}\" y2=\"${f(y(it.last.toDouble()))}\" stroke-width=\"${f(bw)}\"/>") }
            p.dia2?.takeIf { it.last > it.first }?.let { sb.append("<line class=\"rng-dia\" x1=\"${f(p.x)}\" x2=\"${f(p.x)}\" y1=\"${f(y(it.first.toDouble()))}\" y2=\"${f(y(it.last.toDouble()))}\" stroke-width=\"${f(bw)}\"/>") }
        }
        val rs = runs(pts.map { it.date }, if (weekly) 7 else Trend.GAP_DAYS)
        rs.forEach { r -> val l = pts.slice(r); sb.append(poly("l-dia", l.map { it.x to y(it.dia) })).append(poly("l-sys", l.map { it.x to y(it.sys) })) }
        evs.forEach { e ->
            val ty = 10f + e.row * 13f
            sb.append(line("ev", e.x, ty - 8, e.x, bottom)).append(text("evtx", if (e.left) e.x - 5 else e.x + 5, ty, e.text, if (e.left) "end" else "start"))
        }
        // kropki: przy niewielu pomiarach wszystkie, inaczej tylko wartości na progu i pojedyncze między przerwami
        val lone = rs.filter { it.first == it.last }.map { it.first }.toSet()
        val every = pts.size <= 20
        val r = if (pts.size > 60) 2.4f else 3f
        pts.forEachIndexed { i, p ->
            val dh = p.dia >= c.hiDia || p.dia >= 110; val sh = p.sys >= c.hiSys || p.sys >= 180
            if (dh || every || i in lone) sb.append(dot("p-dia", p.x, y(p.dia), dh, r))
            if (sh || every || i in lone) sb.append(dot("p-sys", p.x, y(p.sys), sh, r))
        }
        if (pts.size > 1) pts.maxBy { it.sys }.let { p ->
            val t = "${Math.round(p.sys)}/${Math.round(p.dia)}"; val left = p.x + 9 + t.length * 7f > x1
            // pojedyncze pomiary: podpis nad punktem, bo obok idzie linia; przy średnich nad punktem jest kreska zakresu
            if (detail) sb.append(text("vh", p.x.coerceIn(x0 + t.length * 3.5f, x1 - t.length * 3.5f), y(p.sys) - 9, t, "middle"))
            else sb.append(text("vh", if (left) p.x - 9 else p.x + 9, y(p.sys) + 4, t, if (left) "end" else "start"))
        }
        sb.append(strip(rows, ax.blocks.map { ax.mid(it) }, ax.blocks.minOf { it.days } * ax.day, bottom + 18f, W))
        val st = bpStats(sorted)
        return svg(W, h, "Ciśnienie w czasie, średnio ${st.s}/${st.d} mmHg z ${sorted.size} ${plN(sorted.size, "pomiaru", "pomiarów", "pomiarów")}, pod osią średnie w kolejnych odcinkach okresu", sb.toString())
    }

    /** Liczby pod wykresem ciśnienia; wiersze z niskim ciśnieniem i tętnem tylko wtedy, gdy jest co w nich podać. */
    private fun strips(list: List<Bp>, blocks: List<Block>, c: Settings): List<Pair<String, List<Cell>>> {
        val by = blocks.map { b -> list.filter { it.date in b.from..b.to } }
        fun row(name: String, f: (List<Bp>) -> String) = name to by.map { Cell(if (it.isEmpty()) "–" else f(it)) }
        val out = arrayListOf(
            row("średnia") { l -> bpStats(l).let { "${it.s}/${it.d}" } },
            "pomiary" to by.map { Cell("${it.size}") },
            row("na progu") { l -> "${l.count { c.bpFlag(it) == "podwyższone" || bpVeryHigh(it) }}" },
        )
        if (list.any { c.bpFlag(it) == "niskie" || bpVeryLow(it) }) out.add(row("niskie") { l -> "${l.count { c.bpFlag(it) == "niskie" || bpVeryLow(it) }}" })
        if (list.any { it.pulse != null }) out.add(row("tętno") { l -> l.mapNotNull { it.pulse }.let { if (it.isEmpty()) "–" else "${Math.round(it.average())}" } })
        return out
    }

    // ---------- zegarek ----------

    /** Parametry z jednego zegarka jeden pod drugim, na tej samej osi czasu co ciśnienie nad nimi. Pas: typowy zakres dorosłych; bez niego linia średniej z okresu. */
    fun watch(series: List<WatchSeries>, per: Period): String {
        val all = series.filter { it.points.size >= 2 }
        if (all.isEmpty()) return ""
        val ax = Axis(per.from, per.to, LANE_LEFT, RIGHT); val x0 = ax.x0; val x1 = ax.x1
        val weekly = ax.n > DAILY_MAX
        val bottom = all.size * LANE; val h = bottom + 16f
        val sb = StringBuilder()
        ax.blocks.drop(1).forEach { sb.append(line("gr", ax.x(it.from, 0f), 0f, ax.x(it.from, 0f), bottom)) }
        all.forEachIndexed { i, s ->
            val t = i * LANE; val top = t + 9; val bot = t + LANE - 8
            val pts = s.points.sortedBy { it.first }
            val shown = if (!weekly) pts.map { Triple(it.first, ax.x(it.first), it.second) }
            else pts.groupBy { ax.week(it.first) }.toSortedMap().map { (w, l) -> Triple(ax.weekStart(w), ax.weekX(w), l.map { it.second }.average()) }
            val v = shown.map { it.third }; val mn = v.min(); val mx = v.max()
            val a = min(mn, s.ref?.lo ?: mn); var b = mx
            // odległa górna granica spłaszczyłaby przebieg: wtedy pas sięga do krawędzi
            val showHi = s.ref != null && s.ref.hi - mx <= (mx - mn) * 3 + 3
            if (showHi) b = max(b, s.ref!!.hi)
            val pad = (b - a) * 0.12 + 0.4
            fun y(z: Double) = (bot - (z - a + pad) / (b - a + 2 * pad) * (bot - top)).toFloat()
            sb.append(hline("base", 0f, x1, t))
            val avg = s.points.map { it.second }.average()
            fun num(z: Double) = if (s.unit == "/min" && z >= 50) fmtNum(z, 0) else fmtNum(z, 1)
            val labels = if (s.ref != null) {
                sb.append(norm(x0, x1, if (showHi) y(s.ref.hi) else null, y(s.ref.lo), top, bot))
                listOfNotNull(s.ref.lo to "nx", if (showHi) s.ref.hi to "nx" else null)
            } else { sb.append(hline("avgl", x0, x1, y(avg))); listOf(mn to "ax", mx to "ax") }
            labels.forEach { (z, c) -> sb.append(text(c, x0 - 8, y(z) + 4, num(z), "end")) }
            runs(shown.map { it.first }, if (weekly) 7 else Trend.GAP_DAYS).forEach { r ->
                val l = shown.slice(r)
                sb.append(if (l.size == 1) dot("p-lab", l[0].second, y(l[0].third), false, 2.4f) else poly("l-lab", l.map { it.second to y(it.third) }))
            }
            val out = s.ref?.let { ref -> pts.count { it.second < ref.lo || it.second > ref.hi } } ?: 0
            sb.append(text("evtx", 0f, t + 15, s.short)).append(text("vt", 0f, t + 28, "śr. ${num(avg)} ${s.unit}"))
            sb.append(text("cap", 0f, t + 41, s.ref?.let { "typowo ${lnum(it.lo)}–${lnum(it.hi)}" } ?: "linia: średnia"))
            if (out > 0) sb.append(text("vt", 0f, t + 54, "poza: $out z ${pts.size} dni"))
        }
        sb.append(hline("base", 0f, x1, bottom))
        ax.blocks.forEach { sb.append(text("ax", ax.mid(it), bottom + 13, ax.label(it), "middle")) }
        sb.append(text("cap", 0f, bottom + 13, ax.head))
        return svg(W, h, "Dane z zegarka na osi czasu: " + all.joinToString(", ") { it.title }, sb.toString())
    }

    // ---------- wyniki badań ----------

    /** Środki kolumn o szerokości [w] jak najbliżej punktów [xs] (rosnąco), bez nakładania się i w granicach [lo]..[hi]. */
    fun spread(xs: List<Float>, w: Float, lo: Float, hi: Float): List<Float> {
        val p = xs.toMutableList()
        for (i in p.indices) p[i] = max(p[i], if (i == 0) lo + w / 2 else p[i - 1] + w)
        for (i in p.indices.reversed()) p[i] = min(p[i], if (i == p.lastIndex) hi - w / 2 else p[i + 1] - w)
        return p
    }

    /** Wyniki [list] (co najmniej dwa, rosnąco po dacie) parametru [m]: każdy z normą, która go dotyczyła, a pod osią wynik i data (i norma, gdy się zmieniała). */
    fun lab(list: List<Lab>, m: Marker, w: Float = W): String {
        val tl = labTimeline(list, m) ?: return ""
        val x0 = LEFT; val x1 = w - 14; val top = 16f; val bottom = 92f
        val (lo, hi) = tl.scale(tl.xMin, tl.xMax)
        fun x(t: Double) = (x0 + (t - tl.xMin) / (tl.xMax - tl.xMin) * (x1 - x0)).toFloat()
        fun y(v: Double) = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
        val sb = StringBuilder()
        val d0 = LocalDate.ofEpochDay(floor(tl.xMin / LabTimeline.DAY).toLong()); val d1 = LocalDate.ofEpochDay(floor(tl.xMax / LabTimeline.DAY).toLong())
        for (yr in d0.year..d1.year) {
            val a = x(LocalDate.of(yr, 1, 1).toEpochDay() * LabTimeline.DAY); val b = min(x1, x(LocalDate.of(yr + 1, 1, 1).toEpochDay() * LabTimeline.DAY))
            if (a > x0) sb.append(line("gr", a, 3f, a, bottom))
            if (b - max(a, x0) >= 32f) sb.append(text("ax", max(a, x0) + 4, 12f, "$yr"))
        }
        tl.bands.forEachIndexed { i, b ->
            sb.append(norm(x(b.from), x(b.to), b.hi?.let { y(it) }, b.lo?.let { y(it) }, top, bottom))
            val p = tl.bands.getOrNull(i - 1)
            if (p != null && p.to == b.from) sb.append(line("ns", x(b.from), listOfNotNull(p.hi, b.hi).maxOrNull()?.let { y(it) } ?: top, x(b.from), listOfNotNull(p.lo, b.lo).minOrNull()?.let { y(it) } ?: bottom))
        }
        // podpisy osi: granice pierwszej normy, a bez normy najniższy i najwyższy wynik
        val first = tl.bands.firstOrNull()
        val marks = if (first != null) listOfNotNull(first.lo, first.hi) else listOf(tl.points.minOf { it.mid }, tl.points.maxOf { it.mid }).distinct()
        val ys = marks.map { y(it) }.toMutableList()
        if (ys.size == 2 && ys[0] - ys[1] < 11f) { val c = (ys[0] + ys[1]) / 2; ys[0] = c + 5.5f; ys[1] = c - 5.5f }
        marks.forEachIndexed { i, v -> sb.append(text(if (first != null) "nx" else "ax", x0 - 8, ys[i] + 4, lnum(v), "end")) }
        sb.append(hline("base", x0, x1, bottom)).append(poly("l-lab", tl.points.map { x(it.x) to y(it.mid) }))
        tl.points.forEach { sb.append(dot("p-lab", x(it.x), y(it.mid), it.flag)) }

        val colW = min(60f, (w - x0 + 8) / list.size)
        val px = tl.points.map { x(it.x) }; val cx = spread(px, colW, x0 - 8, w)
        val sy = bottom + 14f
        px.forEachIndexed { i, p -> sb.append(poly("lead", listOf(p to bottom, p to bottom + 3, cx[i] to sy - 3, cx[i] to sy + 1))) }
        val rows = arrayListOf(
            "wynik" to list.map { l -> Cell(lnum(l.value), when (labFlag(l, m)) { "" -> null; "powyżej zakresu" -> true; else -> false }) },
            "data" to list.map { Cell(shortDate(it.date) + ".%02d".format(Locale.ROOT, it.date.year % 100)) },
        )
        if (normChanges(list, m)) rows.add("norma" to list.map { Cell(normText(it, m).ifEmpty { "–" }) })
        sb.append(strip(rows, cx, colW, sy, w))
        return svg(w, sy + rows.size * ROW + 1, "Wykres: ${m.name} w czasie, na tle normy; pod osią wyniki i daty", sb.toString())
    }

    /** Zakres odniesienia wyniku z półpauzą („34–48”). */
    fun normText(l: Lab, m: Marker): String = rangeText(l, m).replace(Regex("(?<=\\d)-"), "–")

    /** Czy wyniki z [list] mają różne normy (laboratorium zmieniło zakres). */
    fun normChanges(list: List<Lab>, m: Marker): Boolean = list.map { labBounds(it, m) }.distinct().size > 1

    // ---------- cykl ----------

    /** Kolejne cykle: słupek to długość cyklu, wypełnienie u dołu to krwawienie; pod osią długość, krwawienie, zmiana ([before] = cykl przed pierwszym) i data początku. */
    fun cycles(rows: List<CyklReport.Cycle>, before: CyklReport.Cycle? = null): String {
        if (rows.isEmpty()) return ""
        val x0 = LEFT; val top = 14f; val bottom = 168f; val ymax = max(46, rows.maxOf { it.days } + 5)
        val slot = (RIGHT - x0) / max(rows.size, 6)
        fun y(v: Int) = bottom - v / ymax.toFloat() * (bottom - top)
        val nLo = CyklReport.NORM_LO; val nHi = CyklReport.NORM_HI
        val sb = StringBuilder(norm(x0, RIGHT, y(nHi), y(nLo), top, bottom))
        sb.append(text("nx", x0 - 8, y(nHi) + 4, "$nHi", "end")).append(text("nx", x0 - 8, y(nLo) + 4, "$nLo", "end")).append(text("ax", x0 - 8, bottom + 1, "0", "end"))
        val xs = rows.indices.map { x0 + slot * (it + 0.5f) }
        rows.forEachIndexed { i, c ->
            sb.append(rect(if (c.days < nLo || c.days > nHi) "bar out" else "bar", xs[i] - 9, y(c.days), 18f, bottom - y(c.days)))
            c.bleed?.let { sb.append(rect("bleed", xs[i] - 9, y(it), 18f, bottom - y(it))) }
        }
        sb.append(hline("zero", x0, RIGHT, bottom))
        val table = listOf(
            "cykl, dni" to rows.map { Cell("${it.days}", if (it.days < nLo) false else if (it.days > nHi) true else null) },
            "krwawienie" to rows.map { Cell(it.bleed?.toString() ?: "brak", if ((it.bleed ?: 0) > CyklReport.BLEED_MAX) true else null) },
            "zmiana" to rows.mapIndexed { i, c ->
                val d = (rows.getOrNull(i - 1) ?: before)?.let { c.days - it.days }
                Cell(d?.let { if (it > 0) "+$it" else "$it".replace('-', '−') }.orEmpty(), if (d != null && abs(d) >= CyklReport.JUMP) d > 0 else null)
            },
            "początek" to rows.map { Cell(shortDate(it.start) + ".%02d".format(Locale.ROOT, it.start.year % 100)) },
        )
        sb.append(strip(table, xs, slot, bottom + 4, W))
        return svg(W, bottom + 5 + table.size * ROW, "Długość cykli w dniach na tle zakresu $nLo–$nHi dni i czas krwawienia, pod osią liczby", sb.toString())
    }
}
