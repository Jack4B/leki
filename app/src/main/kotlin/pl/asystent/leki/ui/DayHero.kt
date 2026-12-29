package pl.asystent.leki.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import pl.asystent.leki.core.ArcNode
import pl.asystent.leki.core.ArcState
import pl.asystent.leki.core.DayArc
import pl.asystent.leki.core.Pl
import pl.asystent.leki.core.jsDow
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Szklana pigułka na dolnej krawędzi łuku: „Do załatwienia” albo powrót do dzisiejszego dnia. */
class HeroPill(val title: String, val detail: String, val action: String, val warn: Boolean, val onClick: () -> Unit)

/**
 * Górna część ekranu Leki (etap 2b, wariant A): data ze strzałkami i kalendarzem, łuk dnia ([DayArc]) ze słońcem albo księżycem w bieżącej godzinie
 * i liczba wziętych dawek. Przesunięcie w bok zmienia dzień (to samo robią strzałki). Stan pory widać kształtem, nie tylko kolorem.
 */
@Composable
fun DayHero(arc: DayArc, sel: LocalDate, today: LocalDate, night: Boolean, onSelect: (LocalDate) -> Unit, onAdd: () -> Unit, pill: HeroPill?, modifier: Modifier = Modifier, below: Color = pal.bg) {
    val tight = tightWidth
    val haze = rememberHazeState()
    val current by rememberUpdatedState(sel)
    val select by rememberUpdatedState(onSelect)
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.hazeSource(haze)) {
            Column(
                Modifier.fillMaxWidth().background(pal.hero).pointerInput(Unit) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onDragEnd = { if (abs(dx) > 64.dp.toPx()) select(current.plusDays(if (dx < 0) 1 else -1)) },
                    ) { change, d -> change.consume(); dx += d }
                }.padding(top = 6.dp, bottom = if (pill != null) 50.dp else 16.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        FitText(Pl.dowFull[sel.jsDow].replaceFirstChar { it.uppercase() }, TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, color = pal.heroInk), minSp = 14f, wrap = false)
                        val rel = when (sel) { today -> ", dziś"; today.minusDays(1) -> ", wczoraj"; today.plusDays(1) -> ", jutro"; else -> "" }
                        FitText("${sel.dayOfMonth} ${Pl.months[sel.monthValue - 1]}$rel", TextStyle(fontSize = 14.sp, color = pal.heroInk2), minSp = 10f, wrap = false)
                    }
                    HeroIcon(Ph.CaretLeft, "Poprzedni dzień") { onSelect(sel.minusDays(1)) }
                    HeroIcon(Ph.CaretRight, "Następny dzień") { onSelect(sel.plusDays(1)) }
                    DatePickerButton(sel, onSelect) { open -> HeroIcon(Ph.CalendarBlank, "Wybierz datę", onClick = open) }
                    // na wąskim ekranie data jest ważniejsza; „Dodaj lek” jest też pod osią czasu
                    if (!tight) HeroIcon(Ph.Plus, "Dodaj lek", onClick = onAdd)
                }
                ArcPicture(arc, night)
            }
            if (pill != null) Spacer(Modifier.fillMaxWidth().height(30.dp).background(below))
        }
        if (pill != null) Row(
            Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 60.dp)
                .glass(haze, GlassPill, pal.glass.copy(alpha = pal.glass.alpha + 0.08f)).clickable(role = Role.Button, onClick = pill.onClick).padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // bursztynowy tekst na szkle ma za mały kontrast, więc ostrzega ikona, a tekst zostaje ciemny
            if (pill.warn && !tight) PhIcon(Ph.Warning, size = 20.dp, tint = if (glassInk2 == pal.ink) pal.ink else pal.warn)
            Column(Modifier.weight(1f)) {
                Text(pill.title, style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = pal.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pill.detail, style = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = if (pill.warn) FontWeight.SemiBold else FontWeight.Normal, color = if (pill.warn) pal.ink else glassInk2), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.heightIn(min = 44.dp).clip(GlassPill).background(pal.accent).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(pill.action, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.accentInk), maxLines = 1)
            }
        }
    }
}

@Composable
internal fun HeroIcon(icon: ImageVector, description: String, modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val a = if (enabled) 1f else 0.45f
    Box(
        modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp).clip(CircleShape).background(if (selected) pal.heroInk else pal.heroInk.copy(alpha = 0.14f * a)).border(1.dp, pal.heroInk.copy(alpha = 0.28f * a), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = description; if (selected) stateDescription = "Otwarte" },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(20.dp), tint = if (selected) (if (pal.dark) pal.bg else pal.hero) else pal.heroInk.copy(alpha = a)) }
}

private val SUN = Color(0xFFFFD27A)

/** Czas trwania w zdaniu pod licznikiem nie może się rozdzielić między wiersze („4 godz. 50” i „min”). */
private val DURATION = Regex("""\d+ (godz\.( \d+ min)?|min)""")

@Composable
private fun ArcPicture(arc: DayArc, night: Boolean) {
    val p = pal
    val motion = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val fill by animateFloatAsState(arc.fill.toFloat(), motion, label = "łuk")
    val moon = remember { Path() }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val w: Dp = min(maxWidth, 420.dp)
        val rx = w / 2 - 36.dp
        // przy dużej czcionce łuk jest wyższy, żeby słońce nie weszło na licznik
        val fs = LocalDensity.current.fontScale
        val ry = max(rx * 0.74f, 76.dp * fs + if (fs > 1.15f) 42.dp else 20.dp)
        val top = 26.dp
        Box(Modifier.width(w).height(top + ry + 8.dp)) {
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Łuk dnia. " + arc.description }) {
                val c = Offset(size.width / 2, (top + ry).toPx())
                val a = rx.toPx(); val b = ry.toPx()
                fun at(pos: Float): Offset { val t = PI * (1 - pos); return Offset(c.x + a * cos(t).toFloat(), c.y - b * sin(t).toFloat()) }
                val box = Rect(c.x - a, c.y - b, c.x + a, c.y + b)
                drawArc(p.heroLine.copy(alpha = 0.32f), 180f, 180f, false, box.topLeft, box.size, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                // kąt elipsy z położenia: drawArc liczy kąt „po okręgu”, tak samo jak at()
                if (fill > 0.002f) drawArc(p.heroLine, 180f, 180f * fill, false, box.topLeft, box.size, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                if (arc.now != null) {
                    val o = at(fill)
                    if (night) {
                        val r = 13.dp.toPx()
                        moon.reset(); moon.addOval(Rect(o, r))
                        val cut = Path().apply { addOval(Rect(Offset(o.x + r * 0.55f, o.y - r * 0.35f), r * 0.86f)) }
                        drawCircle(p.hero, r * 1.35f, o)
                        drawPath(Path().apply { op(moon, cut, PathOperation.Difference) }, p.heroInk)
                    } else {
                        drawCircle(SUN.copy(alpha = 0.35f), 21.dp.toPx(), o)
                        drawCircle(SUN, 14.dp.toPx(), o)
                    }
                }
                arc.nodes.forEach { n -> node(n, at(n.pos.toFloat()), p) }
            }
            Column(Modifier.align(Alignment.BottomCenter).width(rx * 1.5f).padding(bottom = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (arc.total > 0) FitText("${arc.taken} z ${arc.total}", TextStyle(fontSize = 33.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = p.heroInk), textAlign = TextAlign.Center, minSp = 20f, wrap = false)
                Text(arc.status.replace(DURATION) { it.value.replace(' ', '\u00A0') }, style = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = if (arc.warn) FontWeight.SemiBold else FontWeight.Normal, color = if (arc.warn) p.heroWarn else p.heroInk2), textAlign = TextAlign.Center, maxLines = 3)
            }
        }
    }
}

/** Pora na łuku: haczyk (komplet), kreska (pominięte), wykrzyknik (spóźnione, bez odhaczenia), większy pierścień (następna), mały pierścień (później). */
private fun DrawScope.node(n: ArcNode, o: Offset, p: Palette) {
    val line = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun u(v: Float) = v.dp.toPx()
    when (n.state) {
        ArcState.Done, ArcState.Skipped -> {
            drawCircle(p.hero, u(14f), o); drawCircle(p.heroLine, u(12f), o)
            if (n.state == ArcState.Done) drawPath(Path().apply { moveTo(o.x - u(5f), o.y + u(0.3f)); relativeLineTo(u(3.5f), u(3.5f)); relativeLineTo(u(6.6f), -u(7f)) }, p.hero, style = line)
            else drawLine(p.hero, Offset(o.x - u(4.5f), o.y), Offset(o.x + u(4.5f), o.y), u(2.4f), StrokeCap.Round)
        }
        ArcState.Late, ArcState.Missed -> {
            drawCircle(p.hero, u(14f), o); drawCircle(p.heroWarn, u(12f), o)
            drawLine(p.hero, Offset(o.x, o.y - u(5.5f)), Offset(o.x, o.y + u(1f)), u(2.6f), StrokeCap.Round)
            drawCircle(p.hero, u(1.6f), Offset(o.x, o.y + u(5.3f)))
        }
        ArcState.Next -> { drawCircle(p.hero, u(12f), o); drawCircle(p.heroLine, u(9.5f), o, style = Stroke(u(3.4f))) }
        ArcState.Open -> { drawCircle(p.hero, u(9.5f), o); drawCircle(p.heroLine, u(7f), o, style = Stroke(u(2.4f))) }
    }
}
