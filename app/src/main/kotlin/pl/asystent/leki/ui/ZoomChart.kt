package pl.asystent.leki.ui

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import pl.asystent.leki.core.AxisMark
import pl.asystent.leki.core.ChartMath
import pl.asystent.leki.core.ChartPt
import pl.asystent.leki.core.ChartTip
import pl.asystent.leki.core.NormBand
import pl.asystent.leki.core.lnum
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Zdarzenie w pasku pod wykresem: [kind] 0 = pomiar ciśnienia (kółko), 1 = dawka leku (romb). */
data class ZMarker(val x: Double, val label: String, val kind: Int)

/**
 * Poziom szczegółowości: punkty (rosnąco po [ChartPt.x]) z przedziałów [step] minut (0 = pojedyncze pomiary), przerwa [gapX], po której
 * linia się urywa, i opis do legendy [name] („średnia z 5 min”).
 */
data class ZLevel(val step: Int, val points: List<ChartPt>, val gapX: Double, val name: String = "średnia z $step min") {
    val xs: DoubleArray = DoubleArray(points.size) { points[it].x }
}

/** Seria danych: nazwa i poziomy szczegółowości (od najdrobniejszego). Pierwsza seria jest główna, następne rysuje cieńsza linia. */
data class ZSeries(val name: String, val levels: List<ZLevel>)

/**
 * Sposób rysowania: [Pair] = pole między dwiema pierwszymi seriami (skurczowe i rozkurczowe), [Range] = pas od najniższej do najwyższej wartości,
 * [Line] = łamana między rzadkimi wynikami (badania): odcinki proste, bo między wynikami nic nie wiadomo, kropka przy każdym wyniku, a druga
 * seria przerywaną linią.
 */
enum class ChartStyle { Pair, Range, Line }

/**
 * Wszystko, co wykres pokazuje: serie, zakres osi czasu [xMin]..[xMax] (minuty), podpisy, progi [refs], pasmo typowego zakresu [band],
 * zdarzenia [markers] i teksty: [title], zdanie [sentence] (także opis dla TalkBack) i dopisek [note] na pełnym ekranie.
 * [pointDp] = najmniejsza szerokość na punkt przy doborze poziomu szczegółowości.
 */
class ChartSpec(
    val series: List<ZSeries>,
    val xMin: Double, val xMax: Double,
    val xLabel: (Double) -> String,
    /** Podpis osi czasu w miejscu [x] przy podziałce co [step] minut i oknie szerokości [span]. */
    val axisLabel: (x: Double, step: Double, span: Double) -> String,
    val title: String,
    val description: String,
    val style: ChartStyle,
    val sentence: String = "",
    val note: String = "",
    val band: Pair<Double, Double>? = null,
    val refs: List<Double> = emptyList(),
    val markers: List<ZMarker> = emptyList(),
    val minSpan: Double = 30.0,
    val fitTo: List<Double>? = null,
    val pointDp: Int = 9,
    /** Pasy norm zmieniające się w czasie (zamiast jednego [band]). */
    val norms: List<NormBand> = emptyList(),
    /** Własna podziałka osi czasu dla okna i największej liczby podpisów; bez niej [axisLabel] co równy krok. */
    val axis: ((v0: Double, v1: Double, most: Int) -> List<AxisMark>)? = null,
    /** Zakres osi wartości dla okna; bez niego widoczne wartości, progi i pasmo. */
    val scale: ((v0: Double, v1: Double) -> Pair<Double, Double>)? = null,
    /** Najdłuższy podpis osi wartości (liczba znaków), gdy może nie zmieścić się w zwykłym marginesie. */
    val axisChars: Int = 0,
)

/** Wybór zakresu (np. 7 dni, 30 dni) pokazywany jako szklany przełącznik. */
class ChartRanges(val labels: List<String>, val selected: Int, val onSelect: (Int) -> Unit)

/** Widoczne okno i położenie celownika: wspólne dla wykresu na ekranie i na pełnym ekranie. */
class ChartView(start: Pair<Double, Double>) {
    var win by mutableStateOf(start)
    /** Położenie celownika; null = ostatni punkt. */
    var at by mutableStateOf<Double?>(null)
    /** Nazwa pokazywanego poziomu szczegółowości ([ZLevel.name]), do legendy pod wykresem. */
    var level by mutableStateOf("")
}

@Composable
fun rememberChartView(spec: ChartSpec): ChartView {
    val start = remember(spec.xMin, spec.xMax, spec.fitTo) { spec.fitTo?.let { ChartMath.fit(it, spec.xMin, spec.xMax, spec.minSpan) } ?: (spec.xMin to spec.xMax) }
    return remember(start) { ChartView(start) }
}

/** Zdarzenia pokazujemy tylko w oknie do tylu dni: na dłuższym byłby to nieczytelny ciąg znaków. */
internal const val LANE_MAX_SPAN = 45 * 1440.0

/** Ile punktów próbkuje się na krzywej przy płynnym przejściu między poziomami. */
private const val MORPH_N = 72

/** To, co było narysowane przed zmianą: krzywe w ułamkach szerokości i wysokości pola, z których wychodzi animacja. */
private class Frame(val levels: List<ZLevel>, val straight: Boolean, val v0: Double, val v1: Double, val yLo: Double, val yHi: Double) {
    /** Krzywa serii [i]: ułamek wysokości (0 = dół) w [MORPH_N] miejscach okna. */
    fun curve(i: Int, f: (ChartPt) -> Double): DoubleArray? = levels.getOrNull(i)?.let { l ->
        val y = ChartMath.sample(l.xs, DoubleArray(l.points.size) { f(l.points[it]) }, l.gapX, v0, v1, MORPH_N, straight)
        DoubleArray(MORPH_N) { (y[it] - yLo) / (yHi - yLo) }
    }
}

/**
 * Wykres szeregów czasowych na kobaltowym tle (etap 3, wariant A): ciśnienie, dane z zegarka i wyniki badań.
 *
 * - Jeden palec w poziomie: celownik skacze po punktach (z wyczuwalnym „tyknięciem”), a szklany dymek pokazuje czas, wartość i dawkę
 *   w pobliżu; pionowy ruch przewija ekran. Dwa palce: przybliżanie i przesuwanie; podwójne dotknięcie: przybliżenie ×2. Bez gestów to samo
 *   robią przyciski i suwak na pełnym ekranie oraz czynności TalkBack „Następny punkt” i „Poprzedni punkt”.
 * - Poziomy szczegółowości: najdrobniejszy, przy którym na punkt pierwszej serii przypada co najmniej [ChartSpec.pointDp]; pozostałe serie biorą
 *   poziom o tym samym kroku. Zmiana poziomu albo zakresu przechodzi płynnie (przy wyłączonych animacjach systemu od razu).
 * - Krzywa jest monotoniczna (przez prawdziwe wartości, bez dorysowanych górek); [bars] zamienia ją na słupki.
 * - Punkt wyróżniony ([ChartPt.flag], na progu lub powyżej) jest pustym bursztynowym kółkiem, więc widać go także bez rozróżniania kolorów.
 */
@Composable
fun ZoomChart(spec: ChartSpec, bars: Boolean, view: ChartView, modifier: Modifier = Modifier) {
    if (spec.series.isEmpty() || spec.series[0].levels.isEmpty()) return
    val main = pal.heroLine; val ink = pal.heroInk; val ink2 = pal.heroInk2; val hero = pal.hero; val warn = pal.heroWarn
    val series = spec.series; val xMin = spec.xMin; val xMax = spec.xMax; val minSpan = spec.minSpan
    val v0 = view.win.first; val v1 = view.win.second
    val haptic = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val tipSpace = 20.dp + 62.dp * fontScale
    val padL = 12.dp + max(24f, spec.axisChars * 6.6f).dp * fontScale
    val padR = if (spec.refs.isEmpty()) 14.dp else 10.dp + 24.dp * fontScale
    val axisH = 10.dp + 14.dp * fontScale
    val laneH = if (spec.markers.isEmpty() || v1 - v0 > LANE_MAX_SPAN) 0.dp else 24.dp

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val plotW = maxWidth - padL - padR
        val perPoint = if (bars) max(8, spec.pointDp) else spec.pointDp
        val primary = series[0]
        val li = ChartMath.pickByCount(primary.levels.map { ChartMath.countIn(it.xs, v0, v1) }, (plotW / perPoint.dp).toInt().coerceAtLeast(8))
        val lvl = primary.levels[li]
        val cur = remember(series, li) { series.map { s -> s.levels.firstOrNull { it.step == lvl.step } ?: s.levels[li.coerceAtMost(s.levels.lastIndex)] } }
        SideEffect { view.level = lvl.name }
        // punkt pod celownikiem: najbliższy w widocznym oknie, a bez wyboru ostatni
        val seli = ChartMath.nearest(lvl.xs, view.at ?: v1, v0, v1)
        val sel = lvl.points.getOrNull(seli)
        var picked by remember(spec.markers) { mutableStateOf<List<ZMarker>>(emptyList()) }
        val now by rememberUpdatedState(lvl)
        val selNow by rememberUpdatedState(seli)

        // płynne przejście: z ostatnio narysowanych krzywych do nowych
        val drawn = remember { arrayOfNulls<Frame>(1) }
        var from by remember { mutableStateOf<Frame?>(null) }
        val grow = remember { Animatable(1f) }
        val state = remember(cur, bars) { Any() }
        var seen by remember { mutableStateOf(state) }
        val fresh = seen !== state
        LaunchedEffect(state) {
            if (seen === state) return@LaunchedEffect
            grow.snapTo(0f); from = drawn[0]; seen = state
            grow.animateTo(1f, tween(420, easing = EaseOutCubic))
            from = null
        }

        fun pick(i: Int) { now.points.getOrNull(i)?.let { p -> if (i != selNow) haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick); view.at = p.x; picked = emptyList() } }
        fun step(d: Int): Boolean {
            val i = selNow + d
            if (i !in now.points.indices || now.points[i].x !in view.win.first..view.win.second) return false
            pick(i); return true
        }
        val tip: ChartTip? = if (picked.isNotEmpty()) markerTip(picked, spec.xLabel) else sel?.tip
        val tipX = if (picked.isNotEmpty()) picked.map { it.x }.average() else sel?.x
        val haze = rememberHazeState()

        Canvas(
            Modifier.fillMaxSize().hazeSource(haze)
                .semantics {
                    contentDescription = listOf(spec.description, spec.sentence, "Widoczny okres: ${spec.xLabel(v0)} – ${spec.xLabel(v1)}").filter { it.isNotEmpty() }.joinToString(". ") + "."
                    tip?.let { stateDescription = it.spoken }
                    customActions = listOf(CustomAccessibilityAction("Następny punkt") { step(1) }, CustomAccessibilityAction("Poprzedni punkt") { step(-1) })
                }
                .pointerInput(spec, view, laneH) {
                    fun xAt(px: Float): Double {
                        val w = size.width - padL.toPx() - padR.toPx()
                        return view.win.first + ((px - padL.toPx()) / w).coerceIn(0f, 1f) * (view.win.second - view.win.first)
                    }
                    detectTapGestures(
                        onDoubleTap = { o -> view.win = ChartMath.zoom(view.win.first, view.win.second, xAt(o.x), 2.0, xMin, xMax, minSpan) },
                        onTap = { o ->
                            val a = view.win.first; val b = view.win.second; val x = xAt(o.x)
                            val dp = (b - a) / (size.width - padL.toPx() - padR.toPx()) * 1.dp.toPx()
                            val laneTop = size.height - axisH.toPx() - laneH.toPx()
                            val group = if (laneH == 0.dp || o.y < laneTop - 6.dp.toPx()) null else {
                                val vis = spec.markers.filter { it.x in a..b }
                                ChartMath.thin(vis.map { it.x }, 9 * dp).map { g -> g.map { vis[it] } }.minByOrNull { g -> abs(g.map { it.x }.average() - x) }?.takeIf { g -> abs(g.map { it.x }.average() - x) <= 18 * dp }
                            }
                            if (group != null) picked = group else pick(ChartMath.nearest(now.xs, x, a, b))
                        },
                    )
                }
                // jeden palec: celownik (z progiem ruchu, więc pionowe przewijanie ekranu działa dalej)
                .pointerInput(spec, view) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val w = size.width - padL.toPx() - padR.toPx()
                        val x = view.win.first + ((change.position.x - padL.toPx()) / w).coerceIn(0f, 1f) * (view.win.second - view.win.first)
                        pick(ChartMath.nearest(now.xs, x, view.win.first, view.win.second))
                    }
                }
                // dwa palce: przybliżanie wokół środka palców i przesuwanie (widzi zdarzenia pierwszy i je zużywa)
                .pointerInput(spec, view) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent()
                            if (ev.changes.count { it.pressed } >= 2) {
                                val w = size.width - padL.toPx() - padR.toPx()
                                val z = ev.calculateZoom(); val dx = ev.calculatePan().x
                                val (a, b) = ChartMath.pan(view.win.first, view.win.second, -dx / w * (view.win.second - view.win.first), xMin, xMax, minSpan)
                                val cx = a + ((ev.calculateCentroid(useCurrent = true).x - padL.toPx()) / w).coerceIn(0f, 1f) * (b - a)
                                view.win = if (z == 1f) a to b else ChartMath.zoom(a, b, cx, z.toDouble(), xMin, xMax, minSpan)
                                ev.changes.forEach { it.consume() }
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                },
        ) {
            val left = padL.toPx(); val top = tipSpace.toPx()
            val w = size.width - left - padR.toPx(); val h = size.height - top - axisH.toPx() - laneH.toPx() - 6.dp.toPx()
            if (w <= 0 || h <= 0) return@Canvas
            fun px(x: Double) = (left + (x - v0) / (v1 - v0) * w).toFloat()
            val small = 11.5.sp.toPx()

            var lastEnd = Float.NEGATIVE_INFINITY
            fun mark(x: Double, txt: String) {
                val tw = textWidth(txt, small)
                val lx = (px(x) - tw / 2).coerceIn(2.dp.toPx(), max(2.dp.toPx(), size.width - tw - 2.dp.toPx()))
                if (lx < lastEnd + 6.dp.toPx()) return
                drawLabel(txt, lx, size.height - 6.dp.toPx(), small, ink2, Paint.Align.LEFT); lastEnd = lx + tw
            }
            // oś czasu; podpis dnia stoi pośrodku doby, podpis godziny dokładnie na godzinie
            if (spec.axis != null) spec.axis.invoke(v0, v1, max(2, (w / (62.dp.toPx() * fontScale)).toInt())).forEach { mark(it.x, it.text) }
            else {
            val step = ChartMath.timeStep(v1 - v0, max(2, (w / (40.dp.toPx() * fontScale)).toInt()))
            val shift = if (step >= 1440) 720.0 else 0.0
            ChartMath.ticks(v0 - shift, v1, step).forEach { t -> if (t + shift in v0..v1) mark(t + shift, spec.axisLabel(t, step, v1 - v0)) }
            }

            val shown = cur.map { l -> l.points.filter { it.x >= v0 - l.gapX && it.x <= v1 + l.gapX } }
            val vis = shown.flatMap { l -> l.filter { it.x in v0..v1 } }
            if (vis.isEmpty()) {
                drawn[0] = null
                drawLabel("Brak danych w tym fragmencie", left + w / 2, top + h / 2, 13.sp.toPx(), ink2, Paint.Align.CENTER)
            } else {
                val wide = spec.style == ChartStyle.Range
                var yLo = vis.minOf { if (wide) it.lo else it.mid }; var yHi = vis.maxOf { if (wide) it.hi else it.mid }
                spec.refs.forEach { r -> yLo = min(yLo, r); yHi = max(yHi, r) }
                spec.band?.let { (a, b) -> if (b - yHi < (yHi - yLo) * 0.6) yHi = max(yHi, b); if (yLo - a < (yHi - yLo) * 0.6) yLo = min(yLo, a) }
                if (spec.scale != null) spec.scale.invoke(v0, v1).let { (a, b) -> yLo = a; yHi = b }
                else { val padY = max(1.0, (yHi - yLo) * 0.06); yLo -= padY; yHi += padY }
                val yStep = ChartMath.niceStep((yHi - yLo) / (h / 32.dp.toPx()).toInt().coerceIn(3, 8))
                fun py(y: Double) = (top + (yHi - y) / (yHi - yLo) * h).toFloat()
                spec.band?.let { (a, b) ->
                    val t = py(min(b, yHi)); val bt = py(max(a, yLo))
                    if (bt > t) drawRect(main.copy(alpha = .13f), Offset(left, t), Size(w, bt - t))
                }
                val grid = ChartMath.ticks(yLo, yHi, yStep)
                if (spec.norms.isNotEmpty()) norms(spec.norms.filter { it.to > v0 && it.from < v1 }, left, top, w, h, ::px, ::py, main, ink2, small, grid.map { py(it) }, shown.map { l -> l.map { Offset(px(it.x), py(it.mid)) } })
                grid.forEach { y ->
                    val yy = py(y)
                    drawLine(main.copy(alpha = .16f), Offset(left, yy), Offset(left + w, yy), strokeWidth = 1.dp.toPx())
                    drawLabel(if (spec.scale != null) lnum(y) else fmtNum(y), left - 8.dp.toPx(), yy + small * 0.36f, small, ink2, Paint.Align.RIGHT)
                }
                val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                spec.refs.forEach { r ->
                    val yy = py(r)
                    drawLine(warn, Offset(left, yy), Offset(left + w, yy), strokeWidth = 1.4.dp.toPx(), pathEffect = dash)
                    drawLabel(fmtNum(r), left + w + 5.dp.toPx(), yy + small * 0.36f, small, warn, Paint.Align.LEFT, bold = true)
                }

                val segs = cur.mapIndexed { i, l -> splitAt(shown[i], l.gapX) }
                val count = shown[0].count { it.x in v0..v1 }
                val roomy = w / max(1, count) >= 7.dp.toPx()
                val pair = spec.style == ChartStyle.Pair && series.size >= 2; val line = spec.style == ChartStyle.Line
                // klatka tuż przed startem animacji (stan już nowy, efekt jeszcze nie ruszył): zostaje poprzedni rysunek
                val base = from ?: if (fresh) drawn[0] else null
                val k = if (base == null) 1f else if (from == null) 0f else grow.value
                val frame = Frame(cur, line, v0, v1, yLo, yHi)
                val edge = 7.dp.toPx()
                clipRect(left - edge, top - edge, left + w + edge, top + h + edge) {
                    // przerwy bez odczytów (zdjęty zegarek)
                    if (wide && !bars) segs[0].zipWithNext { a, b ->
                        val x1 = px(a.last().x) + 3.dp.toPx(); val x2 = px(b.first().x) - 3.dp.toPx()
                        if (x2 - x1 > 4.dp.toPx()) drawRoundRect(main.copy(alpha = .10f), Offset(x1, top), Size(x2 - x1, h), CornerRadius(8.dp.toPx()))
                    }
                    if (bars) {
                        val bw = (w / max(1, count) * 0.52f).coerceIn(3.dp.toPx(), 12.dp.toPx())
                        val second = if (pair) shown[1].associateBy { it.x } else emptyMap()
                        shown[0].forEach { p ->
                            val q = second[p.x]
                            if (pair && q == null) return@forEach
                            val hi = if (q != null) p.mid else p.hi; val lo = q?.mid ?: p.lo
                            // słupki wyrastają ze środka swojego zakresu
                            val c = (hi + lo) / 2; val t = py(c + (hi - c) * k); val b = py(c + (lo - c) * k)
                            val x = px(p.x); val tall = max(bw, b - t); val y = (t + b) / 2 - tall / 2
                            drawRoundRect(main.copy(alpha = if (pair) .74f else .42f), Offset(x - bw / 2, y), Size(bw, tall), CornerRadius(bw / 2))
                            if (pair) { if (k == 1f) { if (p.flag) ring(Offset(x, py(p.mid)), warn, hero); if (q!!.flag) ring(Offset(x, py(q.mid)), warn, hero) } }
                            else drawCircle(if (bw < 5.dp.toPx()) main else ink, (bw * 0.42f).coerceIn(1.6.dp.toPx(), 4.dp.toPx()), Offset(x, py(p.mid)))
                        }
                        // dalsze serie (tętno spoczynkowe) jako cienka linia
                        if (!pair) for (i in 1 until series.size) segs[i].forEach { seg ->
                            if (seg.size > 1) drawPath(Path().apply { smooth(FloatArray(seg.size) { px(seg[it].x) }, FloatArray(seg.size) { py(seg[it].mid) }, reverse = false, start = true) }, ink.copy(alpha = .9f * k), style = lineStroke(i))
                        }
                    } else if (k < 1f) {
                        // przejście: krzywe z poprzedniego stanu zbliżają się do nowych, bez kropek
                        fun mix(i: Int, f: (ChartPt) -> Double): DoubleArray? {
                            val b = frame.curve(i, f) ?: return null
                            val a = base?.curve(i, f) ?: return b
                            // przed pierwszym i za ostatnim punktem dawnej krzywej liczy się jej skrajna wartość, żeby nowa nie zaczynała się skokiem
                            val r0 = a.indexOfFirst { !it.isNaN() }; val r1 = a.indexOfLast { !it.isNaN() }
                            if (r0 >= 0) { a.fill(a[r0], 0, r0); a.fill(a[r1], r1 + 1, a.size) }
                            return DoubleArray(MORPH_N) { if (a[it].isNaN()) b[it] else if (b[it].isNaN()) (if (k < 0.5f) a[it] else Double.NaN) else a[it] + (b[it] - a[it]) * k }
                        }
                        val hiC = if (pair) mix(0) { it.mid } else mix(0) { it.hi }
                        val loC = if (pair) mix(1) { it.mid } else mix(0) { it.lo }
                        fun fy(v: Double) = (top + (1 - v) * h).toFloat()
                        fun fx(i: Int) = left + w * i / (MORPH_N - 1)
                        if (!line && hiC != null && loC != null) runs(hiC).forEach { r ->
                            val l = r.filter { !loC[it].isNaN() }
                            if (l.size > 1) drawPath(Path().apply { moveTo(fx(l[0]), fy(hiC[l[0]])); l.drop(1).forEach { lineTo(fx(it), fy(hiC[it])) }; l.reversed().forEach { lineTo(fx(it), fy(loC[it])) }; close() }, areaBrush(main, pair, top, h))
                        }
                        for (i in series.indices.reversed()) mix(i) { it.mid }?.let { c ->
                            runs(c).forEach { r -> if (r.size > 1) drawPath(Path().apply { moveTo(fx(r[0]), fy(c[r[0]])); r.drop(1).forEach { lineTo(fx(it), fy(c[it])) } }, lineColor(i, main), style = if (line && i > 0) dashed(i) else lineStroke(i)) }
                        }
                    } else {
                        if (pair) {
                            val second = shown[1].associateBy { it.x }
                            segs[0].forEach { seg -> val qs = seg.mapNotNull { second[it.x] }; if (seg.size > 1 && qs.size == seg.size) area(seg, qs, ::px, ::py, { it.mid }, { it.mid }, areaBrush(main, true, top, h)) }
                        } else if (!line) segs[0].forEach { seg -> if (seg.size > 1) area(seg, seg, ::px, ::py, { it.hi }, { it.lo }, areaBrush(main, false, top, h)) }
                        if (line) for (i in series.indices.reversed()) segs[i].forEach { seg ->
                            if (seg.size > 1) drawPath(Path().apply { seg.forEachIndexed { k, p -> if (k == 0) moveTo(px(p.x), py(p.mid)) else lineTo(px(p.x), py(p.mid)) } }, lineColor(i, main), style = if (i > 0) dashed(i) else lineStroke(i))
                            seg.forEach { p ->
                                val o = Offset(px(p.x), py(p.mid))
                                if (i > 0) { drawCircle(hero, 4.dp.toPx(), o); drawCircle(main.copy(alpha = .85f), 2.6.dp.toPx(), o) }
                                else if (p.flag) ring(o, warn, hero)
                                else { drawCircle(hero, (if (roomy) 6.4f else 4.2f).dp.toPx(), o); drawCircle(ink, (if (roomy) 4.6f else 2.8f).dp.toPx(), o) }
                            }
                        } else for (i in series.indices.reversed()) segs[i].forEach { seg ->
                            if (seg.size > 1) drawPath(Path().apply { smooth(FloatArray(seg.size) { px(seg[it].x) }, FloatArray(seg.size) { py(seg[it].mid) }, reverse = false, start = true) }, lineColor(i, main), style = lineStroke(i))
                            seg.forEach { p ->
                                val o = Offset(px(p.x), py(p.mid))
                                if (p.flag) ring(o, warn, hero)
                                else if ((pair && roomy) || seg.size == 1) { drawCircle(hero, 4.4.dp.toPx(), o); drawCircle(main, 2.6.dp.toPx(), o) }
                            }
                        }
                    }
                }
                drawn[0] = if (k == 1f) frame else drawn[0]

                // celownik: od dymka w dół do paska zdarzeń
                if (tipX != null && tipX in v0..v1) {
                    val tx = px(tipX)
                    drawLine(ink.copy(alpha = .85f), Offset(tx, tipSpace.toPx() / 2), Offset(tx, top + h + laneH.toPx() * 0.4f), strokeWidth = 1.4.dp.toPx())
                    if (picked.isEmpty() && k == 1f) (if (line) cur.take(1) else cur).forEach { l ->
                        l.points.firstOrNull { it.x == tipX }?.let { p ->
                            val o = Offset(tx, py(p.mid))
                            drawCircle(hero, 8.dp.toPx(), o)
                            // wyróżnienie zostaje widoczne także pod celownikiem
                            if (p.flag) drawCircle(warn, 5.4.dp.toPx(), o, style = Stroke(3.dp.toPx())) else drawCircle(ink, 5.6.dp.toPx(), o)
                        }
                    }
                }
            }
            // pasek zdarzeń: romb = dawka, kółko = pomiar ciśnienia; bliskie zdarzenia jednego rodzaju mają wspólny znak
            if (laneH > 0.dp) {
                val vm = spec.markers.filter { it.x in v0..v1 }
                val cy = top + h + 6.dp.toPx() + laneH.toPx() / 2
                val tol = (v1 - v0) * (9.dp.toPx() / w)
                listOf(1, 0).forEach { kind ->
                    val l = vm.filter { it.kind == kind }
                    ChartMath.thin(l.map { it.x }, tol).forEach { g ->
                        val c = Offset(px(g.map { l[it].x }.average()), cy); val on = g.any { l[it] in picked }
                        if (kind == 1) drawDiamond(c.x, c.y, (if (on) 6.5f else 4.6f).dp.toPx(), ink)
                        else { drawCircle(hero, 5.6.dp.toPx(), c); drawCircle(ink, (if (on) 5.4f else 3.8f).dp.toPx(), c, style = Stroke(2.dp.toPx())) }
                    }
                }
            }
        }
        // dymek nad liniami; dla czytnika ekranu jest stanem wykresu
        if (tip != null && tipX != null && tipX in v0..v1) TipBubble(tip, ((tipX - v0) / (v1 - v0)).toFloat(), padL, padR, haze)
    }
}

/** Dymek wyśrodkowany nad celownikiem ([at] = ułamek szerokości pola), dosunięty do krawędzi wykresu. */
@Composable
internal fun TipBubble(t: ChartTip, at: Float, padL: Dp, padR: Dp, haze: HazeState) {
    Column(
        Modifier.clearAndSetSemantics { }.padding(top = 4.dp).layout { m, c ->
            val p = m.measure(c.copy(minWidth = 0, minHeight = 0, maxWidth = min(c.maxWidth, 280.dp.roundToPx())))
            val x = padL.toPx() + (c.maxWidth - padL.toPx() - padR.toPx()) * at - p.width / 2f
            layout(c.maxWidth, p.height) { p.place(x.toInt().coerceIn(8.dp.roundToPx(), max(8.dp.roundToPx(), c.maxWidth - p.width - 8.dp.roundToPx())), 0) }
        }.glass(haze, RoundedCornerShape(16.dp), pal.glass.copy(alpha = 0.84f), floor = 0.62f).padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(t.head, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TNUM, color = glassInk2))
        if (t.value.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t.value, Modifier.alignByBaseline(), maxLines = 1, style = TextStyle(fontSize = 20.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink))
            if (t.unit.isNotEmpty()) Text(t.unit, Modifier.alignByBaseline(), maxLines = 1, style = TextStyle(fontSize = 12.sp, fontFeatureSettings = TNUM, color = glassInk2))
        }
        t.lines.forEach { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontFeatureSettings = TNUM, color = glassInk2)) }
    }
}

private fun markerTip(l: List<ZMarker>, xLabel: (Double) -> String): ChartTip {
    val s = l.sortedBy { it.x }
    fun one(m: ZMarker) = (if (m.kind == 0) "ciśnienie " else "") + m.label
    return if (s.size == 1) ChartTip(xLabel(s[0].x), "", lines = listOf(one(s[0])))
    else ChartTip("${xLabel(s.first().x)} – ${xLabel(s.last().x)}", "", lines = s.take(3).map(::one) + (if (s.size > 3) listOf("i jeszcze ${s.size - 3}") else emptyList()))
}

/** [GlassRanges] na gładkim kobaltowym tle pełnego ekranu, gdzie nie ma czego rozmywać poza kolorem tła. */
@Composable
internal fun RangesOnHero(r: ChartRanges, modifier: Modifier, role: Role = Role.RadioButton) {
    val haze = rememberHazeState()
    Box(modifier) {
        Box(Modifier.matchParentSize().hazeSource(haze).background(pal.hero))
        GlassRanges(r, haze, role = role)
    }
}

/** Szklany przełącznik zakresu; zaznaczenie przesuwa się między segmentami. */
@Composable
fun GlassRanges(r: ChartRanges, haze: HazeState?, modifier: Modifier = Modifier, role: Role = Role.RadioButton) {
    val gap = 5.dp
    BoxWithConstraints(modifier.fillMaxWidth().heightIn(min = 52.dp).glass(haze, GlassPill, pal.glass.copy(alpha = pal.glass.alpha + 0.08f)).padding(gap)) {
        val seg = maxWidth / r.labels.size
        // jedna wielkość dla wszystkich napisów: tyle, żeby zmieścił się najdłuższy
        val measurer = androidx.compose.ui.text.rememberTextMeasurer(); val style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
        val widest = r.labels.maxOf { measurer.measure(it, style.inter(), maxLines = 1, softWrap = false).size.width }
        val size = (14.5f * (with(androidx.compose.ui.platform.LocalDensity.current) { (seg - 12.dp).toPx() } / widest)).coerceIn(9f, 14.5f)
        val x by animateDpAsState(seg * r.selected.coerceAtLeast(0), MaterialTheme.motionScheme.defaultSpatialSpec(), label = "zakres")
        if (r.selected >= 0) Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), 0) }.width(seg).height(42.dp).clip(GlassPill).background(pal.accent))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            r.labels.forEachIndexed { i, t ->
                // kolor napisu zależy od położenia zaznaczenia w ruchu, żeby napis był cały czas czytelny
                val on = abs((x - seg * i).value) < seg.value / 2
                Box(Modifier.width(seg).height(42.dp).clip(GlassPill).selectable(selected = i == r.selected, role = role, onClick = { r.onSelect(i) }).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    FitText(t, style.copy(fontSize = size.sp, color = if (on) pal.accentInk else pal.ink), textAlign = TextAlign.Center, minSp = 9f, wrap = false)
                }
            }
        }
    }
}

/** Okrągły przycisk na kobaltowym tle z tekstem („−”, „+”, „Całość”). */
@Composable
private fun HeroButton(text: String, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 44.dp).widthIn(min = 44.dp).clip(GlassPill).background(pal.heroInk.copy(alpha = if (enabled) 0.14f else 0.05f)).border(1.dp, pal.heroInk.copy(alpha = if (enabled) 0.28f else 0.12f), GlassPill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = description; if (!enabled) disabled() }.padding(horizontal = if (text.length > 1) 16.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, Modifier.clearAndSetSemantics { }, style = TextStyle(fontSize = if (text.length > 1) 14.sp else 20.sp, fontWeight = FontWeight.SemiBold, color = pal.heroInk.copy(alpha = if (enabled) 1f else 0.45f))) }
}

/** Podgląd całego okresu z zaznaczonym oknem; przeciąganie przesuwa okno, dotknięcie przenosi je w to miejsce. */
@Composable
private fun Overview(spec: ChartSpec, view: ChartView, modifier: Modifier) {
    val main = pal.heroLine; val ink = pal.heroInk
    val full = max(1.0, spec.xMax - spec.xMin)
    // najdrobniejszy poziom, który mieści się na pasku bez zlewania
    val all = spec.series[0].levels.let { l -> l[ChartMath.pickByCount(l.map { it.points.size }, 90)] }
    Canvas(
        modifier.semantics { contentDescription = "Suwak: przesuwa widoczny fragment wykresu" }
            .pointerInput(spec, view) {
                detectTapGestures { o ->
                    val c = spec.xMin + (o.x / size.width).coerceIn(0f, 1f) * full; val s = view.win.second - view.win.first
                    view.win = ChartMath.clamp(c - s / 2, c + s / 2, spec.xMin, spec.xMax, spec.minSpan)
                }
            }
            .pointerInput(spec, view) {
                detectHorizontalDragGestures { change, dx -> change.consume(); view.win = ChartMath.pan(view.win.first, view.win.second, dx / size.width * full, spec.xMin, spec.xMax, spec.minSpan) }
            },
    ) {
        val r = CornerRadius(12.dp.toPx())
        fun ox(x: Double) = ((x - spec.xMin) / full * size.width).toFloat()
        drawRoundRect(main.copy(alpha = .14f), cornerRadius = r)
        if (all.points.isNotEmpty()) {
            val lo = all.points.minOf { it.mid }; val span = (all.points.maxOf { it.mid } - lo).takeIf { it > 0 } ?: 1.0
            fun oy(v: Double) = (size.height - 8.dp.toPx() - (v - lo) / span * (size.height - 16.dp.toPx())).toFloat()
            splitAt(all.points, all.gapX).forEach { seg ->
                if (seg.size > 1) drawPath(Path().apply { if (spec.style == ChartStyle.Line) seg.forEachIndexed { k, p -> if (k == 0) moveTo(ox(p.x), oy(p.mid)) else lineTo(ox(p.x), oy(p.mid)) } else smooth(FloatArray(seg.size) { ox(seg[it].x) }, FloatArray(seg.size) { oy(seg[it].mid) }, reverse = false, start = true) }, main.copy(alpha = .8f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                else drawCircle(main.copy(alpha = .8f), 1.6.dp.toPx(), Offset(ox(seg[0].x), oy(seg[0].mid)))
            }
        }
        val a = ox(view.win.first); val b = max(ox(view.win.second), a + 14.dp.toPx())
        drawRoundRect(ink.copy(alpha = .20f), Offset(a, 0f), Size(b - a, size.height), r)
        drawRoundRect(ink, Offset(a + 1.dp.toPx(), 1.dp.toPx()), Size(b - a - 2.dp.toPx(), size.height - 2.dp.toPx()), r, style = Stroke(2.dp.toPx()))
    }
}

/**
 * Wykres na całym ekranie, najwygodniejszy po obróceniu telefonu. Rysowany w głównym oknie, tak jak pełnoekranowe edytory ([OverlayHost]);
 * paski systemowe chowają się na ten czas (wracają po przesunięciu palcem od krawędzi i po zamknięciu). Bez [onBars] nie ma słupków do wyboru.
 */
@Composable
fun ChartFullScreen(spec: ChartSpec, view: ChartView, bars: Boolean, onBars: ((Boolean) -> Unit)?, onClose: () -> Unit, ranges: ChartRanges? = null) {
    val host = LocalOverlayHost.current
    if (host == null) {
        // bez hosta (np. testy renderowania): zwykłe okno dialogu
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { ChartFullBody(spec, view, bars, onBars, onClose, ranges) }
        return
    }
    val key = remember { Any() }
    SideEffect { host.put(key, OverlayKind.Hero) { ChartFullBody(spec, view, bars, onBars, onClose, ranges) } }
    DisposableEffect(key) { onDispose { host.remove(key) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartFullBody(spec: ChartSpec, view: ChartView, bars: Boolean, onBars: ((Boolean) -> Unit)?, onClose: () -> Unit, ranges: ChartRanges?) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    val v = LocalView.current
    DisposableEffect(v) {
        val w = (v.context as? android.app.Activity)?.window
        val c = w?.let { WindowCompat.getInsetsController(it, v) }
        c?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { c?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val v0 = view.win.first; val v1 = view.win.second; val full = max(1.0, spec.xMax - spec.xMin)
    fun show(w: Pair<Double, Double>) { view.win = w }
    Surface(Modifier.fillMaxSize().pointerInput(Unit) {}, color = pal.hero) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroIcon(Ph.X, "Zamknij pełny ekran", onClick = onClose)
                Column(Modifier.weight(1f)) {
                    Text(spec.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.heroInk))
                    val sub = listOf(spec.sentence, spec.note).filter { it.isNotEmpty() }.joinToString(". ")
                    if (sub.isNotEmpty()) Text(sub, maxLines = 2, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, color = pal.heroInk2))
                }
                if (wide && ranges != null) RangesOnHero(ranges, Modifier.width((82 * ranges.labels.size).dp))
            }
            if (!wide && ranges != null) RangesOnHero(ranges, Modifier.padding(top = 10.dp))
            ZoomChart(spec, bars, view, Modifier.padding(top = 4.dp).weight(1f))
            val buttons: @Composable () -> Unit = {
                if (onBars != null) HeroIcon(if (bars) Ph.ChartLine else Ph.ChartBar, if (bars) "Pokaż krzywą" else "Pokaż słupki") { onBars(!bars) }
                HeroButton("−", "Oddal", v1 - v0 < full - 1e-6) { show(ChartMath.zoom(v0, v1, (v0 + v1) / 2, 1 / 1.8, spec.xMin, spec.xMax, spec.minSpan)) }
                HeroButton("+", "Przybliż", v1 - v0 > spec.minSpan + 1e-6) { show(ChartMath.zoom(v0, v1, (v0 + v1) / 2, 1.8, spec.xMin, spec.xMax, spec.minSpan)) }
                HeroButton("‹", "Przesuń wcześniej", v0 > spec.xMin + 1e-6) { show(ChartMath.pan(v0, v1, -(v1 - v0) * 0.5, spec.xMin, spec.xMax, spec.minSpan)) }
                HeroButton("›", "Przesuń później", v1 < spec.xMax - 1e-6) { show(ChartMath.pan(v0, v1, (v1 - v0) * 0.5, spec.xMin, spec.xMax, spec.minSpan)) }
                HeroButton("Całość", "Cały okres", v1 - v0 < full - 1e-6) { show(spec.xMin to spec.xMax) }
            }
            if (wide) Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Overview(spec, view, Modifier.weight(1f).height(38.dp))
                buttons()
            } else {
                Overview(spec, view, Modifier.fillMaxWidth().padding(top = 4.dp).height(38.dp))
                FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons() }
            }
        }
    }
}

// ---------- rysowanie ----------

private fun splitAt(l: List<ChartPt>, gap: Double): List<List<ChartPt>> {
    val out = ArrayList<MutableList<ChartPt>>()
    l.forEach { p -> if (out.isEmpty() || p.x - out.last().last().x > gap) out.add(mutableListOf(p)) else out.last().add(p) }
    return out
}

/** Ciągi kolejnych indeksów z wartością (NaN = przerwa). */
private fun runs(v: DoubleArray): List<List<Int>> {
    val out = ArrayList<MutableList<Int>>()
    v.indices.forEach { i -> if (!v[i].isNaN()) { if (i == 0 || v[i - 1].isNaN()) out.add(mutableListOf(i)) else out.last().add(i) } }
    return out
}

private fun lineColor(i: Int, main: Color) = if (i == 0) main else main.copy(alpha = .78f)
private fun DrawScope.dashed(i: Int) = Stroke((if (i == 0) 3f else 2f).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx())))
private fun DrawScope.lineStroke(i: Int) = Stroke((if (i == 0) 3f else 1.8f).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
private fun areaBrush(main: Color, pair: Boolean, top: Float, h: Float) =
    if (pair) Brush.verticalGradient(listOf(main.copy(alpha = .40f), main.copy(alpha = .10f)), startY = top, endY = top + h) else Brush.verticalGradient(listOf(main.copy(alpha = .30f), main.copy(alpha = .30f)))

private fun DrawScope.area(a: List<ChartPt>, b: List<ChartPt>, px: (Double) -> Float, py: (Double) -> Float, up: (ChartPt) -> Double, down: (ChartPt) -> Double, brush: Brush) =
    drawPath(Path().apply {
        smooth(FloatArray(a.size) { px(a[it].x) }, FloatArray(a.size) { py(up(a[it])) }, reverse = false, start = true)
        smooth(FloatArray(b.size) { px(b[it].x) }, FloatArray(b.size) { py(down(b[it])) }, reverse = true, start = false)
        close()
    }, brush)

/**
 * Pasy norm w czasie: każdy zakres osobnym zaokrąglonym polem z podpisem w środku u góry, a w wąskim pasie nad nim. Podpis omija linie siatki
 * [grid] i linie wyników [lines] (w razie potrzeby przechodzi na prawo albo na dół pola); gdy się nie mieści, nie ma go wcale. Brak granicy =
 * pole sięga krawędzi wykresu i ma tam proste rogi.
 */
private fun DrawScope.norms(l: List<NormBand>, left: Float, top: Float, w: Float, h: Float, px: (Double) -> Float, py: (Double) -> Float, main: Color, ink: Color, size: Float, grid: List<Float>, lines: List<List<Offset>>) {
    val gap = 1.5.dp.toPx(); val r = CornerRadius(8.dp.toPx()); val edge = 4.dp.toPx()
    // czy linia wyników przechodzi przez prostokąt podpisu
    fun crossed(x0: Float, x1: Float, y0: Float, y1: Float) = lines.any { s ->
        s.any { it.x in x0 - edge..x1 + edge && it.y in y0 - edge..y1 + edge } || s.zipWithNext().any { (a, b) ->
            val c = max(a.x, x0); val d = min(b.x, x1)
            fun at(x: Float) = a.y + (b.y - a.y) * (x - a.x) / (b.x - a.x)
            c < d && max(at(c), at(d)) > y0 - edge && min(at(c), at(d)) < y1 + edge
        }
    }
    l.forEach { n ->
        val a = max(left, px(n.from) + if (n === l.first()) 0f else gap); val b = min(left + w, px(n.to) - if (n === l.last()) 0f else gap)
        val t = n.hi?.let { py(it).coerceIn(top, top + h) } ?: top; val bt = max(n.lo?.let { py(it).coerceIn(top, top + h) } ?: (top + h), t + 2.dp.toPx())
        if (b - a < 2.dp.toPx()) return@forEach
        val up = if (n.hi == null) CornerRadius.Zero else r; val down = if (n.lo == null) CornerRadius.Zero else r
        drawPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(a, t, b, bt, up, up, down, down)) }, main.copy(alpha = .22f))
        val tw = textWidth(n.label, size); val room = bt - t >= size * 2.2f
        if (tw > b - a - 16.dp.toPx()) return@forEach
        // linia bazowa podpisu odsunięta od siatki w stronę [way]
        fun clear(y: Float, way: Int): Float { val g = grid.firstOrNull { it in y - size..y + edge } ?: return y; return if (way > 0) g + size + 2.dp.toPx() else g - edge }
        val high = if (room) clear(t + size + 5.dp.toPx(), 1) else if (t - size - edge >= top) clear(t - 5.dp.toPx(), -1) else clear(bt + size + 3.dp.toPx(), 1)
        // wąski pas: gdy linia zasłania miejsce tuż nad nim, podpis staje trochę wyżej
        val spots = if (room) listOf(high, clear(bt - 7.dp.toPx(), -1)) else (0..3).map { high - it * size * 0.6f }.filter { it - size >= top || it == high }
        // po prawej podpis kończy się przed ostatnim wynikiem, bo tam na początku stoi celownik
        val end = lines.firstOrNull()?.lastOrNull()?.x?.takeIf { it > a + tw + 18.dp.toPx() }?.let { min(b, it) } ?: b
        val xs = listOf(a + 9.dp.toPx(), end - 9.dp.toPx() - tw, (a + b - tw) / 2)
        val (x, y) = spots.flatMap { y -> xs.map { it to y } }.firstOrNull { (x, y) -> !crossed(x, x + tw, y - size * 0.75f, y) } ?: (xs[0] to high)
        drawLabel(n.label, x, y, size, ink, Paint.Align.LEFT)
    }
}

/** Wartość na progu lub powyżej (w badaniach: poza normą): puste kółko, czytelne także bez rozróżniania kolorów. */
private fun DrawScope.ring(o: Offset, c: Color, hole: Color) {
    drawCircle(hole, 6.4.dp.toPx(), o); drawCircle(c, 4.2.dp.toPx(), o, style = Stroke(2.4.dp.toPx()))
}

/**
 * Gładka krzywa przez punkty (monotoniczna, [ChartMath.monotoneSlopes]): przechodzi przez każdą wartość i nie tworzy górek ani dołków,
 * których nie ma w danych. [reverse] rysuje od końca, [start] zaczyna nową ścieżkę (inaczej dołącza linią do bieżącej).
 */
internal fun Path.smooth(xs: FloatArray, ys: FloatArray, reverse: Boolean, start: Boolean) {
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

fun DrawScope.drawDiamond(x: Float, y: Float, r: Float, c: Color) {
    drawPath(Path().apply { moveTo(x, y - r); lineTo(x + r, y); lineTo(x, y + r); lineTo(x - r, y); close() }, c)
}

private fun fmtNum(v: Double): String = if (abs(v - Math.round(v)) < 1e-6) Math.round(v).toString() else "%.1f".format(v).replace('.', ',')

internal fun textWidth(t: String, size: Float, bold: Boolean = false): Float =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; ChartFont.apply(this, bold) }.measureText(t)

internal fun DrawScope.drawLabel(t: String, x: Float, y: Float, size: Float, color: Color, align: Paint.Align, bold: Boolean = false) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = color.toArgb(); p.textSize = size; p.textAlign = align
    ChartFont.apply(p, bold)
    drawContext.canvas.nativeCanvas.drawText(t, x, y, p)
}
