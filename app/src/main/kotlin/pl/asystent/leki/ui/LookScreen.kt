package pl.asystent.leki.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import pl.asystent.leki.Store
import pl.asystent.leki.core.Accent
import pl.asystent.leki.core.Look
import pl.asystent.leki.core.Settings
import pl.asystent.leki.core.ThemeMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Krótki opis wyglądu na liście ustawień, np. „Systemowy, Śliwka”. */
fun lookSummary(c: Settings): String = "Motyw ${THEMES[c.theme.ordinal].lowercase()}, " + if (c.dynamicColor && dynamicColorAvailable) "kolory z tapety" else "kolor ${c.accent.label}"

private val THEMES = listOf("Systemowy", "Jasny", "Ciemny")

/**
 * Ustawienia → Wygląd (makieta A): podgląd ekranu Leki zmienia się na żywo, pod nim motyw, kolor i szkło. Wygląd jest wspólny dla wszystkich osób.
 * Suwaki podczas przeciągania zmieniają tylko podgląd, a zapis i reszta aplikacji czekają na puszczenie palca.
 */
@Composable
fun LookSection(c: Settings, store: Store) {
    fun set(f: (Settings) -> Settings) = store.updateAll { it.copy(settings = f(it.settings)) }
    val wallpaper = c.dynamicColor && dynamicColorAvailable
    val maxClear = Look.maxClear(pal.dark, wallpaper)
    // klucze: po „Przywróć” i po zmianie motywu suwak wraca do zapisanej wartości
    var clear by remember(c.glassClear, maxClear) { mutableIntStateOf(c.glassClear.coerceAtMost(maxClear)) }
    var blur by remember(c.glassBlur) { mutableIntStateOf(c.glassBlur) }
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        CompositionLocalProvider(LocalGlass provides GlassLook(clear, blur)) { LookPreview(Modifier.align(Alignment.CenterHorizontally)) }
        Column {
            Overline("Motyw")
            SegRow(THEMES, c.theme.ordinal, { i -> set { it.copy(theme = ThemeMode.entries[i]) } })
        }
        Column {
            Overline("Kolor")
            Swatches(c, wallpaper) { f -> set(f) }
        }
        Column {
            Overline("Szkło")
            // rozmycie treści pod szkłem system umożliwia od Androida 12; niżej tło jest prawie kryjące i suwaki nic by nie zmieniały
            if (glassAvailable) LekiCard {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
                    LookSlider("Przezroczystość", clear, 0..maxClear, Look.clearText(clear), { clear = it }) { set { it.copy(glassClear = clear) } }
                    LookSlider("Rozmycie", blur, Look.BLUR_MIN..Look.BLUR_MAX, if (clear == 0) "bez szkła" else Look.blurText(blur), { blur = it }, enabled = clear > 0) { set { it.copy(glassBlur = blur) } }
                }
            } else Hint("Szkło z rozmyciem działa od Androida 12. Na tym telefonie paski i arkusze mają prawie kryjące tło.")
        }
        Hint("Wygląd jest wspólny dla wszystkich osób i widżetów. Ostrzeżenia zostają bursztynowe i czerwone, a raporty i wydruki zawsze są w palecie Kobalt.")
    }
}

@Composable
private fun LookSlider(label: String, value: Int, range: IntRange, text: String, onChange: (Int) -> Unit, enabled: Boolean = true, onDone: () -> Unit) {
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
        Text(text, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = pal.ink2))
    }
    Slider(
        value.toFloat(), { onChange(it.roundToInt()) }, Modifier.semantics { contentDescription = label; stateDescription = text }, enabled = enabled, onValueChangeFinished = onDone,
        valueRange = range.first.toFloat()..range.last.toFloat(),
        colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent, inactiveTrackColor = pal.accentSoft),
    )
}

/** Kółka z kolorami; przy dużej czcionce albo wąskim ekranie w dwóch rzędach, żeby nazwy się nie łamały. */
@Composable
private fun Swatches(c: Settings, wallpaper: Boolean, set: ((Settings) -> Settings) -> Unit) {
    val dark = pal.dark
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val n = Accent.entries.size + if (dynamicColorAvailable) 1 else 0
        val cols = if (maxWidth / n >= 58.dp * LocalDensity.current.fontScale) n else (n + 1) / 2
        val cells: List<@Composable (Modifier) -> Unit> = Accent.entries.map { a ->
            @Composable { m: Modifier -> Swatch(a.label, !wallpaper && c.accent == a, Brush.linearGradient(listOf(rgb(if (dark) a.dark else a.light), rgb(if (dark) a.dark else a.light))), rgb(Look.colors(a, dark).accentInk), m) { set { it.copy(accent = a, dynamicColor = false) } } }
        } + if (dynamicColorAvailable) listOf<@Composable (Modifier) -> Unit>({ m -> Swatch("Z tapety", wallpaper, WALLPAPER, Color.White, m) { set { it.copy(dynamicColor = true) } } }) else emptyList()
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cells.chunked(cols).forEach { row -> Row { row.forEach { it(Modifier.weight(1f)) }; repeat(cols - row.size) { Box(Modifier.weight(1f)) } } }
        }
    }
}

private val WALLPAPER = Brush.sweepGradient(listOf(Color(0xFF9A5B34), Color(0xFF7A6A1E), Color(0xFF2F6F80), Color(0xFF5B4A9A), Color(0xFF9A5B34)))

@Composable
private fun Swatch(label: String, on: Boolean, fill: Brush, ink: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).selectable(selected = on, role = Role.RadioButton, onClick = onClick).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(48.dp).border(3.dp, if (on) pal.accent else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) { if (on) PhIcon(Ph.Check, size = 18.dp, tint = ink) }
        }
        FitText(label, TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.ink), textAlign = TextAlign.Center, minSp = 8f, wrap = false)
    }
}

/** Mały ekran Leki ze zmyśloną zawartością. Szkło jest prawdziwe: rozmywa pole, kartę i przycisk pod spodem. */
@Composable
private fun LookPreview(modifier: Modifier) {
    val haze = rememberHazeState()
    val shape = RoundedCornerShape(26.dp)
    // tekst w podglądzie nie rośnie z czcionką telefonu: to obrazek, a nie treść do czytania
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(1f))) {
        Box(modifier.widthIn(max = 420.dp).fillMaxWidth().height(286.dp).clip(shape).border(1.dp, pal.line, shape).clearAndSetSemantics { contentDescription = "Podgląd wyglądu" }) {
            Column(Modifier.fillMaxSize().hazeSource(haze).background(pal.bg)) {
                Box(Modifier.fillMaxWidth().height(134.dp).background(pal.hero), contentAlignment = Alignment.TopCenter) {
                    PreviewArc()
                    Column(Modifier.padding(top = 42.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("2 z 3", style = TextStyle(fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = pal.heroInk))
                        Text("Kolacja o 19:00", style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, color = pal.heroInk2))
                    }
                }
                Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 38.dp).fillMaxWidth().height(130.dp).background(pal.surface, RoundedCornerShape(20.dp)).border(1.dp, pal.line, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Kolacja", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                        Text("następna", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.accent))
                    }
                    Row(Modifier.fillMaxWidth().height(46.dp).background(pal.accent, GlassPill), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        PhIcon(Ph.Check, Modifier.padding(end = 7.dp), 18.dp, pal.accentInk)
                        Text("Wzięte", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.accentInk))
                    }
                }
            }
            Row(
                Modifier.padding(start = 14.dp, end = 14.dp, top = 108.dp).fillMaxWidth().height(52.dp).glass(haze, GlassPill, pal.glass.copy(alpha = pal.glass.alpha + 0.08f)).padding(start = 18.dp, end = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Do załatwienia: 1", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                Box(Modifier.heightIn(min = 38.dp).background(pal.accent, GlassPill).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { Text("Pokaż", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.accentInk)) }
            }
            val bar = RoundedCornerShape(32.dp)
            Row(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 14.dp, vertical = 12.dp).fillMaxWidth().height(60.dp).shadow(8.dp, bar).glass(haze, bar).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                listOf(Ph.Pill to "Leki", Ph.Heartbeat to "Ciśnienie", Ph.Flask to "Badania", Ph.FileText to "Raport").forEachIndexed { i, (icon, name) ->
                    val fg = if (i == 0) pal.accentInk else glassInk2
                    Column(Modifier.weight(1f).fillMaxSize().background(if (i == 0) pal.accent else Color.Transparent, RoundedCornerShape(27.dp)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)) {
                        PhIcon(icon, size = 20.dp, tint = fg)
                        FitText(name, TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = fg), textAlign = TextAlign.Center, minSp = 8f, wrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewArc() {
    val p = pal
    Canvas(Modifier.width(290.dp).height(118.dp)) {
        val r = 11.dp.toPx(); val w = size.width - 2 * r; val h = (size.height - 2 * r) * 2
        fun at(t: Double) = Offset((size.width / 2 - cos(PI * t) * w / 2).toFloat(), (r + h / 2 - sin(PI * t) * h / 2).toFloat())
        drawArc(p.heroLine.copy(alpha = 0.32f), 180f, 180f, false, Offset(r, r), Size(w, h), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawArc(p.heroLine, 180f, 90f, false, Offset(r, r), Size(w, h), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(p.heroLine, 7.dp.toPx(), at(0.12)); drawCircle(p.heroWarn, 9.dp.toPx(), at(0.5))
        at(0.8).let { o -> drawCircle(p.hero, 8.dp.toPx(), o); drawCircle(p.heroLine, 6.dp.toPx(), o, style = Stroke(2.4.dp.toPx())) }
    }
}
