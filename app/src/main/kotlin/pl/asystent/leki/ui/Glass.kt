package pl.asystent.leki.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import pl.asystent.leki.core.Look

/** Miejsce, które przewijana treść ma zostawić na dole, żeby ostatnia pozycja dała się wysunąć spod pływającego paska nawigacji. */
val LocalBarPadding = compositionLocalOf { 0.dp }

/** Szerokość zajęta z lewej przez pływający pasek boczny (telefon poziomo); 0 przy pasku dolnym. */
val LocalRailPadding = compositionLocalOf { 0.dp }

val GlassPill = RoundedCornerShape(50)

/** Zatrzymana klatka otwarcia arkusza lub edytora (0 zamknięty, 1 otwarty) dla podglądów i zrzutów ekranu; null: zwykła animacja. */
val LocalStillOpen = compositionLocalOf<Float?> { null }

/**
 * Szkło (etap 2b): rozmyta treść ze źródła [state] pod półprzezroczystym kolorem. Rozmycie działa od Androida 12; na starszych telefonach
 * (i bez [state]) tło jest prawie kryjące. Przezroczystość dobrana tak, żeby tekst na szkle miał kontrast WCAG AA także nad kobaltowym tłem.
 * [tint] ma krycie dla szkła domyślnego, a suwak z Ustawień ([LocalGlass]) je skaluje; [floor] to najmniejsze dozwolone krycie tam, gdzie na szkle
 * jest drobny albo szary tekst.
 * Pod dawkami, wynikami i ostrzeżeniami szkła nie używamy.
 */
@Composable
fun Modifier.glass(state: HazeState?, shape: Shape, tint: Color = pal.glass, line: Color = pal.glassLine, floor: Float = 0f): Modifier {
    val look = LocalGlass.current
    // bez szkła: pełne tło, a rozmycie w ogóle nie jest liczone
    if (look.clear == 0 && glassAvailable) return clip(shape).background(tint.copy(alpha = 1f)).border(1.dp, if (tint == pal.glass || pal.dark) line else pal.line, shape)
    val solid = tint.copy(alpha = 0.96f)
    val veil = tint.copy(alpha = Look.alpha(tint.alpha.toDouble(), look.clear, floor.toDouble()).toFloat())
    val base = pal.bg
    val style = HazeBlurStyle {
        blurRadius(look.blur.dp)
        backgroundColor(base)
        colorEffects(listOf(HazeColorEffect.tint(veil)))
        fallbackColorEffect(HazeColorEffect.tint(solid))
        noiseFactor(0f)
    }
    return clip(shape)
        .then(if (state != null) Modifier.hazeBlur(input = HazeInput.Sources(state), style = style) else Modifier.background(solid))
        .border(1.dp, line, shape)
}

val BAR_HEIGHT = 66.dp

/** Mało miejsca na tekst w poziomie (wąski telefon albo duża czcionka): układy przechodzą na jedną kolumnę, żeby słowa nie łamały się w środku. */
val tightWidth: Boolean @Composable @ReadOnlyComposable get() = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 300
/** Mniej miejsca niż na zwykłym telefonie (360 dp z czcionką do 105%): przycisk obok tekstu ściskałby go do kilku znaków w wierszu. */
val snugWidth: Boolean @Composable @ReadOnlyComposable get() = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 342
val RAIL_WIDTH = 88.dp

@Composable
private fun GlassTab(on: Boolean, onClick: () -> Unit, label: String, modifier: Modifier, icon: @Composable () -> Unit) {
    val fg = if (on) pal.accentInk else glassInk2
    Column(
        modifier.clip(RoundedCornerShape(26.dp)).background(if (on) pal.accent else Color.Transparent).selectable(selected = on, role = Role.Tab, onClick = onClick).padding(horizontal = TAB_PAD, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) { icon() }
        // „Ciśnienie” przy pięciu zakładkach i czcionce 130% zmniejsza się, zamiast urwać; grubość jest stała, więc szerokość napisu się nie zmienia
        FitText(label, TAB_TEXT.copy(color = fg), textAlign = TextAlign.Center, minSp = 7f, wrap = false)
    }
}

private val TAB_PAD = 7.dp
private val TAB_TEXT = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

/**
 * Udziały zakładek w szerokości paska: długość napisu i ten sam margines po bokach dla każdej. Przy równych szerokościach „Ciśnienie”
 * dotykało krawędzi zaznaczenia, a obok „Leki” zostawało puste miejsce.
 */
@Composable
private fun tabWeights(names: List<String>): List<Float> {
    val measurer = rememberTextMeasurer()
    val pad = with(LocalDensity.current) { 28.dp.toPx() }
    return names.map { measurer.measure(it, TAB_TEXT.inter(), maxLines = 1, softWrap = false).size.width + pad }
}

/** Pływający pasek nawigacji: na dole (pionowo) albo z lewej ([rail], telefon poziomo). [tabs]: numer zakładki i nazwa. */
@Composable
fun GlassNav(state: HazeState?, tabs: List<Pair<Int, String>>, selected: Int, rail: Boolean, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, icon: @Composable (Int) -> Unit) {
    val shape = RoundedCornerShape(36.dp)
    if (rail) Column(
        // przy dużej czcionce zakładki mogą się nie zmieścić w wysokości, więc pasek się przewija
        modifier.shadow(10.dp, shape).glass(state, shape).width(RAIL_WIDTH).verticalScroll(rememberScrollState()).padding(6.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { tabs.forEach { (i, name) -> GlassTab(selected == i, { onSelect(i) }, name, Modifier.fillMaxWidth().heightIn(min = 62.dp)) { icon(i) } } }
    else Row(
        modifier.shadow(10.dp, shape).glass(state, shape).widthIn(max = 520.dp).fillMaxWidth().heightIn(min = BAR_HEIGHT).padding(5.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val weights = tabWeights(tabs.map { it.second })
        tabs.forEachIndexed { k, (i, name) -> GlassTab(selected == i, { onSelect(i) }, name, Modifier.weight(weights[k]).heightIn(min = BAR_HEIGHT - 10.dp)) { icon(i) } }
    }
}

/** Przycisk w kształcie pigułki na szklanych arkuszach i w stopce edytora; tło zawsze pełne poza [plain] (sam tekst na szkle). */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = false, plain: Boolean = false) {
    val fg = if (primary) pal.accentInk else pal.ink
    Box(
        modifier.heightIn(min = 52.dp).clip(GlassPill).background(if (primary) pal.accent else if (plain) Color.Transparent else pal.surface)
            .then(if (primary || plain) Modifier else Modifier.border(1.dp, pal.ctlLine, GlassPill)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { FitText(text, TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = fg), textAlign = TextAlign.Center, minSp = 12f, wrap = false) }
}
