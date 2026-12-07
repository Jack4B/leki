package pl.asystent.leki.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.asystent.leki.core.ChartMath
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Punkt wykresu z przybliżaniem: [x] w minutach (dowolny początek), zakres [lo]..[hi] i wartość główna [mid]; [label] pokazuje się po dotknięciu. */
data class ZPoint(val x: Double, val lo: Double, val mid: Double, val hi: Double, val label: String)

/** Zdarzenie na osi czasu: [kind] 0 = pomiar ciśnienia, 1 = dawka leku. */
data class ZMarker(val x: Double, val label: String, val kind: Int)

/** Poziom szczegółowości: punkty z przedziałów [step] minut, przerwa [gapX], po której linia się urywa, i opis do legendy [name] („z 5 min”). */
data class ZLevel(val step: Int, val points: List<ZPoint>, val gapX: Double, val name: String = "z $step min", val extra: List<ZPoint> = emptyList())

private val PAD_L = 40.dp
private val PAD_R = 10.dp
private val PAD_B = 22.dp
private val LANE = 22.dp

/**
 * Wykres szeregu czasowego z przybliżaniem i przesuwaniem.
 *
 * - Dwa palce: przybliżanie wokół palców; jeden palec w poziomie: przesuwanie (pionowy ruch przewija ekran); podwójne dotknięcie: przybliżenie
 *   ×2 w tym miejscu; dotknięcie: wartość najbliższego punktu albo zdarzenia. Przyciski −, +, ‹, › i „Całość” oraz suwak z podglądem całego
 *   okresu pod wykresem robią to samo bez gestów (także z TalkBack).
 * - Z [levels] (od najdrobniejszego) wykres sam dobiera szerokość przedziału do widocznego fragmentu (cała doba: 30 min, godzina: 1 min),
 *   więc przybliżenie pokazuje więcej szczegółów, a nie tylko większe kreski. Bez [levels] rysuje [points].
 * - Dwa wyglądy ([bars], przełącznik „Krzywa / Słupki”, gdy jest [onBars]): gładka krzywa średnich z gradientem pod spodem albo słupki
 *   od najniższej do najwyższej wartości z kreską średniej. Linia urywa się w przerwach; opcjonalnie druga linia [extra], pasmo
 *   typowego zakresu [band] i zdarzenia [markers] w osobnym pasku nad wykresem (bliskie zdarzenia łączą się w jeden znacznik z liczbą).
 * - Oś pionowa dopasowuje się do widocznego fragmentu, podziałka osi czasu do szerokości okna. Początkowe okno obejmuje [fitTo] (miejsca
 *   z danymi), żeby kilka godzin noszenia zegarka nie było ściśnięte w rogu całej doby.
 */
@Composable
fun ZoomChart(
    points: List<ZPoint>,
    xMin: Double, xMax: Double,
    xLabel: (Double) -> String,
    axisLabel: (x: Double, step: Double) -> String,
    description: String,
    modifier: Modifier = Modifier,
    levels: List<ZLevel> = emptyList(),
    band: Pair<Double, Double>? = null,
    extra: List<ZPoint> = emptyList(),
    extraName: String = "",
    markers: List<ZMarker> = emptyList(),
    gapX: Double = Double.MAX_VALUE,
    unit: String = "",
    height: Dp = 240.dp,
    minSpan: Double = 30.0,
    fitTo: List<Double>? = null,
    steps: List<Double> = ChartMath.TIME_STEPS,
    bars: Boolean = false,
    onBars: ((Boolean) -> Unit)? = null,
) {
    val ink = pal.ink; val ink3 = pal.ink3; val line = pal.line; val accent = pal.accent; val soft = pal.accentSoft
    val warn = pal.warn; val danger = pal.danger; val surface = pal.surface
    val full = max(1.0, xMax - xMin)
    val start = remember(xMin, xMax, fitTo) { fitTo?.let { ChartMath.fit(it, xMin, xMax, minSpan) } ?: (xMin to xMax) }
    var win by remember(start) { mutableStateOf(start) }
    val v0 = win.first; val v1 = win.second
    var sel by remember(points, levels) { mutableStateOf<ZPoint?>(null) }
    var selMarkers by remember(markers) { mutableStateOf<List<ZMarker>>(emptyList()) }
    var plotPx by remember { mutableStateOf(0f) }
    var dotPx by remember { mutableStateOf(1f) }
    // szerokość przedziału: na każdy punkt co najmniej 4 dp szerokości wykresu (słupki: 8 dp), żeby linia nie była poszarpana
    val perPoint = if (bars) 8 else 4
    val maxPts = if (plotPx > 0) (plotPx / (perPoint * dotPx)).toInt().coerceAtLeast(12) else 80
    val lvl = if (levels.isEmpty()) null else {
        val step = ChartMath.level(v1 - v0, maxPts, levels.map { it.step })
        levels.first { it.step == step }
    }
    val pts = lvl?.points ?: points
    val gap = lvl?.gapX ?: gapX
    // druga linia: z poziomu (np. średnie tętno spoczynkowe z tygodnia), jeśli poziomy ją mają, inaczej [extra]
    val exPts = if (lvl != null && levels.any { it.extra.isNotEmpty() }) lvl.extra else extra
    val exGap = if (lvl != null && levels.any { it.extra.isNotEmpty() }) lvl.gapX else gapX
    val laneH = if (markers.isEmpty()) 0.dp else LANE

    fun show(w: Pair<Double, Double>) { win = w }

    Column(modifier) {
        if (onBars != null) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
            StyleChip("Krzywa", !bars) { onBars(false) }
            StyleChip("Słupki", bars) { onBars(true) }
        }
        Canvas(
            Modifier.fillMaxWidth().height(height + laneH)
                .semantics { contentDescription = "$description. Widoczny fragment: ${xLabel(v0)} – ${xLabel(v1)}." }
                // dotknięcie: wartość albo zdarzenie; podwójne: przybliżenie ×2 w tym miejscu (detektor zewnętrzny widzi, że przesuwanie zużyło zdarzenia)
                .pointerInput(pts, exPts, markers, laneH, xMin, xMax, minSpan) {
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
                                sel = (pts + exPts).filter { it.x in a..b }.minByOrNull { abs(it.x - x) }
                            }
                        },
                    )
                }
                // jeden palec: przesuwanie poziome (z progiem ruchu, więc pionowe przewijanie ekranu działa dalej)
                .pointerInput(xMin, xMax, minSpan) {
                    detectHorizontalDragGestures { change, dx ->
                        change.consume()
                        val pw = size.width - PAD_L.toPx() - PAD_R.toPx()
                        val a = win.first; val b = win.second
                        show(ChartMath.pan(a, b, -dx / pw * (b - a), xMin, xMax, minSpan))
                    }
                }
                // dwa palce: przybliżanie wokół środka palców (widzi zdarzenia pierwszy i je zużywa)
                .pointerInput(xMin, xMax, minSpan) {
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
            val vis = (pts + exPts).filter { it.x in v0..v1 }
            if (vis.isEmpty()) {
                drawLabel("Brak odczytów w tym fragmencie", padL + w / 2, padT + h / 2, 12.sp.toPx(), ink3, Paint.Align.CENTER)
            } else {
                var yLo = vis.minOf { it.lo }; var yHi = vis.maxOf { it.hi }
                band?.let { (a, b) -> if (b - yHi < (yHi - yLo) * 0.6) yHi = max(yHi, b); if (yLo - a < (yHi - yLo) * 0.6) yLo = min(yLo, a) }
                val padY = max(1.0, (yHi - yLo) * 0.08); yLo -= padY; yHi += padY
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
                // widoczny fragment z zapasem na połączenie z sąsiednim punktem poza oknem
                val shown = pts.filter { it.x >= v0 - gap && it.x <= v1 + gap }.sortedBy { it.x }
                val segments = splitAt(shown, gap)
                val visCount = shown.count { it.x in v0..v1 }
                val pad = 4.dp.toPx()
                clipRect(padL - pad, padT - pad, padL + w + pad, padT + h + pad) {
                    if (bars) {
                        // słupki: od najniższej do najwyższej wartości w przedziale, kreska w kolorze tła = średnia
                        val bw = (w / max(1, visCount) * 0.62f).coerceIn(2.5.dp.toPx(), 12.dp.toPx())
                        shown.forEach { p ->
                            val x = px(p.x); val top = py(p.hi); val bot = py(p.lo)
                            val c = if (sel == p) ink else accent
                            if (bot - top < bw) drawCircle(c, bw / 2, Offset(x, (top + bot) / 2))
                            else drawRoundRect(c, Offset(x - bw / 2, top), Size(bw, bot - top), CornerRadius(bw / 2))
                            if (bot - top >= bw * 2 && bw >= 5.dp.toPx()) drawLine(surface, Offset(x - bw / 2 + 1.5f, py(p.mid)), Offset(x + bw / 2 - 1.5f, py(p.mid)), strokeWidth = 2.dp.toPx())
                        }
                    } else {
                        // krzywa: gładka linia średnich (bez sztucznych górek, przez prawdziwe wartości) i gradient pod nią
                        val bottom = padT + h
                        val fill = Brush.verticalGradient(listOf(accent.copy(alpha = .38f), accent.copy(alpha = .02f)), startY = padT, endY = bottom)
                        segments.forEach { seg ->
                            if (seg.size == 1) return@forEach
                            val xs = FloatArray(seg.size) { px(seg[it].x) }; val ys = FloatArray(seg.size) { py(seg[it].mid) }
                            val area = Path().apply { smooth(xs, ys, reverse = false, start = true); lineTo(xs.last(), bottom); lineTo(xs.first(), bottom); close() }
                            drawPath(area, fill)
                        }
                        drawSeries(segments, ::px, ::py, accent, 2.4.dp.toPx(), visCount <= 24)
                    }
                    if (exPts.isNotEmpty()) {
                        val ex = exPts.filter { it.x >= v0 - exGap && it.x <= v1 + exGap }.sortedBy { it.x }
                        drawSeries(splitAt(ex, exGap), ::px, ::py, danger.copy(alpha = .9f), 2.dp.toPx(), ex.size <= 24)
                    }
                }
                // wybrany punkt: pionowa linia, kropka i podpis (pod spodem, gdy punkt jest wysoko)
                sel?.let { p ->
                    if (p.x in v0..v1) {
                        val tx = px(p.x); val ty = py(p.mid)
                        drawLine(ink.copy(alpha = .55f), Offset(tx, padT), Offset(tx, padT + h), strokeWidth = 1.dp.toPx())
                        if (!bars || p in exPts) {
                            drawCircle(surface, 6.dp.toPx(), Offset(tx, ty))
                            drawCircle(if (p in exPts) danger else accent, 4.5.dp.toPx(), Offset(tx, ty))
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
                    val l = selMarkers.take(5).map { m -> xLabel(m.x).substringAfterLast(' ') + "  " + (if (m.kind == 0) "Ciśnienie " else "Lek: ") + m.label } +
                        (if (selMarkers.size > 5) listOf("… i ${selMarkers.size - 5} więcej") else emptyList())
                    tooltip(l, px(selMarkers.map { it.x }.average()), padT + 4.dp.toPx(), false, padL, w, ink, line, surface)
                }
            }
        }
        // podgląd całego okresu: zaznaczone okno; przeciąganie przesuwa, dotknięcie przenosi okno w to miejsce
        if (full > minSpan * 1.5) {
            val overview = levels.lastOrNull()?.points ?: points
            val overviewGap = levels.lastOrNull()?.gapX ?: gapX
            Canvas(
                Modifier.fillMaxWidth().padding(top = 6.dp).height(30.dp)
                    .semantics { contentDescription = "Suwak: przesuwa widoczny fragment wykresu" }
                    .pointerInput(xMin, xMax, minSpan) {
                        detectTapGestures { o ->
                            val w = size.width - PAD_L.toPx() - PAD_R.toPx()
                            val c = xMin + ((o.x - PAD_L.toPx()) / w).coerceIn(0f, 1f) * full
                            val s = win.second - win.first
                            show(ChartMath.clamp(c - s / 2, c + s / 2, xMin, xMax, minSpan))
                        }
                    }
                    .pointerInput(xMin, xMax, minSpan) {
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
                if (overview.isNotEmpty()) {
                    val lo = overview.minOf { it.mid }; val span = max(1.0, overview.maxOf { it.mid } - lo)
                    fun oy(v: Double) = (h - 4.dp.toPx() - (v - lo) / span * (h - 8.dp.toPx())).toFloat()
                    drawSeries(splitAt(overview.sortedBy { it.x }, overviewGap), ::ox, ::oy, ink3, 1.2.dp.toPx(), false, 1.5.dp.toPx())
                }
                val a = ox(v0); val b = max(ox(v1), a + 6.dp.toPx())
                drawRoundRect(accent.copy(alpha = .22f), Offset(a, 0f), Size(b - a, h), CornerRadius(6.dp.toPx()))
                drawRoundRect(accent, Offset(a, 0f), Size(b - a, h), CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val b = Modifier.widthIn(min = 46.dp)
            LekiButton("−", { show(ChartMath.zoom(v0, v1, (v0 + v1) / 2, 1 / 1.8, xMin, xMax, minSpan)) }, b.semantics { contentDescription = "Oddal" }, small = true, enabled = v1 - v0 < full - 1e-6)
            LekiButton("+", { show(ChartMath.zoom(v0, v1, (v0 + v1) / 2, 1.8, xMin, xMax, minSpan)) }, b.semantics { contentDescription = "Przybliż" }, small = true, enabled = v1 - v0 > minSpan + 1e-6)
            LekiButton("‹", { show(ChartMath.pan(v0, v1, -(v1 - v0) * 0.5, xMin, xMax, minSpan)) }, b.semantics { contentDescription = "Przesuń wcześniej" }, small = true, enabled = v0 > xMin + 1e-6)
            LekiButton("›", { show(ChartMath.pan(v0, v1, (v1 - v0) * 0.5, xMin, xMax, minSpan)) }, b.semantics { contentDescription = "Przesuń później" }, small = true, enabled = v1 < xMax - 1e-6)
            LekiButton("Całość", { show(xMin to xMax); sel = null; selMarkers = emptyList() }, Modifier.weight(1f), small = true, tonal = true)
        }
        Text(
            listOfNotNull(
                "Widok: ${xLabel(v0)} – ${xLabel(v1)}",
                if (bars) "słupek: od najniższej do najwyższej " + (lvl?.name ?: unit.trim()) + ", kreska: średnia"
                else "linia: średnia " + (lvl?.name ?: unit.trim()),
                extraName.takeIf { exPts.isNotEmpty() }?.let { "czerwona: $it" },
            ).joinToString(" · "),
            style = TextStyle(fontSize = 11.5.sp, color = pal.ink3), modifier = Modifier.padding(top = 6.dp),
        )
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

/** Linia wartości głównych w odcinkach; pojedynczy punkt (albo każdy, gdy [dots]) jako kropka. */
private fun DrawScope.drawSeries(segs: List<List<ZPoint>>, fx: (Double) -> Float, fy: (Double) -> Float, c: Color, width: Float, dots: Boolean, dotR: Float = 2.6f * density) {
    segs.forEach { seg ->
        if (seg.size > 1) {
            val path = Path().apply { smooth(FloatArray(seg.size) { fx(seg[it].x) }, FloatArray(seg.size) { fy(seg[it].mid) }, reverse = false, start = true) }
            drawPath(path, c, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (dots || seg.size == 1) seg.forEach { p -> drawCircle(c, dotR, Offset(fx(p.x), fy(p.mid))) }
    }
}

private fun DrawScope.drawDiamond(x: Float, y: Float, r: Float, c: Color) {
    drawPath(Path().apply { moveTo(x, y - r); lineTo(x + r, y); lineTo(x, y + r); lineTo(x - r, y); close() }, c)
}

/** Podpis w ramce (kilka wierszy) wyśrodkowany nad [tx]; [above] = true: dół ramki w [y], inaczej góra ramki w [y]. */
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
