package pl.asystent.leki.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import pl.asystent.leki.core.Accent
import pl.asystent.leki.core.Look
import pl.asystent.leki.core.Settings
import pl.asystent.leki.core.ThemeMode

/** Paleta aplikacji: domyślnie Kobalt i Łupek, inne kolory w [Look]. Bursztyn i czerwień wyłącznie dla ostrzeżeń. */
data class Palette(
    val bg: Color, val surface: Color, val sunken: Color,
    val ink: Color, val ink2: Color, val ink3: Color, val line: Color,
    val accent: Color, val accentInk: Color, val accentSoft: Color,
    val warn: Color, val warnBg: Color, val warnLine: Color, val danger: Color,
    val dark: Boolean,
    val dangerBg: Color = if (dark) Color(0xFF361A18) else Color(0xFFFCEAE8),
    val dangerLine: Color = if (dark) Color(0xFF692B27) else Color(0xFFF2B8B5),
    /** Wyraźniejsze obramowanie pól formularza i przycisków. */
    val ctlLine: Color,
    /** Pole z łukiem dnia na ekranie Leki: tło, tekst, linia łuku i ostrzeżenie (spóźniona pora). */
    val hero: Color, val heroInk: Color, val heroInk2: Color, val heroLine: Color,
    val heroWarn: Color = if (dark) Color(0xFFF5BC62) else Color(0xFFFFD27A),
    /** Szkło (pasek nawigacji, pigułka, komunikat): kolor z domyślną przezroczystością nad rozmytą treścią i jaśniejsza krawędź. */
    val glass: Color,
    val glassLine: Color = if (dark) Color(0x2EFFFFFF) else Color(0xCCFFFFFF),
    /** „Cofnij” na pigułce komunikatu, która jest ciemna w obu motywach: jasny odcień akcentu. */
    val snackAction: Color,
)

/** Kolor 0xRRGGBB z `core` jako kolor Compose. */
fun rgb(c: Int): Color = Color(0xFF000000L or c.toLong())

private const val GLASS_ALPHA = 0.72f

/** Paleta w kolorze [a] ([Look.colors]); bursztyn i czerwień, czyli ostrzeżenia, są w każdej takie same. */
fun paletteOf(a: Accent, dark: Boolean): Palette {
    val c = Look.colors(a, dark)
    return Palette(
        bg = rgb(c.bg), surface = rgb(c.surface), sunken = rgb(c.sunken), ink = rgb(c.ink), ink2 = rgb(c.ink2), ink3 = rgb(c.ink3), line = rgb(c.line), ctlLine = rgb(c.ctlLine),
        accent = rgb(c.accent), accentInk = rgb(c.accentInk), accentSoft = rgb(c.accentSoft),
        warn = if (dark) Color(0xFFF5BC62) else Color(0xFFB45309), warnBg = if (dark) Color(0xFF2B2112) else Color(0xFFFFF7ED),
        warnLine = if (dark) Color(0xFF5C4621) else Color(0xFFF5D0A9), danger = if (dark) Color(0xFFF58D86) else Color(0xFFB3261E), dark = dark,
        hero = rgb(c.hero), heroInk = rgb(c.heroInk), heroInk2 = rgb(c.heroInk2), heroLine = rgb(c.heroLine), glass = rgb(c.glass).copy(alpha = GLASS_ALPHA),
        snackAction = rgb(a.dark),
    )
}

val LightPalette = paletteOf(Accent.Kobalt, false)

/** Szkło wybrane w Ustawieniach → Wygląd: przezroczystość w procentach (0 = bez szkła) i rozmycie w dp. */
data class GlassLook(val clear: Int = Look.CLEAR_DEFAULT, val blur: Int = Look.BLUR_DEFAULT)

val LocalGlass = compositionLocalOf { GlassLook() }

/** Rozmycie treści pod szkłem jest w systemie od Androida 12 (API 31). */
val glassAvailable: Boolean get() = android.os.Build.VERSION.SDK_INT >= 31

/** Tekst drugiego planu na szkle: przy mocnej przezroczystości w kolorze pierwszego planu, żeby zachować kontrast. */
val glassInk2: Color @Composable @ReadOnlyComposable get() = if (glassAvailable && Look.strongInk(LocalGlass.current.clear)) pal.ink else pal.ink2

val LocalPalette = staticCompositionLocalOf { LightPalette }

val pal: Palette @Composable @ReadOnlyComposable get() = LocalPalette.current

val Mono = FontFamily.Monospace

/** Cyfry o równej szerokości w kroju bezszeryfowym — czytelne wartości pomiarów, dawek i godzin bez surowego wyglądu maszynowego. */
const val TNUM = "tnum"

/** Kolory z tapety (Material You) są w systemie od Androida 12 (API 31). */
val dynamicColorAvailable: Boolean get() = android.os.Build.VERSION.SDK_INT >= 31

/**
 * Paleta z dynamicznego schematu Material You: tło, karty, tekst i akcent z tapety, a kolory ostrzeżeń i błędów zostają wspólne
 * (muszą znaczyć to samo przy każdej tapecie). Trzeci poziom tekstu to połowa drogi między onSurfaceVariant a outline (kontrast ok. 5:1).
 */
fun paletteFrom(c: ColorScheme, dark: Boolean): Palette {
    return paletteOf(Accent.Kobalt, dark).copy(
        bg = c.surfaceContainerLow, surface = if (dark) c.surfaceContainer else c.surfaceContainerLowest, sunken = c.surfaceContainerHigh,
        ink = c.onSurface, ink2 = c.onSurfaceVariant, ink3 = lerp(c.onSurfaceVariant, c.outline, 0.5f), line = c.outlineVariant,
        accent = c.primary, accentInk = c.onPrimary, accentSoft = c.primaryContainer, ctlLine = c.outline,
        hero = if (dark) c.primaryContainer else c.primary, heroInk = if (dark) c.onPrimaryContainer else c.onPrimary,
        heroInk2 = (if (dark) c.onPrimaryContainer else c.onPrimary).copy(alpha = 0.88f), heroLine = if (dark) c.primary else c.onPrimary,
        glass = (if (dark) c.surfaceContainerHigh else c.surfaceContainerLowest).copy(alpha = GLASS_ALPHA), snackAction = if (dark) c.primary else c.inversePrimary,
    )
}

/** Motyw z ustawień: jasny lub ciemny, kolor albo tapeta, szkło. */
@Composable
fun LekiTheme(c: Settings, content: @Composable () -> Unit) = LekiTheme(c.theme, c.dynamicColor, c.accent, GlassLook(c.glassClear, c.glassBlur), content)

@Composable
fun LekiTheme(mode: ThemeMode, dynamic: Boolean = false, accent: Accent = Accent.Kobalt, glass: GlassLook = GlassLook(), content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.Auto -> isSystemInDarkTheme(); ThemeMode.Light -> false; ThemeMode.Dark -> true }
    val ctx = LocalContext.current
    val wallpaper = dynamic && dynamicColorAvailable
    val p = if (wallpaper) paletteFrom(if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx), dark) else remember(accent, dark) { paletteOf(accent, dark) }
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.accentInk, primaryContainer = p.accentSoft, onPrimaryContainer = p.ink,
            secondary = p.accent, onSecondary = p.accentInk, secondaryContainer = p.accentSoft, onSecondaryContainer = p.ink,
            background = p.bg, onBackground = p.ink, surface = p.surface, onSurface = p.ink,
            surfaceVariant = p.sunken, onSurfaceVariant = p.ink2, outline = p.ctlLine, outlineVariant = p.line,
            error = p.danger, surfaceContainerHigh = p.surface, surfaceContainerHighest = p.sunken, surfaceContainer = p.surface,
            surfaceContainerLow = p.surface, surfaceContainerLowest = p.surface, surfaceTint = p.accent,
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.accentInk, primaryContainer = p.accentSoft, onPrimaryContainer = p.ink,
            secondary = p.accent, onSecondary = p.accentInk, secondaryContainer = p.accentSoft, onSecondaryContainer = p.ink,
            background = p.bg, onBackground = p.ink, surface = p.surface, onSurface = p.ink,
            surfaceVariant = p.sunken, onSurfaceVariant = p.ink2, outline = p.ctlLine, outlineVariant = p.line,
            error = p.danger, surfaceContainerHigh = p.surface, surfaceContainerHighest = p.sunken, surfaceContainer = p.surface,
            surfaceContainerLow = p.surface, surfaceContainerLowest = p.surface, surfaceTint = p.accent,
        )
    }
    // bez stałego koloru: tekst bierze kolor z kontenera (LocalContentColor), dzięki czemu np. komunikat na jasnym pasku w ciemnym motywie jest czytelny
    ChartFont.load(ctx)
    val large = Typography()
    val base = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontFamily = Inter)
    val typography = Typography(
        headlineLarge = large.headlineLarge.inter(), headlineMedium = large.headlineMedium.inter(), headlineSmall = large.headlineSmall.inter(), displayLarge = large.displayLarge.inter(),
        bodyLarge = base, bodyMedium = base.copy(fontSize = 15.sp, lineHeight = 21.sp), bodySmall = base.copy(fontSize = 13.sp, lineHeight = 18.sp),
        titleLarge = base.copy(fontSize = 21.sp, fontWeight = FontWeight.SemiBold), titleMedium = base.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = base.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        labelLarge = base.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), labelMedium = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        labelSmall = base.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    )
    CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.ink, LocalGlass provides glass.copy(clear = glass.clear.coerceIn(0, Look.maxClear(dark, wallpaper)))) {
        // ruch Material 3 Expressive: sprężyste przejścia przełączników, paska nawigacji i arkuszy
        MaterialTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), typography = typography, content = content)
    }
}
