package pl.asystent.leki.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.unit.Dp
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import pl.asystent.leki.core.ArcNode
import pl.asystent.leki.core.ArcState
import pl.asystent.leki.core.DayArc
import pl.asystent.leki.core.Settings
import pl.asystent.leki.core.Accent
import pl.asystent.leki.core.ThemeMode
import pl.asystent.leki.core.Widgets
import pl.asystent.leki.ui.Palette
import pl.asystent.leki.ui.dynamicColorAvailable
import pl.asystent.leki.ui.paletteFrom
import pl.asystent.leki.ui.paletteOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Kolory widżetu w obu motywach: system sam przełącza je razem z trybem ciemnym (chyba że w aplikacji wybrano na stałe jasny albo ciemny). */
class WidgetColors(day: Palette, night: Palette) {
    val bg = ColorProvider(day.hero, night.hero)
    val ink = ColorProvider(day.heroInk, night.heroInk)
    val ink2 = ColorProvider(day.heroInk2, night.heroInk2)
    val line = ColorProvider(day.heroLine, night.heroLine)
    val warn = ColorProvider(day.heroWarn, night.heroWarn)
    val button = ColorProvider(day.heroInk, night.accent)
    val buttonInk = ColorProvider(day.hero, night.accentInk)

    companion object {
        fun of(ctx: Context, s: Settings?): WidgetColors {
            val dyn = s?.dynamicColor == true && dynamicColorAvailable
            val accent = s?.accent ?: Accent.Kobalt
            val light = if (dyn) paletteFrom(dynamicLightColorScheme(ctx), false) else paletteOf(accent, false)
            val dark = if (dyn) paletteFrom(dynamicDarkColorScheme(ctx), true) else paletteOf(accent, true)
            return when (s?.theme) { ThemeMode.Light -> WidgetColors(light, light); ThemeMode.Dark -> WidgetColors(dark, dark); else -> WidgetColors(light, dark) }
        }
    }
}

/** Obrazki widżetów. Są białe z przezroczystością, a kolor nadaje widżet: dzięki temu ten sam obrazek działa w jasnym i ciemnym motywie. */
object WidgetArt {
    /** Łuk dnia w dwóch warstwach: linia z porami oraz (gdy jest) wyróżniona pora w kolorze ostrzegawczym. */
    class Arc(val line: Bitmap, val mark: Bitmap?)

    private fun bitmap(ctx: Context, w: Dp, h: Dp): Pair<Bitmap, Float> {
        val d = ctx.resources.displayMetrics.density
        // ograniczenie szerokości: rozmiar podany przez ekran główny bywa zawyżony, a obrazki widżetu mają limit pamięci
        val k = min(d, 1400f / w.value)
        return Bitmap.createBitmap((w.value * k).toInt().coerceAtLeast(1), (h.value * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888) to k
    }

    private fun stroke(width: Float, alpha: Int = 255) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = Color.WHITE; this.alpha = alpha
    }
    private fun fill() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private fun clear() = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }

    fun arc(ctx: Context, arc: DayArc, focusId: String?, w: Dp, h: Dp, pad: Float, r: Float): Arc {
        val (line, k) = bitmap(ctx, w, h)
        val c = Canvas(line)
        val cx = line.width / 2f; val cy = line.height - (r + 5) * k
        val rx = cx - pad * k; val ry = (line.height - (2 * r + 10) * k).coerceAtLeast(1f)
        val box = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
        c.drawArc(box, 180f, 180f, false, stroke(4 * k, 80))
        if (arc.fill > 0.002) c.drawArc(box, 180f, (180 * arc.fill).toFloat(), false, stroke(4 * k))
        fun x(n: ArcNode) = cx + rx * cos(PI * (1 - n.pos)).toFloat()
        fun y(n: ArcNode) = cy - ry * sin(PI * (1 - n.pos)).toFloat()
        val focus = arc.nodes.filter { it.slotId == focusId || it.state == ArcState.Late }
        (arc.nodes - focus.toSet()).forEach { n ->
            val x = x(n); val y = y(n)
            when (n.state) {
                ArcState.Done, ArcState.Skipped -> {
                    c.drawCircle(x, y, (r + 1.8f) * k, clear()); c.drawCircle(x, y, r * k, fill())
                    val cut = stroke(2.2f * k).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
                    if (n.state == ArcState.Done) c.drawPath(Path().apply { moveTo(x - r * 0.44f * k, y + 0.3f * k); rLineTo(r * 0.32f * k, r * 0.34f * k); rLineTo(r * 0.56f * k, -r * 0.64f * k) }, cut)
                    else c.drawLine(x - r * 0.4f * k, y, x + r * 0.4f * k, y, cut)
                }
                else -> { c.drawCircle(x, y, (r + 0.4f) * k, clear()); c.drawCircle(x, y, (r - 1.5f) * k, stroke(2.4f * k)) }
            }
        }
        if (focus.isEmpty()) return Arc(line, null)
        val mark = Bitmap.createBitmap(line.width, line.height, Bitmap.Config.ARGB_8888); val m = Canvas(mark)
        focus.forEach { n ->
            val x = x(n); val y = y(n)
            c.drawCircle(x, y, (r + 2.8f) * k, clear())
            m.drawCircle(x, y, (r + 1) * k, fill())
            // spóźniona pora ma wykrzyknik, bieżąca kropkę: stan widać też bez koloru
            if (n.state == ArcState.Late) {
                m.drawLine(x, y - r * 0.5f * k, x, y + r * 0.05f * k, stroke(2.4f * k).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
                m.drawCircle(x, y + r * 0.5f * k, 1.4f * k, clear())
            } else m.drawCircle(x, y, r * 0.36f * k, clear())
        }
        return Arc(line, mark)
    }

    /** Linie ostatnich pomiarów: skurczowe (pełna, z punktem na końcu) i rozkurczowe (jaśniejsza). */
    fun spark(ctx: Context, sys: List<Double>, dia: List<Double>, w: Dp, h: Dp): Bitmap {
        val (b, k) = bitmap(ctx, w, h); val c = Canvas(b); val pad = 6 * k; val all = sys + dia
        fun draw(v: List<Double>, alpha: Int) {
            val p = Widgets.spark(v, all).map { (x, y) -> (pad + x * (b.width - 2 * pad)) to (pad + y * (b.height - 2 * pad)) }
            if (p.isEmpty()) return
            val path = Path().apply { p.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) } }
            if (p.size > 1) c.drawPath(path, stroke(2.2f * k, alpha))
            val (x, y) = p.last()
            c.drawCircle(x, y, 4.6f * k, clear()); c.drawCircle(x, y, 3.4f * k, stroke(2 * k, alpha))
        }
        draw(dia, 140); draw(sys, 255)
        return b
    }
}
