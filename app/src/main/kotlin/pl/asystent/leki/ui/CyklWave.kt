package pl.asystent.leki.ui

import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import pl.asystent.leki.core.ChartTip
import pl.asystent.leki.core.CyCurveDay
import pl.asystent.leki.core.CyLevel
import pl.asystent.leki.core.CyText
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin

/** Kolory okresu i szczytu okna. Na kobaltowym polu jaśniejsze, w kalendarzu pełne tło z czytelnym tekstem (kontrast ≥ 4,5:1 w obu motywach). */
internal object CyColors {
    val heroRose = Color(0xFFFFB3AB)
    val peak: Color @Composable get() = if (pal.dark) Color(0xFFF5BC62) else Color(0xFFFFDF9E)
    val peakInk: Color @Composable get() = if (pal.dark) Color(0xFF2B1A00) else Color(0xFF3D2700)
    val rose: Color @Composable get() = pal.danger
    val roseInk: Color @Composable get() = if (pal.dark) Color(0xFF3B0907) else Color.White
}

/**
 * Wybór jednego z [n] pól wykresu palcem (dotknięcie albo prowadzenie w poziomie; pionowo przewija się ekran) i czynności dla czytnika ekranu.
 * Pola mają równą szerokość między [start] i [end].
 */
@Composable
internal fun Modifier.pickAlong(n: Int, sel: Int, start: Dp, end: Dp, label: String, tip: ChartTip?, onSel: (Int) -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(sel); val pick by rememberUpdatedState(onSel)
    fun go(i: Int): Boolean { val k = i.coerceIn(0, n - 1); if (k == current) return false; haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick); pick(k); return true }
    return semantics {
        contentDescription = label
        tip?.let { stateDescription = it.spoken }
        customActions = listOf(CustomAccessibilityAction("Następny") { go(current + 1) }, CustomAccessibilityAction("Poprzedni") { go(current - 1) })
    }.pointerInput(n, start, end) {
        fun at(x: Float) = ((x - start.toPx()) / (size.width - start.toPx() - end.toPx()) * n).toInt()
        detectTapGestures { go(at(it.x)) }
    }.pointerInput(n, start, end) {
        fun at(x: Float) = ((x - start.toPx()) / (size.width - start.toPx() - end.toPx()) * n).toInt()
        detectHorizontalDragGestures(onDragStart = { go(at(it.x)) }) { c, _ -> c.consume(); go(at(c.position.x)) }
    }
}

internal fun DrawScope.star(c: Offset, r: Float, color: Color) = drawPath(Path().apply {
    for (i in 0 until 10) { val q = Math.PI * i / 5 - Math.PI / 2; val d = if (i % 2 == 0) r else r * 0.45f; val x = c.x + d * cos(q).toFloat(); val y = c.y + d * sin(q).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) }
    close()
}, color)

/** Kolejne dni spełniające warunek jako zakresy indeksów. */
internal fun <T> List<T>.spans(on: (T) -> Boolean): List<IntRange> {
    val out = ArrayList<IntRange>(); var from = -1
    forEachIndexed { i, x -> if (on(x)) { if (from < 0) from = i } else if (from >= 0) { out += from until i; from = -1 } }
    if (from >= 0) out += from..lastIndex
    return out
}

/** Krzywa szansy poczęcia w bieżącym cyklu: celownik z dymkiem, pasek okresu i okna pod krzywą, oś z datami. Znaki paska różnią się też kształtem. */
@Composable
internal fun CyWave(days: List<CyCurveDay>, today: LocalDate, sel: Int, modifier: Modifier = Modifier, onSel: (Int) -> Unit) {
    if (days.isEmpty()) return
    val fs = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val tipH = 88.dp * fs; val plotH = if (heroBeside) 66.dp else 112.dp; val axisH = 22.dp * fs; val pad = 22.dp
    val haze = rememberHazeState()
    val hero = pal.hero; val ink = pal.heroInk; val ink2 = pal.heroInk2; val line = pal.heroLine; val amber = pal.heroWarn
    val tip = days[sel].tip
    val x by animateFloatAsState(sel.toFloat(), MaterialTheme.motionScheme.fastEffectsSpec(), label = "celownik")
    val scale = remember(days) { maxOf(0.5, days.maxOf { it.chance }) }
    Box(modifier.fillMaxWidth().height(tipH + plotH + 24.dp + axisH)) {
        Canvas(Modifier.matchParentSize().hazeSource(haze).pickAlong(days.size, sel, pad, pad, "Względna szansa poczęcia w kolejnych dniach cyklu", tip, onSel)) {
            drawRect(hero)
            val left = pad.toPx(); val step = (size.width - 2 * left) / days.size
            fun px(i: Float) = left + (i + 0.5f) * step
            val top = tipH.toPx() + 8.dp.toPx(); val base = tipH.toPx() + plotH.toPx()
            fun py(v: Double) = base - (v / scale).toFloat() * (base - top)
            val xs = FloatArray(days.size) { px(it.toFloat()) }; val ys = FloatArray(days.size) { py(days[it].chance) }
            val curve = Path().apply { smooth(xs, ys, reverse = false, start = true) }
            val under = Path().apply { smooth(xs, ys, reverse = false, start = true); lineTo(xs.last(), base); lineTo(xs.first(), base); close() }
            fun fade(c: Color, a: Float, b: Float) = Brush.verticalGradient(listOf(c.copy(alpha = a), c.copy(alpha = b)), top, base)
            drawPath(under, fade(line, 0.34f, 0.03f))
            val high = days.spans { it.info.level == CyLevel.High && !it.info.bleed }
            high.forEach { r -> clipRect(px(r.first - 0.5f), 0f, px(r.last + 0.5f), base) { drawPath(under, fade(amber, 0.78f, 0.14f)) } }
            drawPath(curve, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

            // pasek: pełny różowy = okres, przerywany = prognoza okresu, pełny bursztynowy = szczyt okna, obwódka = okno możliwe, gwiazdka = owulacja
            val y = base + 10.dp.toPx(); val h = 12.dp.toPx(); val g = 1.dp.toPx()
            fun bar(r: IntRange, c: Color, style: Stroke? = null) {
                val o = if (style != null) style.width / 2 else 0f
                val a = px(r.first - 0.5f) + g + o; val w = (px(r.last + 0.5f) - g - o - a).coerceAtLeast(2f)
                val q = Offset(a, y + o); val s = Size(w, h - 2 * o); val k = CornerRadius((h - 2 * o) / 2)
                if (style != null) drawRoundRect(c, q, s, k, style = style) else drawRoundRect(c, q, s, k)
            }
            bar(days.indices, line.copy(alpha = 0.2f))
            days.spans { it.info.bleed }.forEach { bar(it, CyColors.heroRose) }
            days.spans { it.info.predBleed }.forEach { bar(it, CyColors.heroRose, Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))) }
            days.spans { it.info.level != CyLevel.Low && !it.info.bleed && !it.info.predBleed }.forEach { bar(it, amber, Stroke(2.dp.toPx())) }
            high.forEach { bar(it, amber) }
            days.forEachIndexed { i, d -> if (d.info.ovulation) star(Offset(px(i.toFloat()), y + h / 2), 5.4.dp.toPx(), if (d.info.level == CyLevel.High) (if (hero == Color.White) ink else hero) else ink) }

            // oś: „dziś” zawsze, daty co tydzień (rzadziej przy długim cyklu), bez nakładania
            val small = 12.sp.toPx(); val ay = size.height - 7.dp.toPx() * fs
            val ti = days.indexOfFirst { it.date == today }
            val every = generateSequence(7) { it * 2 }.first { it * step >= 50.dp.toPx() * fs }
            fun place(t: String, i: Int): Pair<Float, Float> { val w = textWidth(t, small, i == ti); val c = px(i.toFloat()).coerceIn(w / 2 + 12.dp.toPx(), size.width - w / 2 - 12.dp.toPx()); return c to w }
            val now = if (ti >= 0) place("dziś", ti) else null
            now?.let { drawLabel("dziś", it.first, ay, small, ink, Paint.Align.CENTER, bold = true) }
            for (i in days.indices step every) {
                val t = CyText.dmShort(days[i].date); val (c, w) = place(t, i)
                if (now == null || kotlin.math.abs(c - now.first) > (w + now.second) / 2 + 8.dp.toPx()) drawLabel(t, c, ay, small, ink2, Paint.Align.CENTER)
            }
            // celownik na krzywej, także między dniami w trakcie ruchu
            val i0 = x.toInt().coerceIn(0, days.lastIndex); val i1 = (i0 + 1).coerceAtMost(days.lastIndex); val f = (x - i0).coerceIn(0f, 1f)
            val cx = px(x); val cy = ys[i0] + (ys[i1] - ys[i0]) * f
            drawLine(line.copy(alpha = 0.85f), Offset(cx, tipH.toPx() - 6.dp.toPx()), Offset(cx, y + h + 3.dp.toPx()), 1.5.dp.toPx())
            drawCircle(ink, 7.5.dp.toPx(), Offset(cx, cy)); drawCircle(hero, 7.5.dp.toPx(), Offset(cx, cy), style = Stroke(3.dp.toPx()))
        }
        TipBubble(tip, (x + 0.5f) / days.size, pad, pad, haze)
    }
}

/** Objaśnienie znaków kalendarza i paska pod krzywą. */
@Composable
internal fun CyLegend(wave: Boolean = false) {
    val rose = CyColors.rose; val peak = CyColors.peak; val warn = pal.warn; val ink = pal.ink
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        fun DrawScope.pill(c: Color, s: Stroke?) { val o = (s?.width ?: 0f) / 2; val q = Offset(o, 2.dp.toPx() + o); val z = Size(size.width - 2 * o, size.height - 4.dp.toPx() - 2 * o); if (s == null) drawRoundRect(c, q, z, CornerRadius(z.height / 2)) else drawRoundRect(c, q, z, CornerRadius(z.height / 2), style = s) }
        LegendMark("okres", wide = true) { pill(rose, null) }
        LegendMark("prognoza okresu", wide = true) { pill(rose, Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))) }
        LegendMark("wysokie ryzyko (szczyt okna)", wide = true) { pill(peak, null) }
        LegendMark("okno płodne możliwe", wide = true) { pill(warn, Stroke(2.dp.toPx())) }
        LegendMark("owulacja (szac.)") { star(center, 6.dp.toPx(), ink) }
        if (!wave) LegendMark("są zapisy") { drawCircle(ink, 2.6.dp.toPx()) }
    }
}
