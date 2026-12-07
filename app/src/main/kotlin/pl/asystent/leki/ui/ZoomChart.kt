package pl.asystent.leki.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Punkt wykresu z przybliżaniem: [x] w minutach (dowolny początek), zakres [lo]..[hi] i wartość główna [mid]; [label] pokazuje się po dotknięciu. */
data class ZPoint(val x: Double, val lo: Double, val mid: Double, val hi: Double, val label: String)

/** Zdarzenie na osi czasu (pionowa linia): [kind] 0 = pomiar ciśnienia, 1 = dawka leku. */
data class ZMarker(val x: Double, val label: String, val kind: Int)

/**
 * Wykres szeregu czasowego z przybliżaniem dwoma palcami, przesuwaniem i odczytem wartości po dotknięciu (najbliższy punkt). Zakres (min–max)
 * rysowany jako jasne kreski, wartość główna jako linia urywana w przerwach dłuższych niż [gapX]; opcjonalnie druga linia [extra] (np. tętno
 * spoczynkowe), pasmo typowego zakresu [band] i zdarzenia [markers]. Oś pionowa dopasowuje się do widocznego fragmentu.
 */
@Composable
fun ZoomChart(
    points: List<ZPoint>,
    xMin: Double, xMax: Double,
    xLabel: (Double) -> String,
    description: String,
    modifier: Modifier = Modifier,
    band: Pair<Double, Double>? = null,
    extra: List<ZPoint> = emptyList(),
    extraName: String = "",
    markers: List<ZMarker> = emptyList(),
    gapX: Double = Double.MAX_VALUE,
    unit: String = "",
    height: Dp = 230.dp,
) {
    val ink = pal.ink; val ink3 = pal.ink3; val line = pal.line; val accent = pal.accent; val soft = pal.accentSoft
    val warn = pal.warn; val danger = pal.danger; val surface = pal.surface
    val full = max(1.0, xMax - xMin)
    var v0 by remember(xMin, xMax) { mutableStateOf(xMin) }
    var v1 by remember(xMin, xMax) { mutableStateOf(xMax) }
    var sel by remember(points) { mutableStateOf<ZPoint?>(null) }
    var selMarker by remember(markers) { mutableStateOf<ZMarker?>(null) }
    val minSpan = min(full, max(30.0, full / 200))

    fun setWindow(a: Double, b: Double) {
        var s = (b - a).coerceIn(minSpan, full)
        var lo = a; if (b - a != s) lo = (a + b) / 2 - s / 2
        lo = lo.coerceIn(xMin, xMax - s); v0 = lo; v1 = lo + s
    }

    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().height(height)
                .semantics { contentDescription = description }
                .pointerInput(xMin, xMax) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val padL = 38.dp.toPx(); val w = size.width - padL - 8.dp.toPx()
                        val span = v1 - v0
                        val cx = v0 + ((centroid.x - padL) / w).coerceIn(0f, 1f) * span
                        val ns = (span / zoom).coerceIn(minSpan, full)
                        val shift = -pan.x / w * ns
                        val a = cx - (cx - v0) * ns / span + shift
                        setWindow(a, a + ns)
                    }
                }
                .pointerInput(points, markers) {
                    detectTapGestures { o ->
                        val padL = 38.dp.toPx(); val w = size.width - padL - 8.dp.toPx()
                        val x = v0 + ((o.x - padL) / w).coerceIn(0f, 1f) * (v1 - v0)
                        val tol = (v1 - v0) * 0.03
                        selMarker = markers.filter { abs(it.x - x) <= tol }.minByOrNull { abs(it.x - x) }
                        sel = if (selMarker != null) null else (points + extra).filter { it.x in v0..v1 }.minByOrNull { abs(it.x - x) }
                    }
                },
        ) {
            val padL = 38.dp.toPx(); val padR = 8.dp.toPx(); val padT = 18.dp.toPx(); val padB = 22.dp.toPx()
            val w = size.width - padL - padR; val h = size.height - padT - padB
            val vis = (points + extra).filter { it.x in v0..v1 }
            if (vis.isEmpty()) { drawLabel("Brak danych w tym fragmencie", padL + w / 2, padT + h / 2, 12.sp.toPx(), ink3, Paint.Align.CENTER); return@Canvas }
            var yLo = vis.minOf { it.lo }; var yHi = vis.maxOf { it.hi }
            band?.let { (a, b) -> if (b - yHi < (yHi - yLo) * 0.6) yHi = max(yHi, b); if (yLo - a < (yHi - yLo) * 0.6) yLo = min(yLo, a) }
            val padY = max(1.0, (yHi - yLo) * 0.08); yLo -= padY; yHi += padY
            val step = niceStep((yHi - yLo) / 4)
            yLo = floor(yLo / step) * step; yHi = ceil(yHi / step) * step
            fun px(x: Double) = (padL + (x - v0) / (v1 - v0) * w).toFloat()
            fun py(y: Double) = (padT + (yHi - y) / (yHi - yLo) * h).toFloat()
            // pasmo typowego zakresu
            band?.let { (a, b) ->
                val t = py(min(b, yHi)); val bt = py(max(a, yLo))
                if (bt > t) drawRect(soft.copy(alpha = .55f), Offset(padL, t), Size(w, bt - t))
            }
            // siatka i oś pionowa
            var y = yLo
            while (y <= yHi + step / 1000) {
                val yy = py(y)
                drawLine(line.copy(alpha = .5f), Offset(padL, yy), Offset(padL + w, yy), strokeWidth = 1f)
                drawLabel(fmtNum(y), padL - 5.dp.toPx(), yy + 4.dp.toPx(), 10.sp.toPx(), ink3, Paint.Align.RIGHT)
                y += step
            }
            // oś pozioma: 4 podpisy
            for (i in 0..3) {
                val x = v0 + (v1 - v0) * i / 3
                drawLabel(xLabel(x), px(x), size.height - 6.dp.toPx(), 10.sp.toPx(), ink3, if (i == 0) Paint.Align.LEFT else if (i == 3) Paint.Align.RIGHT else Paint.Align.CENTER)
            }
            // zdarzenia: linie pionowe (ciśnienie bursztynowe, dawki szare)
            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
            markers.filter { it.x in v0..v1 }.forEach { m ->
                val c = if (m.kind == 0) warn else ink3
                drawLine(c.copy(alpha = .8f), Offset(px(m.x), padT), Offset(px(m.x), padT + h), strokeWidth = 1.2.dp.toPx(), pathEffect = dash)
                drawCircle(c, 3.5.dp.toPx(), Offset(px(m.x), padT - 6.dp.toPx()))
            }
            // zakres min–max i linia główna (urywana w przerwach)
            val pts = points.filter { it.x >= v0 - gapX && it.x <= v1 + gapX }.sortedBy { it.x }
            val barW = max(1.5.dp.toPx(), min(6.dp.toPx(), (w / max(1, vis.size) * 0.5f)))
            pts.forEach { p -> if (p.hi > p.lo) drawLine(accent.copy(alpha = .28f), Offset(px(p.x), py(p.hi)), Offset(px(p.x), py(p.lo)), strokeWidth = barW, cap = StrokeCap.Round) }
            fun polyline(l: List<ZPoint>, c: Color, width: Float) {
                var path: Path? = null; var prev: ZPoint? = null
                l.forEach { p ->
                    if (prev == null || p.x - prev!!.x > gapX) { path?.let { drawPath(it, c, style = Stroke(width, cap = StrokeCap.Round)) }; path = Path().apply { moveTo(px(p.x), py(p.mid)) } }
                    else path!!.lineTo(px(p.x), py(p.mid))
                    prev = p
                }
                path?.let { drawPath(it, c, style = Stroke(width, cap = StrokeCap.Round)) }
                if (l.size <= 60) l.forEach { p -> drawCircle(c, 2.6.dp.toPx(), Offset(px(p.x), py(p.mid))) }
            }
            polyline(pts, accent, 2.dp.toPx())
            if (extra.isNotEmpty()) polyline(extra.filter { it.x >= v0 - gapX && it.x <= v1 + gapX }.sortedBy { it.x }, danger.copy(alpha = .85f), 1.6.dp.toPx())
            // wybrany punkt lub zdarzenie: linia i podpis
            val tip: Pair<Float, String>? = selMarker?.let { px(it.x) to (if (it.kind == 0) "Ciśnienie " else "Lek: ") + it.label + " · " + xLabel(it.x) }
                ?: sel?.let { px(it.x) to it.label }
            tip?.let { (tx, text) ->
                drawLine(ink.copy(alpha = .6f), Offset(tx, padT), Offset(tx, padT + h), strokeWidth = 1.dp.toPx())
                val ts = 11.sp.toPx()
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = ts; typeface = Typeface.DEFAULT_BOLD }
                val tw = p.measureText(text) + 12.dp.toPx()
                val bx = (tx - tw / 2).coerceIn(padL, padL + w - tw)
                drawRoundRect(surface, Offset(bx, 0f), Size(tw, ts + 8.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
                drawRoundRect(line, Offset(bx, 0f), Size(tw, ts + 8.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()), style = Stroke(1.dp.toPx()))
                drawLabel(text, bx + tw / 2, ts + 2.dp.toPx(), ts, ink, Paint.Align.CENTER, bold = true)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LekiButton("−", { val c = (v0 + v1) / 2; val s = (v1 - v0) * 1.6; setWindow(c - s / 2, c + s / 2) }, small = true)
            LekiButton("+", { val c = (v0 + v1) / 2; val s = (v1 - v0) / 1.6; setWindow(c - s / 2, c + s / 2) }, small = true)
            LekiButton("Całość", { v0 = xMin; v1 = xMax; sel = null; selMarker = null }, small = true, tonal = true)
            Text(
                listOfNotNull("linia: średnia$unit", "jasne kreski: zakres", extraName.takeIf { extra.isNotEmpty() }?.let { "czerwona: $it" }).joinToString(" · "),
                style = TextStyle(fontSize = 11.sp, color = pal.ink3), modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun niceStep(raw: Double): Double {
    if (raw <= 0) return 1.0
    val mag = 10.0.pow(floor(log10(raw)))
    return listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * mag }.first { it >= raw - 1e-12 }
}

private fun fmtNum(v: Double): String = if (abs(v - Math.round(v)) < 1e-6) Math.round(v).toString() else "%.1f".format(v).replace('.', ',')

private fun DrawScope.drawLabel(t: String, x: Float, y: Float, size: Float, color: Color, align: Paint.Align, bold: Boolean = false) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = color.toArgb(); p.textSize = size; p.textAlign = align
    p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    drawContext.canvas.nativeCanvas.drawText(t, x, y, p)
}
