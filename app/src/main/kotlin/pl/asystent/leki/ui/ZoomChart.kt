package pl.asystent.leki.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.asystent.leki.core.ChartMath
import pl.asystent.leki.core.ChartPt
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Punkt wykresu z przybliżaniem: [x] w minutach (dowolny początek), zakres [lo]..[hi] i wartość główna [mid]; [label] („czas: wartości”)
 * pokazuje się po dotknięciu, [flag] wyróżnia punkt na czerwono (np. ciśnienie na progu lub powyżej).
 */
data class ZPoint(val x: Double, val lo: Double, val mid: Double, val hi: Double, val label: String, val flag: Boolean = false)

fun ChartPt.toZ() = ZPoint(x, lo, mid, hi, label, flag)

/** Zdarzenie na osi czasu: [kind] 0 = pomiar ciśnienia, 1 = dawka leku. */
data class ZMarker(val x: Double, val label: String, val kind: Int)

/**
 * Poziom szczegółowości: punkty (rosnąco po [ZPoint.x]) z przedziałów [step] minut (0 = pojedyncze pomiary), przerwa [gapX], po której
 * linia się urywa, i opis do legendy [name] („średnia z 5 min”).
 */
data class ZLevel(val step: Int, val points: List<ZPoint>, val gapX: Double, val name: String = "średnia z $step min") {
    val xs: DoubleArray = DoubleArray(points.size) { points[it].x }
}

/** Seria danych: nazwa do legendy, kolor, poziomy szczegółowości (od najdrobniejszego), [hollow] = kropki z pustym środkiem. */
data class ZSeries(val name: String, val color: Color, val levels: List<ZLevel>, val width: Dp = 2.4.dp, val hollow: Boolean = false)

private val PAD_L = 40.dp
private val PAD_R = 10.dp
private val PAD_B = 22.dp
private val LANE = 22.dp

/**
 * Wspólny wykres szeregów czasowych z przybliżaniem i przesuwaniem (tętno z zegarka, saturacja, oddech, HRV, ciśnienie).
 *
 * - Dwa palce: przybliżanie wokół palców; jeden palec w poziomie: przesuwanie (pionowy ruch przewija ekran); podwójne dotknięcie: przybliżenie
 *   ×2 w tym miejscu; dotknięcie: wartość najbliższego punktu albo zdarzenia. Przyciski −, +, ‹, › i „Całość” oraz suwak z podglądem całego
 *   okresu pod wykresem robią to samo bez gestów (także z TalkBack).
 * - Poziomy szczegółowości: wykres wybiera najdrobniejszy, przy którym widocznych punktów pierwszej serii jest tyle, że na każdy przypada
 *   co najmniej 4 dp (słupki 8 dp); pozostałe serie biorą poziom o tym samym kroku. Przybliżenie pokazuje więc więcej szczegółów.
 * - Wygląd ([bars], przełącznik „Krzywa / Słupki”, gdy jest [onBars]): gładka krzywa monotoniczna (przez prawdziwe wartości, bez
 *   dorysowanych górek) z gradientem pod pierwszą serią albo słupki od najniższej do najwyższej wartości z kreską średniej. Przy [pair]
 *   (np. skurczowe i rozkurczowe) pole między dwiema pierwszymi seriami jest zacienione, a słupek biegnie od drugiej do pierwszej.
 * - Pasmo typowego zakresu [band], linie progów [refs] (przerywane, z wartością) i zdarzenia [markers] w pasku nad wykresem (bliskie łączą
 *   się w znacznik z liczbą). Oś pionowa dopasowuje się do widocznego fragmentu, podziałka osi czasu do szerokości okna. Początkowe okno
 *   obejmuje [fitTo] (miejsca z danymi).
 * - Przycisk ze strzałkami w rzędzie nad wykresem otwiera go na całym ekranie ([ChartFullScreen], nagłówek [title]) z tym samym oknem widoku.
 */
@Composable
fun ZoomChart(
    series: List<ZSeries>,
    xMin: Double, xMax: Double,
    xLabel: (Double) -> String,
    axisLabel: (x: Double, step: Double) -> String,
    description: String,
    modifier: Modifier = Modifier,
    band: Pair<Double, Double>? = null,
    refs: List<Double> = emptyList(),
    markers: List<ZMarker> = emptyList(),
    height: Dp = 240.dp,
    minSpan: Double = 30.0,
    fitTo: List<Double>? = null,
    steps: List<Double> = ChartMath.TIME_STEPS,
    bars: Boolean = false,
    onBars: ((Boolean) -> Unit)? = null,
    pair: Boolean = false,
    legend: Boolean = series.size > 1,
    title: String = description.substringBefore(':'),
) {
    if (series.isEmpty() || series[0].levels.isEmpty()) return
    val start = remember(xMin, xMax, fitTo) { fitTo?.let { ChartMath.fit(it, xMin, xMax, minSpan) } ?: (xMin to xMax) }
    // widoczne okno wspólne dla wykresu na ekranie i na pełnym ekranie: po zamknięciu zostaje to, co było oglądane
    val win = remember(start) { mutableStateOf(start) }
    var big by rememberSaveable { mutableStateOf(false) }
    ZoomChartBody(series, xMin, xMax, xLabel, axisLabel, description, modifier, band, refs, markers, height, minSpan, steps, bars, onBars, pair, legend, win, fill = false, onFull = { big = true })
    if (big) ChartFullScreen(title, onClose = { big = false }) { m ->
        ZoomChartBody(series, xMin, xMax, xLabel, axisLabel, description, m, band, refs, markers, height, minSpan, steps, bars, onBars, pair, legend, win, fill = true, onFull = null)
    }
}

/** Wykres z [ZoomChart]: [fill] = na pełnym ekranie (wysokość z dostępnego miejsca, przy szerokim ekranie suwak i przyciski w jednym rzędzie). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZoomChartBody(
    series: List<ZSeries>,
    xMin: Double, xMax: Double,
    xLabel: (Double) -> String,
    axisLabel: (x: Double, step: Double) -> String,
    description: String,
    modifier: Modifier,
    band: Pair<Double, Double>?,
    refs: List<Double>,
    markers: List<ZMarker>,
    height: Dp,
    minSpan: Double,
    steps: List<Double>,
    bars: Boolean,
    onBars: ((Boolean) -> Unit)?,
    pair: Boolean,
    legend: Boolean,
    winState: MutableState<Pair<Double, Double>>,
    fill: Boolean,
    onFull: (() -> Unit)?,
) {
    val ink = pal.ink; val ink3 = pal.ink3; val line = pal.line; val accent = pal.accent; val soft = pal.accentSoft
    val warn = pal.warn; val danger = pal.danger; val surface = pal.surface
    val full = max(1.0, xMax - xMin)
    var win by winState
    val v0 = win.first; val v1 = win.second
    var sel by remember(series) { mutableStateOf<ZPoint?>(null) }
    var selMarkers by remember(markers) { mutableStateOf<List<ZMarker>>(emptyList()) }
    var plotPx by remember { mutableStateOf(0f) }
    var dotPx by remember { mutableStateOf(1f) }
    // poziom szczegółowości z liczby widocznych punktów pierwszej serii (co najmniej 4 dp na punkt, słupki 8 dp)
    val perPoint = if (bars) 8 else 4
    val maxPts = if (plotPx > 0) (plotPx / (perPoint * dotPx)).toInt().coerceAtLeast(12) else 80
    val primary = series[0]
    val li = ChartMath.pickByCount(primary.levels.map { ChartMath.countIn(it.xs, v0, v1) }, maxPts)
    val lvl = primary.levels[li]
    val cur: List<ZLevel> = series.map { s -> s.levels.firstOrNull { it.step == lvl.step } ?: s.levels[li.coerceAtMost(s.levels.lastIndex)] }
    val allPts = cur.flatMap { it.points }
    val laneH = if (markers.isEmpty()) 0.dp else LANE
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    fun show(w: Pair<Double, Double>) { win = w }

    Column(modifier) {
        // na pełnym ekranie legenda jest zawsze, bo nie ma obok opisu z ekranu, z którego wykres otwarto
        val showLegend = legend || (fill && series.size > 1)
        if (onBars != null || showLegend || onFull != null) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showLegend) series.forEach { s -> LegendSwatch(s.name, s.color) }
            }
            if (onBars != null) {
                StyleChip("Krzywa", !bars) { onBars(false) }
                StyleChip("Słupki", bars) { onBars(true) }
            }
            // pełny ekran: przy obróconym telefonie wykres zajmuje prawie cały ekran
            if (onFull != null) IconAction(Ph.ArrowsOut, "Wykres na pełnym ekranie", onFull, tonal = false)
        }
        Canvas(
            (if (fill) Modifier.weight(1f).heightIn(min = 120.dp) else Modifier.height(height + laneH)).fillMaxWidth()
                .semantics { contentDescription = "$description. Widoczny fragment: ${xLabel(v0)} – ${xLabel(v1)}." }
                // dotknięcie: wartość albo zdarzenie; podwójne: przybliżenie ×2 w tym miejscu (detektor zewnętrzny widzi, że przesuwanie zużyło zdarzenia)
                .pointerInput(allPts, markers, laneH, xMin, xMax, minSpan, winState) {
                    fun xAt(px: Float): Double {
                        val pw = size.width - PAD_L.toPx() - PAD_R.toPx()
                        return win.first + ((px - PAD_L.toPx()) / pw).coerceIn(0f, 1f) * (win.second - win.first)
                    }
                    detectTapGestures(
                        onDoubleTap = { o -> show(ChartMath.zoom(win.first, win.second, xAt(o.x), 2.0, xMin, xMax, minSpan)) },
                        onTap = { o ->
                            val a = win.first; val b = win.second
                            val pw = size.width - PAD_L.toPx() - PAD_R.toPx()
                            val x = xAt(o.x)
                            val near = markers.filter { it.x in a..b && abs(it.x - x) <= (b - a) * (16.dp.toPx() / pw) }
                            if (o.y < laneH.toPx() + 8.dp.toPx() && near.isNotEmpty()) {
                                val c = near.minBy { abs(it.x - x) }
                                // całe skupisko wokół najbliższego (te same zasady co przy rysowaniu)
                                val vis = markers.filter { it.x in a..b }
                                val groups = ChartMath.cluster(vis.map { it.x }, (b - a) * (10.dp.toPx() / pw)).map { g -> g.map { vis[it] } }
                                selMarkers = (groups.firstOrNull { c in it } ?: listOf(c)).sortedBy { it.x }; sel = null
                            } else {
                                selMarkers = emptyList()
                                sel = allPts.filter { it.x in a..b }.minByOrNull { abs(it.x - x) }
                            }
                        },
                    )
                }
                // jeden palec: przesuwanie poziome (z progiem ruchu, więc pionowe przewijanie ekranu działa dalej)
                .pointerInput(xMin, xMax, minSpan, winState) {
                    detectHorizontalDragGestures { change, dx ->
                        change.consume()
                        val pw = size.width - PAD_L.toPx() - PAD_R.toPx()
                        val a = win.first; val b = win.second
                        show(ChartMath.pan(a, b, -dx / pw * (b - a), xMin, xMax, minSpan))
                    }
                }
                // dwa palce: przybliżanie wokół środka palców (widzi zdarzenia pierwszy i je zużywa)
                .pointerInput(xMin, xMax, minSpan, winState) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent()
                            if (ev.changes.count { it.pressed } >= 2) {
                                val z = ev.calculateZoom()
                                if (z != 1f) {
                                    val pw = size.width - PAD_L.toPx() - PAD_R.toPx()
                                    val a = win.first; val b = win.second
                                    val cx = a + ((ev.calculateCentroid(useCurrent = true).x - PAD_L.toPx()) / pw).coerceIn(0f, 1f) * (b - a)
                                    show(ChartMath.zoom(a, b, cx, z.toDouble(), xMin, xMax, minSpan))
                                    ev.changes.forEach { it.consume() }
                                }
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                },
        ) {
            val padL = PAD_L.toPx(); val padB = PAD_B.toPx(); val lane = laneH.toPx()
            val padT = lane + 8.dp.toPx()
            val w = size.width - padL - PAD_R.toPx(); val h = size.height - padT - padB
            if (abs(plotPx - w) > 0.5f) { plotPx = w; dotPx = 1.dp.toPx() }
            fun px(x: Double) = (padL + (x - v0) / (v1 - v0) * w).toFloat()
            // oś czasu: podziałka dopasowana do szerokości okna, pionowe linie siatki
            val step = ChartMath.timeStep(v1 - v0, max(2, (w / 72.dp.toPx()).toInt()), steps)
            ChartMath.ticks(v0, v1, step).forEach { t ->
                val tx = px(t)
                drawLine(line.copy(alpha = .35f), Offset(tx, padT), Offset(tx, padT + h), strokeWidth = 1f)
                val txt = axisLabel(t, step)
                val tw = textWidth(txt, 10.5.sp.toPx())
                drawLabel(txt, (tx - tw / 2).coerceIn(padL - 4.dp.toPx(), max(padL - 4.dp.toPx(), size.width - tw)), size.height - 6.dp.toPx(), 10.5.sp.toPx(), ink3, Paint.Align.LEFT)
            }
            val vis = allPts.filter { it.x in v0..v1 }
            if (vis.isEmpty()) {
                drawLabel("Brak danych w tym fragmencie", padL + w / 2, padT + h / 2, 12.sp.toPx(), ink3, Paint.Align.CENTER)
            } else {
                var yLo = vis.minOf { if (bars) it.lo else it.mid }; var yHi = vis.maxOf { if (bars) it.hi else it.mid }
                refs.forEach { r -> yLo = min(yLo, r); yHi = max(yHi, r) }
                band?.let { (a, b) -> if (b - yHi < (yHi - yLo) * 0.6) yHi = max(yHi, b); if (yLo - a < (yHi - yLo) * 0.6) yLo = min(yLo, a) }
                val padY = max(1.0, (yHi - yLo) * 0.1); yLo -= padY; yHi += padY
                val yStep = ChartMath.niceStep((yHi - yLo) / max(3, (h / 44.dp.toPx()).toInt()))
                yLo = floor(yLo / yStep) * yStep; yHi = ceil(yHi / yStep) * yStep
                fun py(y: Double) = (padT + (yHi - y) / (yHi - yLo) * h).toFloat()
                band?.let { (a, b) ->
                    val t = py(min(b, yHi)); val bt = py(max(a, yLo))
                    if (bt > t) drawRect(soft.copy(alpha = .55f), Offset(padL, t), Size(w, bt - t))
                }
                var y = yLo
                while (y <= yHi + yStep / 1000) {
                    val yy = py(y)
                    drawLine(line.copy(alpha = .5f), Offset(padL, yy), Offset(padL + w, yy), strokeWidth = 1f)
                    drawLabel(fmtNum(y), padL - 6.dp.toPx(), yy + 4.dp.toPx(), 10.5.sp.toPx(), ink3, Paint.Align.RIGHT)
                    y += yStep
                }
                // progi: przerywana linia z wartością przy prawej krawędzi
                val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                refs.forEach { r ->
                    val yy = py(r)
                    drawLine(warn.copy(alpha = .8f), Offset(padL, yy), Offset(padL + w, yy), strokeWidth = 1.3.dp.toPx(), pathEffect = dash)
                    drawLabel(fmtNum(r), padL - 6.dp.toPx(), yy + 4.dp.toPx(), 10.5.sp.toPx(), warn, Paint.Align.RIGHT, bold = true)
                }
                // widoczne fragmenty serii z zapasem na połączenie z sąsiednim punktem poza oknem
                val shown = cur.map { l -> l.points.filter { it.x >= v0 - l.gapX && it.x <= v1 + l.gapX } }
                val segs = cur.mapIndexed { i, l -> splitAt(shown[i], l.gapX) }
                val visCount = shown[0].count { it.x in v0..v1 }
                val dots = visCount <= 32
                val pad = 6.dp.toPx()
                clipRect(padL - pad, padT - pad, padL + w + pad, padT + h + pad) {
                    val paired = pair && series.size >= 2
                    if (bars) {
                        val bw = (w / max(1, visCount) * 0.62f).coerceIn(3.dp.toPx(), 12.dp.toPx())
                        if (paired) {
                            // słupek od drugiej serii (np. rozkurczowe) do pierwszej (skurczowe), na czerwono, gdy któraś jest wyróżniona
                            val second = shown[1].associateBy { it.x }
                            shown[0].forEach { p ->
                                val q = second[p.x] ?: return@forEach
                                val top = py(max(p.mid, q.mid)); val bot = py(min(p.mid, q.mid))
                                val c = if (sel?.x == p.x) ink else if (p.flag || q.flag) danger else accent
                                drawRoundRect(c.copy(alpha = .9f), Offset(px(p.x) - bw / 2, top), Size(bw, max(bw, bot - top)), CornerRadius(bw / 2))
                            }
                        } else shown[0].forEach { p ->
                            val x = px(p.x); val top = py(p.hi); val bot = py(p.lo)
                            val c = if (sel == p) ink else if (p.flag) danger else series[0].color
                            if (bot - top < bw) drawCircle(c, bw / 2, Offset(x, (top + bot) / 2))
                            else drawRoundRect(c, Offset(x - bw / 2, top), Size(bw, bot - top), CornerRadius(bw / 2))
                            if (bot - top >= bw * 2 && bw >= 5.dp.toPx()) drawLine(surface, Offset(x - bw / 2 + 1.5f, py(p.mid)), Offset(x + bw / 2 - 1.5f, py(p.mid)), strokeWidth = 2.dp.toPx())
                        }
                        // pozostałe serie (np. tętno spoczynkowe) jako linie
                        for (i in (if (paired) 2 else 1) until series.size) drawSeries(segs[i], ::px, ::py, series[i].color, series[i].width.toPx(), dots, series[i].hollow, danger, surface)
                    } else {
                        if (paired) {
                            // pole między dwiema pierwszymi seriami
                            val second = shown[1].associateBy { it.x }
                            segs[0].forEach { seg ->
                                val qs = seg.mapNotNull { second[it.x] }
                                if (seg.size < 2 || qs.size != seg.size) return@forEach
                                val area = Path().apply {
                                    smooth(FloatArray(seg.size) { px(seg[it].x) }, FloatArray(seg.size) { py(seg[it].mid) }, reverse = false, start = true)
                                    smooth(FloatArray(qs.size) { px(qs[it].x) }, FloatArray(qs.size) { py(qs[it].mid) }, reverse = true, start = false)
                                    close()
                                }
                                drawPath(area, series[0].color.copy(alpha = .16f))
                            }
                        } else {
                            // gradient pod pierwszą serią
                            val bottom = padT + h
                            val fill = Brush.verticalGradient(listOf(series[0].color.copy(alpha = .38f), series[0].color.copy(alpha = .02f)), startY = padT, endY = bottom)
                            segs[0].forEach { seg ->
                                if (seg.size < 2) return@forEach
                                val xs = FloatArray(seg.size) { px(seg[it].x) }; val ys = FloatArray(seg.size) { py(seg[it].mid) }
                                drawPath(Path().apply { smooth(xs, ys, reverse = false, start = true); lineTo(xs.last(), bottom); lineTo(xs.first(), bottom); close() }, fill)
                            }
                        }
                        for (i in series.indices.reversed()) drawSeries(segs[i], ::px, ::py, series[i].color, series[i].width.toPx(), dots, series[i].hollow, danger, surface)
                    }
                }
                // wybrany punkt: pionowa linia, kropka i podpis (pod spodem, gdy punkt jest wysoko)
                sel?.let { p ->
                    if (p.x in v0..v1) {
                        val tx = px(p.x); val ty = py(p.mid)
                        drawLine(ink.copy(alpha = .55f), Offset(tx, padT), Offset(tx, padT + h), strokeWidth = 1.dp.toPx())
                        val si = cur.indexOfFirst { p in it.points }.coerceAtLeast(0)
                        if (!bars || si > 0) {
                            drawCircle(surface, 6.dp.toPx(), Offset(tx, ty))
                            drawCircle(if (p.flag) danger else series[si].color, 4.5.dp.toPx(), Offset(tx, ty))
                        }
                        val high = ty < padT + h * 0.35f
                        tooltip(p.label.split(": ", limit = 2), tx, if (high) padT + h - 4.dp.toPx() else padT + 4.dp.toPx(), high, padL, w, ink, line, surface)
                    }
                }
            }
            // zdarzenia: pasek nad wykresem, bliskie łączone w jeden znacznik z liczbą; cienka linia prowadząca w dół
            if (markers.isNotEmpty()) {
                val vm = markers.filter { it.x in v0..v1 }
                val r = 5.dp.toPx(); val cy = lane / 2 + 2.dp.toPx(); val base = lane + 3.dp.toPx()
                drawLine(line.copy(alpha = .6f), Offset(padL, base), Offset(padL + w, base), strokeWidth = 1f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                ChartMath.cluster(vm.map { it.x }, (v1 - v0) * (10.dp.toPx() / w)).forEach { g ->
                    val group = g.map { vm[it] }
                    val tx = px(group.map { it.x }.average())
                    val hasBp = group.any { it.kind == 0 }; val hasDose = group.any { it.kind == 1 }
                    val c = if (hasBp) warn else ink3
                    if (group.any { it in selMarkers }) group.forEach { m ->
                        drawLine((if (m.kind == 0) warn else ink3).copy(alpha = .9f), Offset(px(m.x), base), Offset(px(m.x), padT + h), strokeWidth = 1.4.dp.toPx(), pathEffect = dash)
                    } else drawLine(c.copy(alpha = .22f), Offset(tx, base), Offset(tx, padT + h), strokeWidth = 1.dp.toPx())
                    if (group.size == 1) {
                        if (hasBp) drawDiamond(tx, cy, r * 1.2f, c) else drawCircle(c, r * 0.85f, Offset(tx, cy))
                    } else {
                        val txt = if (group.size > 99) "99+" else group.size.toString()
                        val bh = 2 * r + 4.dp.toPx()
                        val bw = max(bh, textWidth(txt, 9.5.sp.toPx(), true) + 8.dp.toPx())
                        drawRoundRect(c, Offset(tx - bw / 2, cy - bh / 2), Size(bw, bh), CornerRadius(bh / 2))
                        if (hasBp && hasDose) drawRoundRect(ink3, Offset(tx - bw / 2, cy - bh / 2), Size(bw, bh), CornerRadius(bh / 2), style = Stroke(1.5.dp.toPx()))
                        drawLabel(txt, tx, cy + 3.5.dp.toPx(), 9.5.sp.toPx(), surface, Paint.Align.CENTER, bold = true)
                    }
                }
                if (selMarkers.isNotEmpty()) {
                    val l = selMarkers.take(5).map { m -> xLabel(m.x) + "  " + (if (m.kind == 0) "Ciśnienie " else "Lek: ") + m.label } +
                        (if (selMarkers.size > 5) listOf("… i ${selMarkers.size - 5} więcej") else emptyList())
                    tooltip(l, px(selMarkers.map { it.x }.average()), padT + 4.dp.toPx(), false, padL, w, ink, line, surface)
                }
            }
        }
        // podgląd całego okresu: zaznaczone okno; przeciąganie przesuwa, dotknięcie przenosi okno w to miejsce
        val slider: @Composable (Modifier) -> Unit = { m ->
            val overview = primary.levels.last()
            Canvas(
                m.semantics { contentDescription = "Suwak: przesuwa widoczny fragment wykresu" }
                    .pointerInput(xMin, xMax, minSpan, winState) {
                        detectTapGestures { o ->
                            val w = size.width - PAD_L.toPx() - PAD_R.toPx()
                            val c = xMin + ((o.x - PAD_L.toPx()) / w).coerceIn(0f, 1f) * full
                            val s = win.second - win.first
                            show(ChartMath.clamp(c - s / 2, c + s / 2, xMin, xMax, minSpan))
                        }
                    }
                    .pointerInput(xMin, xMax, minSpan, winState) {
                        detectHorizontalDragGestures { change, dx ->
                            change.consume()
                            val w = size.width - PAD_L.toPx() - PAD_R.toPx()
                            show(ChartMath.pan(win.first, win.second, dx / w * full, xMin, xMax, minSpan))
                        }
                    },
            ) {
                val padL = PAD_L.toPx(); val w = size.width - padL - PAD_R.toPx(); val h = size.height
                fun ox(x: Double) = (padL + (x - xMin) / full * w).toFloat()
                drawRoundRect(line.copy(alpha = .35f), Offset(padL, 0f), Size(w, h), CornerRadius(6.dp.toPx()))
                if (overview.points.isNotEmpty()) {
                    val lo = overview.points.minOf { it.mid }; val span = max(1.0, overview.points.maxOf { it.mid } - lo)
                    fun oy(v: Double) = (h - 4.dp.toPx() - (v - lo) / span * (h - 8.dp.toPx())).toFloat()
                    drawSeries(splitAt(overview.points, overview.gapX), ::ox, ::oy, ink3, 1.2.dp.toPx(), false, false, ink3, surface, 1.5.dp.toPx())
                }
                val a = ox(v0); val b = max(ox(v1), a + 6.dp.toPx())
                drawRoundRect(accent.copy(alpha = .22f), Offset(a, 0f), Size(b - a, h), CornerRadius(6.dp.toPx()))
                drawRoundRect(accent, Offset(a, 0f), Size(b - a, h), CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx()))
            }
        }
        val hasSlider = full > minSpan * 1.5
        val buttons: @Composable RowScope.(Modifier) -> Unit = { allMod ->
            val b = Modifier.widthIn(min = 46.dp)
            LekiButton("−", { show(ChartMath.zoom(v0, v1, (v0 + v1) / 2, 1 / 1.8, xMin, xMax, minSpan)) }, b.semantics { contentDescription = "Oddal" }, small = true, enabled = v1 - v0 < full - 1e-6)
            LekiButton("+", { show(ChartMath.zoom(v0, v1, (v0 + v1) / 2, 1.8, xMin, xMax, minSpan)) }, b.semantics { contentDescription = "Przybliż" }, small = true, enabled = v1 - v0 > minSpan + 1e-6)
            LekiButton("‹", { show(ChartMath.pan(v0, v1, -(v1 - v0) * 0.5, xMin, xMax, minSpan)) }, b.semantics { contentDescription = "Przesuń wcześniej" }, small = true, enabled = v0 > xMin + 1e-6)
            LekiButton("›", { show(ChartMath.pan(v0, v1, (v1 - v0) * 0.5, xMin, xMax, minSpan)) }, b.semantics { contentDescription = "Przesuń później" }, small = true, enabled = v1 < xMax - 1e-6)
            LekiButton("Całość", { show(xMin to xMax); sel = null; selMarkers = emptyList() }, allMod, small = true, tonal = true)
        }
        if (fill && wide) {
            // pełny ekran w poziomie: suwak i przyciski w jednym rzędzie, żeby wykres dostał jak najwięcej wysokości
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasSlider) slider(Modifier.weight(1f).height(36.dp)) else Spacer(Modifier.weight(1f))
                buttons(Modifier.widthIn(min = 80.dp))
            }
        } else {
            if (hasSlider) slider(Modifier.fillMaxWidth().padding(top = 6.dp).height(30.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                buttons(Modifier.weight(1f))
            }
        }
        Text(
            listOfNotNull(
                "Widok: ${xLabel(v0)} – ${xLabel(v1)}",
                if (bars) (if (pair && series.size >= 2) "słupek: od ${series[1].name} do ${series[0].name}" else "słupek: od najniższej do najwyższej, kreska: średnia") + " (${lvl.name})"
                else "linia: ${lvl.name}",
                "czerwone: na progu lub powyżej".takeIf { refs.isNotEmpty() },
            ).joinToString(" · "),
            style = TextStyle(fontSize = 11.5.sp, color = pal.ink3), modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/**
 * Wykres na całym ekranie (przycisk ze strzałkami pod wykresem), najwygodniejszy po obróceniu telefonu. Rysowany w głównym oknie, tak jak
 * pełnoekranowe edytory ([OverlayHost]); paski systemowe chowają się na ten czas (wracają po przesunięciu palcem od krawędzi i po zamknięciu).
 */
@Composable
private fun ChartFullScreen(title: String, onClose: () -> Unit, content: @Composable (Modifier) -> Unit) {
    val host = LocalOverlayHost.current
    if (host == null) {
        // bez hosta (np. testy renderowania): zwykłe okno dialogu
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            ChartFullBody(title, onClose, content)
        }
        return
    }
    val key = remember { Any() }
    SideEffect { host.put(key) { ChartFullBody(title, onClose, content) } }
    DisposableEffect(key) { onDispose { host.remove(key) } }
}

@Composable
private fun ChartFullBody(title: String, onClose: () -> Unit, content: @Composable (Modifier) -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    val view = LocalView.current
    DisposableEffect(view) {
        val w = (view.context as? android.app.Activity)?.window
        val c = w?.let { WindowCompat.getInsetsController(it, view) }
        c?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { c?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    Surface(Modifier.fillMaxSize().pointerInput(Unit) {}, color = pal.bg) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = "Zamknij pełny ekran" }, contentAlignment = Alignment.Center) {
                    PhIcon(Ph.X, size = 22.dp, tint = pal.ink)
                }
                Text(title, Modifier.padding(start = 6.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            }
            content(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun LegendSwatch(name: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Canvas(Modifier.size(width = 16.dp, height = 10.dp)) {
            drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
        Text(name, style = TextStyle(fontSize = 12.sp, color = pal.ink2))
    }
}

@Composable
private fun StyleChip(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = TextStyle(fontSize = 12.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) pal.accent else pal.ink3),
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) pal.accentSoft else Color.Transparent)
            .border(1.dp, if (on) pal.accentSoft else pal.line, RoundedCornerShape(50))
            .selectable(selected = on, role = Role.Tab, onClick = onClick)
            .heightIn(min = 32.dp).padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

private fun splitAt(l: List<ZPoint>, gap: Double): List<List<ZPoint>> {
    val out = ArrayList<MutableList<ZPoint>>()
    l.forEach { p -> if (out.isEmpty() || p.x - out.last().last().x > gap) out.add(mutableListOf(p)) else out.last().add(p) }
    return out
}

/**
 * Gładka krzywa przez punkty (monotoniczna, [ChartMath.monotoneSlopes]): przechodzi przez każdą wartość i nie tworzy górek ani dołków,
 * których nie ma w danych. [reverse] rysuje od końca, [start] zaczyna nową ścieżkę (inaczej dołącza linią do bieżącej).
 */
private fun Path.smooth(xs: FloatArray, ys: FloatArray, reverse: Boolean, start: Boolean) {
    val n = xs.size
    if (n == 0) return
    val m = ChartMath.monotoneSlopes(DoubleArray(n) { xs[it].toDouble() }, DoubleArray(n) { ys[it].toDouble() })
    var prev = -1
    for (i in if (reverse) (n - 1 downTo 0) else (0 until n)) {
        if (prev < 0) { if (start) moveTo(xs[i], ys[i]) else lineTo(xs[i], ys[i]) }
        else {
            val h = xs[i] - xs[prev]
            cubicTo(xs[prev] + h / 3, ys[prev] + (m[prev] * h / 3).toFloat(), xs[i] - h / 3, ys[i] - (m[i] * h / 3).toFloat(), xs[i], ys[i])
        }
        prev = i
    }
}

/**
 * Seria jako gładka linia w odcinkach. Kropki: przy [dots] wszystkie, inaczej tylko pojedyncze punkty i wyróżnione ([ZPoint.flag], kolor
 * [flagColor]); [hollow] = kropka z pustym środkiem (kolor [hole]).
 */
private fun DrawScope.drawSeries(
    segs: List<List<ZPoint>>, fx: (Double) -> Float, fy: (Double) -> Float, c: Color, width: Float, dots: Boolean,
    hollow: Boolean, flagColor: Color, hole: Color, dotR: Float = 3f * density,
) {
    segs.forEach { seg ->
        if (seg.size > 1) {
            val path = Path().apply { smooth(FloatArray(seg.size) { fx(seg[it].x) }, FloatArray(seg.size) { fy(seg[it].mid) }, reverse = false, start = true) }
            drawPath(path, c, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        seg.forEach { p ->
            if (!(dots || seg.size == 1 || p.flag)) return@forEach
            val o = Offset(fx(p.x), fy(p.mid))
            val col = if (p.flag) flagColor else c
            val r = if (p.flag) dotR * 1.2f else dotR
            if (hollow) { drawCircle(hole, r, o); drawCircle(col, r, o, style = Stroke(2f * density)) }
            else { drawCircle(col, r, o); drawCircle(hole, r, o, style = Stroke(1.2f * density)) }
        }
    }
}

private fun DrawScope.drawDiamond(x: Float, y: Float, r: Float, c: Color) {
    drawPath(Path().apply { moveTo(x, y - r); lineTo(x + r, y); lineTo(x, y + r); lineTo(x - r, y); close() }, c)
}

/** Podpis w ramce (kilka wierszy, pierwszy pogrubiony) wyśrodkowany nad [tx]; [above] = true: dół ramki w [y], inaczej góra ramki w [y]. */
private fun DrawScope.tooltip(lines: List<String>, tx: Float, y: Float, above: Boolean, padL: Float, w: Float, ink: Color, line: Color, surface: Color) {
    val ts = 11.5.sp.toPx(); val lh = ts + 4.dp.toPx()
    val tw = lines.maxOf { textWidth(it, ts, true) } + 14.dp.toPx()
    val th = lines.size * lh + 8.dp.toPx()
    val bx = (tx - tw / 2).coerceIn(padL, max(padL, padL + w - tw))
    val by = if (above) y - th else y
    drawRoundRect(surface, Offset(bx, by), Size(tw, th), CornerRadius(7.dp.toPx()))
    drawRoundRect(line, Offset(bx, by), Size(tw, th), CornerRadius(7.dp.toPx()), style = Stroke(1.dp.toPx()))
    lines.forEachIndexed { i, t -> drawLabel(t, bx + 7.dp.toPx(), by + 4.dp.toPx() + i * lh + ts, ts, ink, Paint.Align.LEFT, bold = i == 0) }
}

private fun fmtNum(v: Double): String = if (abs(v - Math.round(v)) < 1e-6) Math.round(v).toString() else "%.1f".format(v).replace('.', ',')

private fun textWidth(t: String, size: Float, bold: Boolean = false): Float =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }.measureText(t)

private fun DrawScope.drawLabel(t: String, x: Float, y: Float, size: Float, color: Color, align: Paint.Align, bold: Boolean = false) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = color.toArgb(); p.textSize = size; p.textAlign = align
    p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    drawContext.canvas.nativeCanvas.drawText(t, x, y, p)
}
