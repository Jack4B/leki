package pl.asystent.leki.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Telefon poziomo albo szeroki ekran: kobaltowe pole dostaje osobną kolumnę po lewej, a reszta przewija się po prawej. */
val heroBeside: Boolean @Composable get() = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp && it.screenWidthDp >= 600 } || LocalRailPadding.current > 0.dp

/**
 * Kobaltowe pole z wykresem (etap 3, wariant A): duża wartość z podpisem, zdanie, przyciski krzywa/słupki i pełny ekran, wykres i szklany wybór
 * zakresu na dolnej krawędzi. Bez danych ([spec] = null) zamiast wykresu jest [empty]. [below] = kolor pod polem (tło ekranu), [top] = miejsce
 * na ostrzeżenie nad wartością.
 */
@Composable
fun ChartHero(
    value: String, caption: String, spec: ChartSpec?, view: ChartView?, empty: String, ranges: ChartRanges?, bars: Boolean, onBars: (Boolean) -> Unit,
    modifier: Modifier = Modifier, below: Color = pal.bg, chartHeight: Dp = 272.dp, top: @Composable () -> Unit = {},
) {
    var big by rememberSaveable { mutableStateOf(false) }
    val haze = rememberHazeState()
    val fs = LocalDensity.current.fontScale
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.hazeSource(haze)) {
            Column(Modifier.fillMaxWidth().background(pal.hero).padding(top = 4.dp, bottom = if (ranges != null) 38.dp else 16.dp)) {
                top()
                if (value.isNotEmpty() || spec != null) Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FitText(value, TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.heroInk), Modifier.weight(1f), minSp = 22f, wrap = false)
                    if (spec != null) {
                        HeroIcon(if (bars) Ph.ChartLine else Ph.ChartBar, if (bars) "Pokaż krzywą" else "Pokaż słupki") { onBars(!bars) }
                        HeroIcon(Ph.ArrowsOut, "Wykres na pełnym ekranie") { big = true }
                    }
                }
                Column(Modifier.padding(horizontal = 20.dp)) {
                    val style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = pal.heroInk2)
                    if (value.isNotEmpty()) Text(caption, style = style.copy(fontWeight = FontWeight.Medium, color = pal.heroInk))
                    val line = if (spec != null) spec.sentence else empty
                    if (line.isNotEmpty()) Text(line, Modifier.padding(bottom = if (spec == null) 10.dp else 0.dp), style = style)
                }
                if (spec != null && view != null) ZoomChart(spec, bars, view, Modifier.padding(top = 6.dp).height(chartHeight + 60.dp * (fs - 1f).coerceAtLeast(0f)))
            }
            if (ranges != null) Spacer(Modifier.fillMaxWidth().height(28.dp).background(below))
        }
        if (ranges != null) GlassRanges(ranges, haze, Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp))
    }
    if (big && spec != null && view != null) ChartFullScreen(spec, view, bars, onBars, onClose = { big = false }, ranges = ranges)
}

/** Pozycja legendy pod wykresem: znak narysowany tak jak na wykresie (ozdobny dla czytnika ekranu) i podpis. */
@Composable
fun LegendMark(label: String, wide: Boolean = false, draw: DrawScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(if (wide) 22.dp else 14.dp, 14.dp).clearAndSetSemantics { }, onDraw = draw)
        Text(label, style = TextStyle(fontSize = 13.sp, color = pal.ink2))
    }
}

@Composable
fun LegendRing(label: String, color: Color) = LegendMark(label) { drawCircle(color, 4.6.dp.toPx(), center, style = Stroke(2.4.dp.toPx())) }

@Composable
fun LegendDiamond(label: String, color: Color) = LegendMark(label) { drawDiamond(center.x, center.y, 5.2.dp.toPx(), color) }

@Composable
fun LegendText(text: String) = Text(text, style = TextStyle(fontSize = 13.sp, color = pal.ink2))

/** Karta z dwiema lub trzema liczbami obok siebie (np. rano, wieczorem, podwyższone); przy dużej czcionce jedna pod drugą. */
@Composable
fun NumbersCard(items: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    LekiCard(modifier) {
        if (tightWidth && items.size > 2) Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { (v, l) ->
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Text(l, Modifier.weight(1f), style = TextStyle(fontSize = 13.5.sp, color = pal.ink2))
                    Text(v, style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink))
                }
            }
        } else Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { (v, l) ->
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    FitText(v, TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink), minSp = 13f, wrap = false)
                    FitText(l, TextStyle(fontSize = 13.sp, color = pal.ink2), minSp = 9f, wrap = false)
                }
            }
        }
    }
}
