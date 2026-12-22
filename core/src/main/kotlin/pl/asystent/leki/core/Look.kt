package pl.asystent.leki.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Kolor przewodni aplikacji: akcent w jasnym i ciemnym motywie oraz tło kolorowego pola u góry w ciemnym motywie (w jasnym jest nim akcent).
 * Nie ma tu bursztynu ani czerwieni, bo te kolory znaczą ostrzeżenie. Raporty i wydruki zawsze mają Kobalt.
 */
enum class Accent(val id: String, val label: String, val light: Int, val dark: Int, val heroDark: Int) {
    Kobalt("kobalt", "Kobalt", 0x1E4DB7, 0x8AB4FF, 0x13254F),
    Sea("morski", "Morski", 0x0B5F73, 0x7FD0E4, 0x0C2F3A),
    Plum("sliwka", "Śliwka", 0x5F3DA6, 0xC6B0FF, 0x2A1D4F),
    Berry("jagoda", "Jagoda", 0x8A2C6E, 0xF2A9D6, 0x43153A),
    Graphite("grafit", "Grafit", 0x36435A, 0xB7C4DC, 0x232C3D),
}

/** Kolory jednego motywu (0xRRGGBB). [glass] to barwa szkła bez przezroczystości. */
data class LookColors(
    val bg: Int, val surface: Int, val sunken: Int, val ink: Int, val ink2: Int, val ink3: Int, val line: Int, val ctlLine: Int,
    val accent: Int, val accentInk: Int, val accentSoft: Int,
    val hero: Int, val heroInk: Int, val heroInk2: Int, val heroLine: Int, val glass: Int,
)

/** Wygląd aplikacji: palety i granice przezroczystości szkła, przy których tekst ma kontrast WCAG AA (4,5:1). */
object Look {
    const val CLEAR_DEFAULT = 28
    const val CLEAR_MAX = 65
    const val BLUR_DEFAULT = 24
    const val BLUR_MIN = 8
    const val BLUR_MAX = 40

    /** Największa przezroczystość (w procentach) w danym motywie. W ciemnym pod szkłem bywa jasny przycisk, a akcentu z tapety nie znamy z góry. */
    fun maxClear(dark: Boolean, wallpaper: Boolean): Int = if (!dark) CLEAR_MAX else if (wallpaper) 35 else 45

    /** Powyżej tej przezroczystości tekst drugiego planu na szkle dostaje kolor pierwszego planu. */
    fun strongInk(clear: Int): Boolean = clear > CLEAR_DEFAULT

    /** Krycie elementu, który przy domyślnym szkle ma krycie [base]: skaluje się z przezroczystością, a poniżej [floor] nie schodzi. */
    fun alpha(base: Double, clear: Int, floor: Double = 0.0): Double = (1 - (1 - base) * clear / CLEAR_DEFAULT).coerceIn(min(floor, 1.0), 1.0)

    fun clearText(clear: Int): String = if (clear <= 0) "bez szkła" else "$clear%"
    fun blurText(blur: Int): String = when { blur < 16 -> "lekkie"; blur < 30 -> "średnie"; else -> "mocne" }

    private fun ch(c: Int, i: Int) = c shr (16 - 8 * i) and 0xFF

    /** Kolor [a] z kryciem [t] na tle [b]. */
    fun mix(a: Int, b: Int, t: Double): Int = (0..2).fold(0) { r, i -> (r shl 8) or (ch(a, i) * t + ch(b, i) * (1 - t)).roundToInt() }

    private fun luminance(c: Int): Double {
        val v = (0..2).map { i -> (ch(c, i) / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) } }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2]
    }

    /** Kontrast dwóch kolorów według WCAG 2.x (1–21). */
    fun contrast(a: Int, b: Int): Double { val x = luminance(a); val y = luminance(b); return (max(x, y) + 0.05) / (min(x, y) + 0.05) }

    private val kobaltLight = LookColors(
        bg = 0xF4F6FA, surface = 0xFFFFFF, sunken = 0xE8EDF5, ink = 0x121826, ink2 = 0x39445A, ink3 = 0x535F76, line = 0xD6DEEB, ctlLine = 0x8B97AB,
        accent = Accent.Kobalt.light, accentInk = 0xFFFFFF, accentSoft = 0xDCE6FB,
        hero = Accent.Kobalt.light, heroInk = 0xFFFFFF, heroInk2 = 0xDCE6FB, heroLine = 0xFFFFFF, glass = 0xFFFFFF,
    )
    private val kobaltDark = LookColors(
        bg = 0x0C1018, surface = 0x141A26, sunken = 0x1D2536, ink = 0xE9EEF8, ink2 = 0xBAC5DA, ink3 = 0x95A4BF, line = 0x283349, ctlLine = 0x4B5C7C,
        accent = Accent.Kobalt.dark, accentInk = 0x081C47, accentSoft = 0x1B2B4B,
        hero = Accent.Kobalt.heroDark, heroInk = 0xE9EEF8, heroInk2 = 0xBAC5DA, heroLine = Accent.Kobalt.dark, glass = 0x182136,
    )

    /** Kolory palety [a]. Kobalt ma wartości dobrane ręcznie; w pozostałych tło, karty i linie dostają lekki odcień akcentu, a kolory tekstu są te same. */
    fun colors(a: Accent, dark: Boolean): LookColors = when {
        a == Accent.Kobalt -> if (dark) kobaltDark else kobaltLight
        dark -> kobaltDark.copy(
            bg = mix(a.dark, 0x0B0D12, 0.03), surface = mix(a.dark, 0x12151C, 0.05), sunken = mix(a.dark, 0x171B24, 0.10), ink3 = 0xA3AFC6,
            line = mix(a.dark, 0x1C212C, 0.14), ctlLine = 0x6B7A97,
            accent = a.dark, accentInk = 0x10182B, accentSoft = mix(a.dark, 0x161B26, 0.18),
            hero = a.heroDark, heroInk2 = 0xC6CFE1, heroLine = a.dark, glass = mix(a.heroDark, 0x1A1D24, 0.45),
        )
        else -> kobaltLight.copy(
            bg = mix(a.light, 0xFAFBFD, 0.03), sunken = mix(a.light, 0xFFFFFF, 0.09), line = mix(a.light, 0xFFFFFF, 0.17),
            accent = a.light, accentSoft = mix(a.light, 0xFFFFFF, 0.15), hero = a.light, heroInk2 = mix(a.light, 0xFFFFFF, 0.13),
        )
    }
}

/** Te same ustawienia z wyglądem z [o]: motyw, kolor i szkło są wspólne dla wszystkich osób na telefonie. */
fun Settings.withLookOf(o: Settings): Settings =
    copy(theme = o.theme, dynamicColor = o.dynamicColor, accent = o.accent, glassClear = o.glassClear, glassBlur = o.glassBlur)
