package pl.asystent.leki.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Mały wykres trendu przy parametrze badania (ostatnie wyniki). */
@Composable
fun Sparkline(values: List<Double>, out: Boolean, modifier: Modifier = Modifier.width(56.dp).height(22.dp)) {
    val stroke = pal.ink3; val dot = if (out) pal.warn else pal.accent
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val pts = values.takeLast(8)
        val mn = pts.min(); val mx = pts.max()
        val pd = 3.dp.toPx()
        fun x(i: Int) = pd + i * (size.width - 2 * pd) / (pts.size - 1)
        fun y(v: Double) = if (mx == mn) size.height / 2 else (pd + (mx - v) / (mx - mn) * (size.height - 2 * pd)).toFloat()
        val path = Path().apply { moveTo(x(0), y(pts[0])); for (i in 1 until pts.size) lineTo(x(i), y(pts[i])) }
        drawPath(path, stroke, style = Stroke(width = 1.6.dp.toPx()))
        drawCircle(dot, 2.6.dp.toPx(), Offset(x(pts.size - 1), y(pts.last())))
    }
}
