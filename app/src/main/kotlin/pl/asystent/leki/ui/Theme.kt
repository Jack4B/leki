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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import pl.asystent.leki.core.ThemeMode

/** Paleta aplikacji: Kobalt i Łupek (Material 3, tonalna, bez zieleni Sage; kontrast WCAG AA ≥ 5,6:1). Bursztyn i czerwień wyłącznie dla ostrzeżeń. */
data class Palette(
    val bg: Color, val surface: Color, val sunken: Color,
    val ink: Color, val ink2: Color, val ink3: Color, val line: Color,
    val accent: Color, val accentInk: Color, val accentSoft: Color,
    val warn: Color, val warnBg: Color, val warnLine: Color, val danger: Color,
    val dark: Boolean,
    val dangerBg: Color = if (dark) Color(0xFF361A18) else Color(0xFFFCEAE8),
    val dangerLine: Color = if (dark) Color(0xFF692B27) else Color(0xFFF2B8B5),
    /** Wyraźniejsze obramowanie pól formularza i przycisków (kontrast WCAG ≥ 3:1 względem tła karty). */
    val ctlLine: Color = if (dark) Color(0xFF4B5C7C) else Color(0xFF8B97AB),
    /** Pole z łukiem dnia na ekranie Leki: tło, tekst, linia łuku i ostrzeżenie (spóźniona pora). */
    val hero: Color = if (dark) Color(0xFF13254F) else Color(0xFF1E4DB7),
    val heroInk: Color = if (dark) Color(0xFFE9EEF8) else Color(0xFFFFFFFF),
    val heroInk2: Color = if (dark) Color(0xFFBAC5DA) else Color(0xFFDCE6FB),
    val heroLine: Color = if (dark) Color(0xFF8AB4FF) else Color(0xFFFFFFFF),
    val heroWarn: Color = if (dark) Color(0xFFF5BC62) else Color(0xFFFFD27A),
    /** Szkło (pasek nawigacji, pigułka, komunikat): kolor z przezroczystością nad rozmytą treścią i jaśniejsza krawędź. */
    val glass: Color = if (dark) Color(0xB8182136) else Color(0xB8FFFFFF),
    val glassLine: Color = if (dark) Color(0x2EFFFFFF) else Color(0xCCFFFFFF),
)

val LightPalette = Palette(
    bg = Color(0xFFF4F6FA), surface = Color(0xFFFFFFFF), sunken = Color(0xFFE8EDF5),
    ink = Color(0xFF121826), ink2 = Color(0xFF39445A), ink3 = Color(0xFF535F76), line = Color(0xFFD6DEEB),
    accent = Color(0xFF1E4DB7), accentInk = Color(0xFFFFFFFF), accentSoft = Color(0xFFDCE6FB),
    warn = Color(0xFFB45309), warnBg = Color(0xFFFFF7ED), warnLine = Color(0xFFF5D0A9), danger = Color(0xFFB3261E), dark = false,
)

val DarkPalette = Palette(
    bg = Color(0xFF0C1018), surface = Color(0xFF141A26), sunken = Color(0xFF1D2536),
    ink = Color(0xFFE9EEF8), ink2 = Color(0xFFBAC5DA), ink3 = Color(0xFF95A4BF), line = Color(0xFF283349),
    accent = Color(0xFF8AB4FF), accentInk = Color(0xFF081C47), accentSoft = Color(0xFF1B2B4B),
    warn = Color(0xFFF5BC62), warnBg = Color(0xFF2B2112), warnLine = Color(0xFF5C4621), danger = Color(0xFFF58D86), dark = true,
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

val pal: Palette @Composable @ReadOnlyComposable get() = LocalPalette.current

val Mono = FontFamily.Monospace

/** Cyfry o równej szerokości w kroju bezszeryfowym — czytelne wartości pomiarów, dawek i godzin bez surowego wyglądu maszynowego. */
const val TNUM = "tnum"

/** Kolory z tapety (Material You) są w systemie od Androida 12 (API 31). */
val dynamicColorAvailable: Boolean get() = android.os.Build.VERSION.SDK_INT >= 31

/**
 * Paleta z dynamicznego schematu Material You: tło, karty, tekst i akcent z tapety, a kolory ostrzeżeń i błędów zostają z palety Kobalt
 * (muszą znaczyć to samo przy każdej tapecie). Trzeci poziom tekstu to połowa drogi między onSurfaceVariant a outline (kontrast ok. 5:1).
 */
fun paletteFrom(c: ColorScheme, dark: Boolean): Palette {
    val base = if (dark) DarkPalette else LightPalette
    return base.copy(
        bg = c.surfaceContainerLow, surface = if (dark) c.surfaceContainer else c.surfaceContainerLowest, sunken = c.surfaceContainerHigh,
        ink = c.onSurface, ink2 = c.onSurfaceVariant, ink3 = lerp(c.onSurfaceVariant, c.outline, 0.5f), line = c.outlineVariant,
        accent = c.primary, accentInk = c.onPrimary, accentSoft = c.primaryContainer, ctlLine = c.outline,
        hero = if (dark) c.primaryContainer else c.primary, heroInk = if (dark) c.onPrimaryContainer else c.onPrimary,
        heroInk2 = (if (dark) c.onPrimaryContainer else c.onPrimary).copy(alpha = 0.88f), heroLine = if (dark) c.primary else c.onPrimary,
        glass = (if (dark) c.surfaceContainerHigh else c.surfaceContainerLowest).copy(alpha = 0.72f),
    )
}

@Composable
fun LekiTheme(mode: ThemeMode, dynamic: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.Auto -> isSystemInDarkTheme(); ThemeMode.Light -> false; ThemeMode.Dark -> true }
    val ctx = LocalContext.current
    val p = if (dynamic && dynamicColorAvailable) paletteFrom(if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx), dark)
    else if (dark) DarkPalette else LightPalette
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
    CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.ink) {
        // ruch Material 3 Expressive: sprężyste przejścia przełączników, paska nawigacji i arkuszy
        MaterialTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), typography = typography, content = content)
    }
}
