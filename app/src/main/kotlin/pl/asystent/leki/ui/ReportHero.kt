package pl.asystent.leki.ui

import android.graphics.Paint
import android.graphics.Path
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Period
import pl.asystent.leki.core.ReportFacts
import pl.asystent.leki.core.ReportSummary
import pl.asystent.leki.core.Trend
import pl.asystent.leki.core.TrendGeo
import pl.asystent.leki.core.bpStats
import pl.asystent.leki.core.dayList
import pl.asystent.leki.core.isActive
import pl.asystent.leki.core.lnum
import pl.asystent.leki.core.shortDate
import java.time.LocalDate
import java.time.LocalDateTime

/** Kartka na miniaturze: które strony raportu widać w stosie. */
private enum class Sheet { Summary, Compact, Bp, Labs, Meds }

/** Miejsce kartki w polu szerokości 390 (jak w makiecie): lewy górny róg i szerokość. */
private class Spot(val sheet: Sheet, val x: Int, val y: Int, val w: Int)

/** To, co jest narysowane na miniaturach: prawdziwe liczby z wybranego okresu. */
private class SheetData(
    val name: String, val period: String, val tiles: List<Pair<String, String>>, val facts: List<String>, val chart: TrendGeo?,
    val meds: List<String>, val days: List<List<Pair<String, Boolean>>>, val labs: List<Triple<String, String, Boolean>>,
)

private val TAGS = Regex("<[^>]*>")

private fun sheetData(s: AppState, per: Period, today: LocalDate, now: LocalDateTime): SheetData {
    val c = s.settings; val p = c.effectiveRp()
    val bp = if (p.bp) ReportFacts.bpIn(s, per) else emptyList()
    val by = bp.groupBy { it.date }
    val days = dayList(per.from, minOf(per.to, today)).takeLast(30).map { d ->
        val l = by[d].orEmpty()
        listOf(shortDate(d) to false) + listOf(l.filter { it.ctx == "rano" }, l.filter { it.ctx != "rano" }).map { x ->
            (if (x.isEmpty()) "–" else bpStats(x).let { "${it.s}/${it.d}" }) to x.any { ReportFacts.high(c, it) }
        }
    }
    return SheetData(
        s.patient.ifBlank { "Raport dla lekarza" }, ReportFacts.periodText(per),
        ReportSummary.tiles(s, per, today, now, p).map { it.value to it.label },
        ReportSummary.facts(s, per, today, now, p).map { it.second.replace(TAGS, "").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&") },
        Trend.build(bp, per.from, per.to, 690f, c.hiSys, c.hiDia, 206f, fit = true, aggregate = true),
        if (p.plan) s.meds.filter { it.isActive(minOf(per.to, today)) }.map { it.name } else emptyList(), days,
        if (p.labs) ReportFacts.labs(s, per, p.labsPeriod).map { Triple(it.marker.name, lnum(it.last.value), it.out) } else emptyList(),
    )
}

private fun spots(s: AppState): List<Spot> {
    val p = s.settings.effectiveRp()
    if (p.compact) return if (p.summary) listOf(Spot(Sheet.Compact, 196, 20, 152), Spot(Sheet.Summary, 42, 6, 172)) else listOf(Spot(Sheet.Compact, 109, 6, 172))
    val full = listOfNotNull(Sheet.Bp.takeIf { p.bp }, Sheet.Labs.takeIf { p.labs }, Sheet.Meds.takeIf { p.meds || p.plan }).ifEmpty { listOf(Sheet.Meds) }
    val order = (if (p.summary) listOf(Sheet.Summary) else emptyList()) + full
    // pierwsza strona na wierzchu z lewej, kolejne coraz głębiej i mniejsze
    val step = when (order.size) { 4 -> 76; 3 -> 100; else -> 154 }
    val left = when (order.size) { 1 -> 109; 2 -> 42; 3 -> 32; else -> 20 }
    return order.mapIndexed { i, sh -> Spot(sh, left + i * step, 6 + i * 9, 172 - i * 15) }.reversed()
}

private fun describe(s: AppState): String {
    val p = s.settings.effectiveRp()
    return "Podgląd raportu: " + (if (p.summary) "strona w skrócie i " else "") + if (p.compact) "układ oszczędny" else "układ pełny"
}

/**
 * Stos stron raportu na kobaltowym tle (etap 5, makieta A): zmienia się razem z przełącznikami, a dotknięcie otwiera podgląd.
 * Strony są rysowane na płótnie, a nie w WebView, bo strona internetowa w warstwie rozmywanej przez szkło migotała (0.31–0.32).
 */
@Composable
internal fun ReportSheets(s: AppState, per: Period, today: LocalDate, now: LocalDateTime, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val data = remember(s, per, today, now.hour) { sheetData(s, per, today, now) }
    val list = remember(s.settings) { spots(s) }
    val bw = s.settings.printBw
    val accent = Color(0xFF1E4DB7)
    BoxWithConstraints(modifier.fillMaxWidth().clipToBounds().clickable(role = Role.Button, onClickLabel = "Otwórz podgląd", onClick = onOpen).semantics { contentDescription = describe(s) }, contentAlignment = Alignment.TopCenter) {
        val k = min(maxWidth, 460.dp) / 390
        val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>(); val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(list.map { it.sheet } to list, contentKey = { it.first }, transitionSpec = { (fadeIn(fade) + scaleIn(spec, 0.94f)) togetherWith fadeOut(fade) }, label = "strony") { (_, spots) ->
            Box(Modifier.size(k * 390, k * 262)) {
                spots.forEach { sp ->
                    val w = k * sp.w
                    Canvas(Modifier.offset(k * sp.x, k * sp.y).shadow(9.dp, RoundedCornerShape(5.dp)).size(w, w * 1.414f).background(Color.White)) {
                        drawIntoCanvas { cv ->
                            val n = cv.nativeCanvas; n.save(); n.scale(size.width / 794f, size.width / 794f)
                            SheetPainter(n, if (bw) Color.Black else accent, bw).draw(sp.sheet, data)
                            n.restore()
                        }
                    }
                }
            }
        }
    }
}

/** Rysuje stronę A4 w układzie 794 × 1123 (piksele CSS), tak jak układa ją raport do druku. */
private class SheetPainter(private val n: android.graphics.Canvas, accent: Color, private val bw: Boolean) {
    private val a = android.graphics.Color.argb(255, (accent.red * 255).toInt(), (accent.green * 255).toInt(), (accent.blue * 255).toInt())
    private val ink = android.graphics.Color.BLACK
    private val mid = 0xFF4A5568.toInt()
    private val line = if (bw) 0xFF8A8A8A.toInt() else 0xFFC5CEDD.toInt()
    private val soft = if (bw) android.graphics.Color.WHITE else 0xFFF2F6FE.toInt()
    private val warn = if (bw) ink else 0xFFB3261E.toInt()
    private val t = Paint(Paint.ANTI_ALIAS_FLAG)
    private val g = Paint(Paint.ANTI_ALIAS_FLAG)
    private val x0 = 46f; private val x1 = 748f

    private fun text(s: String, x: Float, y: Float, size: Float, bold: Boolean = false, color: Int = ink, max: Float = x1 - x) {
        ChartFont.apply(t, bold); t.textSize = size; t.color = color
        val k = t.breakText(s, true, max, null)
        n.drawText(if (k < s.length) s.take((k - 1).coerceAtLeast(0)) + "…" else s, x, y, t)
    }
    private fun rule(y: Float, from: Float = x0, to: Float = x1, w: Float = 1f, c: Int = line) { g.style = Paint.Style.STROKE; g.strokeWidth = w; g.color = c; g.pathEffect = null; n.drawLine(from, y, to, y, g) }
    private fun box(l: Float, top: Float, r: Float, b: Float, rad: Float, fill: Int?, stroke: Int) {
        if (fill != null) { g.style = Paint.Style.FILL; g.color = fill; n.drawRoundRect(l, top, r, b, rad, rad, g) }
        g.style = Paint.Style.STROKE; g.strokeWidth = 1.6f; g.color = stroke; n.drawRoundRect(l, top, r, b, rad, rad, g)
    }

    fun draw(sheet: Sheet, d: SheetData) = when (sheet) {
        Sheet.Summary -> summary(d)
        Sheet.Compact -> compact(d)
        Sheet.Bp -> { head(d, "Pomiary ciśnienia"); tiles(d, 116f); chart(d, 226f, 230f); rows(d.days.map { r -> r.map { it.first } }, 490f, 25f) }
        Sheet.Labs -> { head(d, "Wyniki badań"); labCharts(d) }
        Sheet.Meds -> { head(d, "Przyjmowanie leków"); rows(d.meds.map { listOf(it) } + d.days.map { listOf(it[0].first) }, 130f, 27f) }
    }

    private fun head(d: SheetData, title: String) { text(title, x0, 74f, 24f, true); text(d.name + ", " + d.period, x0, 96f, 14f, color = mid); rule(106f, w = 2.4f, c = a) }

    private fun tiles(d: SheetData, y: Float) {
        if (d.tiles.isEmpty()) return
        val w = (x1 - x0 - 10f * (d.tiles.size - 1)) / d.tiles.size
        d.tiles.forEachIndexed { i, (v, l) ->
            val x = x0 + i * (w + 10f)
            box(x, y, x + w, y + 88f, 10f, soft, a)
            text(v, x + 12, y + 36, 26f, true, max = w - 18); text(l, x + 12, y + 57, 12.5f, max = w - 18); rule(y + 71, x + 12, x + w * 0.6f, 3f)
        }
    }

    private fun chart(d: SheetData, y: Float, h: Float) {
        val c = d.chart ?: return
        val k = (x1 - x0 - 34f) / c.width; val sy = h / c.height
        fun px(v: Float) = x0 + 34f + v * k
        fun py(v: Float) = y + v * sy
        c.yTicks.forEach { rule(py(it.pos), x0 + 34f); text(it.label, x0, py(it.pos) + 4, 11f, color = mid) }
        if (c.refs.isNotEmpty()) { g.style = Paint.Style.STROKE; g.strokeWidth = 1.6f; g.color = if (bw) ink else 0xFFB07000.toInt(); g.pathEffect = android.graphics.DashPathEffect(floatArrayOf(8f, 6f), 0f); c.refs.forEach { n.drawLine(x0 + 34f, py(it), x1, py(it), g) }; g.pathEffect = null }
        fun curve(color: Int, w: Float, f: (pl.asystent.leki.core.TrendDay) -> Float) = c.dayRuns.forEach { r ->
            val p = Path(); r.forEachIndexed { i, j -> val q = c.days[j]; if (i == 0) p.moveTo(px(q.x), py(f(q))) else p.lineTo(px(q.x), py(f(q))) }
            g.style = Paint.Style.STROKE; g.strokeWidth = w; g.color = color; n.drawPath(p, g)
        }
        curve(mid, 2.4f) { it.dia }; curve(a, 3.2f) { it.sys }
        if (c.days.size <= 60) c.days.filter { it.sysHigh }.forEach { q ->
            g.style = Paint.Style.FILL; g.color = android.graphics.Color.WHITE; n.drawCircle(px(q.x), py(q.sys), 4.5f, g)
            g.style = Paint.Style.STROKE; g.strokeWidth = 2.4f; g.color = warn; n.drawCircle(px(q.x), py(q.sys), 4.5f, g)
        }
    }

    private fun summary(d: SheetData) {
        text(d.name, x0, 72f, 26f, true, max = 480f); text(d.period, x0, 94f, 14f, color = mid); rule(106f, w = 2.4f, c = a)
        tiles(d, 122f)
        var y = 238f
        if (d.facts.isNotEmpty()) { text("Najważniejsze w tym okresie", x0, y, 15f, true); d.facts.forEach { y += 21f; text(it, x0 + 16f, y, 13f) ; g.style = Paint.Style.FILL; g.color = ink; n.drawCircle(x0 + 5f, y - 4.5f, 2.4f, g) }; y += 36f }
        if (d.chart != null) { text("Ciśnienie", x0, y, 15f, true); chart(d, y + 8f, 200f); y += 244f }
        if (d.meds.isNotEmpty()) { text("Leki", x0, y, 15f, true); d.meds.take(5).forEach { y += 25f; text(it, x0, y, 13f, true, max = 230f); text("1", x0 + 250f, y, 13f); rule(y + 8f) }; y += 36f }
        if (y < 1040f) { box(x0, y - 8f, x1, 1080f, 10f, null, line); text("Notatki lekarza", x0 + 14f, y + 16f, 15f, true); var q = y + 44f; while (q < 1070f) { rule(q, x0 + 14f, x1 - 14f); q += 27f } }
    }

    private fun compact(d: SheetData) {
        text(d.name + ", " + d.period, x0, 66f, 14f, true); rule(76f, w = 2.4f, c = a)
        text("Dzień po dniu", x0, 104f, 15f, true)
        val half = (d.days.size + 1) / 2
        d.days.forEachIndexed { i, r ->
            val left = if (i < half) x0 else 412f; val y = 130f + (i % half.coerceAtLeast(1)) * 22f
            r.forEachIndexed { j, (v, hi) -> text(v, left + j * 95f, y, 12.5f, hi, if (hi) warn else ink, max = 92f) }
            rule(y + 7f, left, left + 336f)
        }
        var y = 130f + half * 22f + 26f
        text("Odstępstwa, zmiany i notatki", x0, y, 15f, true)
        d.facts.takeLast(3).forEach { y += 25f; text(it, x0, y, 12.5f); rule(y + 8f) }
        y += 42f
        if (d.labs.isNotEmpty()) { text("Badania", x0, y, 15f, true); d.labs.take(12).forEach { (nm, v, out) -> y += 23f; if (y < 1090f) { text(nm, x0, y, 12.5f, true, max = 200f); text(v, x0 + 250f, y, 12.5f, out, if (out) warn else ink); rule(y + 7f) } } }
    }

    private fun rows(l: List<List<String>>, top: Float, step: Float) {
        var y = top
        for (r in l) { if (y > 1085f) break; r.forEachIndexed { j, v -> text(v, x0 + j * 170f, y, 13f, max = 165f) }; if (r.size == 1) rule(y - 4f, x0 + 250f, x0 + 420f, 4f); rule(y + 8f); y += step }
    }

    private fun labCharts(d: SheetData) {
        d.labs.take(5).forEachIndexed { i, (nm, v, out) ->
            val y = 134f + i * 194f
            text(nm, x0, y, 14f, true, max = 300f)
            val l = x0 + 62f; val xs = floatArrayOf(l + 20f, l + 190f, l + 380f, x1 - 40f)
            if (!bw) { g.style = Paint.Style.FILL; g.color = 0xFFEAF0FC.toInt(); n.drawRect(l, y + 44f, x1, y + 100f, g) }
            rule(y + 44f, l, w = 1.6f, c = a); rule(y + 100f, l, w = 1.6f, c = a); rule(y + 116f, l)
            val last = y + if (out) 26f else 70f
            g.style = Paint.Style.STROKE; g.strokeWidth = 3f; g.color = a
            n.drawPath(Path().apply { moveTo(xs[0], y + 78f); lineTo(xs[1], y + 62f); lineTo(xs[2], y + 84f); lineTo(xs[3], last) }, g)
            g.style = Paint.Style.FILL; g.color = if (out) android.graphics.Color.WHITE else a; n.drawCircle(xs[3], last, 5.5f, g)
            if (out) { g.style = Paint.Style.STROKE; g.strokeWidth = 3f; g.color = warn; n.drawCircle(xs[3], last, 5.5f, g) }
            // liczby stoją pod osią, dokładnie pod swoimi punktami
            text(v, xs[3] - 18f, y + 138f, 14f, true, if (out) warn else ink, max = 60f); rule(y + 146f)
            xs.dropLast(1).forEach { rule(y + 134f, it - 16f, it + 16f, 4f) }; xs.forEach { rule(y + 158f, it - 22f, it + 22f, 3f) }
        }
    }
}

/**
 * Kobaltowe pole ekranu Raport: strony raportu, a na dolnej krawędzi szklana pigułka „Pakiet na wizytę”.
 * [below] = kolor pod polem, [sheets] = wysokość widocznych stron.
 */
@Composable
internal fun ReportHero(s: AppState, per: Period, today: LocalDate, now: LocalDateTime, below: Color, sheets: Dp, onOpen: () -> Unit, onVisit: () -> Unit, modifier: Modifier = Modifier) {
    val haze = rememberHazeState()
    val pill = 62.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.hazeSource(haze)) {
            Box(Modifier.fillMaxWidth().background(pal.hero)) { ReportSheets(s, per, today, now, Modifier.height(sheets), onOpen) }
            Spacer(Modifier.fillMaxWidth().height(pill / 2).background(below))
        }
        Row(
            // pod tekstem przesuwają się zadrukowane strony, więc krycie szkła nie schodzi za nisko
            Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = pill).glass(haze, RoundedCornerShape(31.dp), pal.glass.copy(alpha = 0.86f), floor = 0.8f).padding(start = 18.dp, end = 7.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                FitText("Pakiet na wizytę", TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = pal.ink), minSp = 10f, wrap = false)
                FitText("30 dni, wszystkie dane", TextStyle(fontSize = 13.sp, lineHeight = 17.sp, color = glassInk2), minSp = 9f, wrap = false)
            }
            Box(
                Modifier.heightIn(min = 48.dp).clip(GlassPill).background(pal.accent).clickable(role = Role.Button, onClickLabel = "Ustaw okres i zawartość na wizytę", onClick = onVisit).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Ustaw", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.accentInk)) }
        }
    }
}
