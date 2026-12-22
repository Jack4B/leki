package pl.asystent.leki.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LookTest {
    private fun ok(min: Double, a: Int, b: Int, what: String) = Look.contrast(a, b).let { assertTrue(it >= min, "$what: $it < $min") }

    @Test fun `kontrast liczony jak w WCAG`() {
        assertEquals(21.0, Look.contrast(0x000000, 0xFFFFFF), 0.01)
        assertEquals(4.48, Look.contrast(0x777777, 0xFFFFFF), 0.01)
        assertEquals(0x808080, Look.mix(0xFFFFFF, 0x000000, 0.5))
    }

    @Test fun `tekst w kazdej palecie ma kontrast co najmniej 4,5`() {
        for (a in Accent.entries) for (dark in listOf(false, true)) {
            val c = Look.colors(a, dark); val n = "${a.label} ${if (dark) "ciemny" else "jasny"}"
            for (bg in listOf(c.bg, c.surface, c.sunken)) for (t in listOf(c.ink, c.ink2, c.ink3)) ok(4.5, t, bg, "$n tekst")
            for (bg in listOf(c.bg, c.surface, c.accentSoft)) ok(4.5, c.accent, bg, "$n akcent jako tekst")
            ok(4.5, c.accentInk, c.accent, "$n napis na przycisku")
            ok(4.5, c.heroInk, c.hero, "$n pole"); ok(4.5, c.heroInk2, c.hero, "$n pole, drugi plan"); ok(3.0, c.heroLine, c.hero, "$n linia na polu")
            // „Cofnij” na komunikacie jest w akcencie przeciwnego motywu, a tło komunikatu to kolor tekstu z kryciem 0,86
            ok(4.5, Look.colors(a, !dark).accent, Look.mix(c.ink, c.surface, 0.86), "$n Cofnij")
        }
    }

    @Test fun `tekst na szkle jest czytelny w calym zakresie suwaka, takze nad przyciskiem w kolorze akcentu`() {
        for (a in Accent.entries) for (dark in listOf(false, true)) {
            val c = Look.colors(a, dark)
            for (clear in 0..Look.maxClear(dark, false)) for (under in listOf(c.accent, c.hero, c.bg)) {
                val glass = Look.mix(c.glass, under, Look.alpha(0.72, clear))
                ok(4.45, if (Look.strongInk(clear)) c.ink else c.ink2, glass, "${a.label} dark=$dark $clear%")
            }
        }
    }

    @Test fun `krycie skaluje sie z suwakiem`() {
        assertEquals(1.0, Look.alpha(0.72, 0)); assertEquals(0.72, Look.alpha(0.72, 28), 1e-9); assertEquals(0.35, Look.alpha(0.72, 65), 1e-9)
        assertEquals(0.86, Look.alpha(0.86, 28), 1e-9); assertEquals(0.8, Look.alpha(0.86, 65, 0.8), 1e-9); assertEquals(1.0, Look.alpha(0.86, 0, 0.8))
        assertTrue(Look.maxClear(true, true) < Look.maxClear(true, false)); assertEquals("bez szkła", Look.clearText(0)); assertEquals("28%", Look.clearText(28))
        assertEquals(listOf("lekkie", "średnie", "mocne"), listOf(8, 24, 40).map(Look::blurText))
    }

    @Test fun `wyglad przechodzi przez kopie, domyslny nie jest zapisywany, bledne wartosci sa przycinane`() {
        val s = AppState(settings = Settings(accent = Accent.Plum, glassClear = 50, glassBlur = 12))
        assertEquals(s.settings, Backup.parseState(Backup.serialize(s)).settings)
        val plain = Backup.serialize(AppState())
        assertFalse(listOf("accent", "glassClear", "glassBlur").any { it in plain })
        assertEquals(Settings(), Backup.parseState(plain).settings)
        val bad = Backup.parseState(Backup.serialize(s).replace("\"sliwka\"", "\"zielony\"").replace("\"glassClear\": 50", "\"glassClear\": 900").replace("\"glassClear\":50", "\"glassClear\":900").replace("\"glassBlur\": 12", "\"glassBlur\": -4").replace("\"glassBlur\":12", "\"glassBlur\":-4")).settings
        assertEquals(Accent.Kobalt, bad.accent)
        assertTrue(bad.glassClear in 0..Look.CLEAR_MAX && bad.glassBlur in Look.BLUR_MIN..Look.BLUR_MAX, "$bad")
    }

    @Test fun `wyglad jest wspolny takze dla osob z pliku`() {
        val look = Settings(theme = ThemeMode.Dark, dynamicColor = true, accent = Accent.Berry, glassClear = 0, glassBlur = 40)
        val file = listOf(AppState(patient = "Osoba B", settings = Settings(accent = Accent.Sea, waterGoal = 3)), AppState(patient = "Osoba C"))
        val added = Profiles.planAdd(listOf("p1"), listOf("Osoba A"), look, file) { false }
        assertTrue(added.all { it.second.settings.withLookOf(Settings()) == it.second.settings.copy(theme = ThemeMode.Auto, dynamicColor = false, accent = Accent.Kobalt, glassClear = Look.CLEAR_DEFAULT, glassBlur = Look.BLUR_DEFAULT) })
        assertTrue(added.all { (_, st) -> st.settings == st.settings.withLookOf(look) }); assertEquals(3, added[0].second.settings.waterGoal)
        val all = Profiles.planReplace(listOf("p1"), file)
        assertTrue(all.states.all { it.second.settings.accent == Accent.Sea })
    }
}
