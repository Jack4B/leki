package pl.asystent.leki.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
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

@Composable
fun LekiTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.Auto -> isSystemInDarkTheme(); ThemeMode.Light -> false; ThemeMode.Dark -> true }
    val p = if (dark) DarkPalette else LightPalette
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
    val base = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
    val typography = Typography(
        bodyLarge = base, bodyMedium = base.copy(fontSize = 15.sp, lineHeight = 21.sp), bodySmall = base.copy(fontSize = 13.sp, lineHeight = 18.sp),
        titleLarge = base.copy(fontSize = 21.sp, fontWeight = FontWeight.SemiBold), titleMedium = base.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = base.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        labelLarge = base.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), labelMedium = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        labelSmall = base.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    )
    CompositionLocalProvider(LocalPalette provides p, LocalContentColor provides p.ink) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
