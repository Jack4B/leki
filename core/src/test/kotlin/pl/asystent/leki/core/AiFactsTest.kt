package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** „Najważniejsze liczby” w tekście dla AI. Dane zmyślone, daty 2030. */
class AiFactsTest {
    private val today = LocalDate.of(2030, 6, 30)
    private val now = today.atTime(20, 0)
    private val per = Period(today.minusDays(6), today)

    private fun state(): AppState {
        val a = Med("a", "Lek A", phases = listOf(Phase(today.minusDays(30), mapOf("morning" to 1.0), Defaults.allDow)), expires = today.plusDays(3))
        val p = Med("p", "Lek P", prn = true, phases = listOf(Phase(today.minusDays(30), emptyMap(), Defaults.allDow)))
        var s = AppState(created = today.minusDays(30), meds = listOf(a, p), settings = Settings(hiSys = 135, hiDia = 85))
        // poprzedni tydzień: odhaczone 7 z 7; ten tydzień: 5 z 7
        for (i in 7..13) s = s.toggleDose(today.minusDays(i.toLong()), "a|morning", today, now)
        for (i in 0..4) s = s.toggleDose(today.minusDays(i.toLong()), "a|morning", today, now)
        s = s.logPrnDose(today.minusDays(2), "p", LocalTime.of(14, 0), 1.0).logPrnDose(today.minusDays(1), "p", LocalTime.of(15, 0), 1.0)
        val bp = (0..6).map { Bp("c$it", today.minusDays(it.toLong()), LocalTime.of(8, 0), if (it < 2) 140 else 130, 80, 70) } +
            (7..13).map { Bp("o$it", today.minusDays(it.toLong()), LocalTime.of(8, 0), 124, 78, 70) }
        val k = Marker("k", "Marker K", "mmol/l", lo = 3.5, hi = 5.1)
        val g = Marker("g", "Marker G", "mg/dl", lo = 70.0, hi = 99.0)
        return s.copy(bp = bp, markers = listOf(k, g), labs = listOf(Lab("l1", today.minusDays(3), "k", 5.6), Lab("l2", today.minusDays(3), "g", 90.0)))
    }

    @Test fun `liczby z okresu i porownanie z poprzednim`() {
        val l = AiFacts.lines(state(), per, today, now)
        val adh = l.first { it.startsWith("Zgodność z planem") }
        assertTrue("71% zaplanowanych dawek (5 z 7)" in adh && "bez odhaczenia: 2" in adh, adh)
        assertTrue("poprzednie 7 dni (${plDate(today.minusDays(13))} – ${plDate(today.minusDays(7))}): 100% (−29 p.p.)" in adh, adh)
        val bp = l.first { it.startsWith("Ciśnienie") }
        // 2×140 + 5×130 = 930 / 7 ≈ 133; poprzednio 124
        assertTrue("średnio 133/80 mmHg z 7 pomiarów; na progu 135/85 lub powyżej: 2 (29%)" in bp, bp)
        assertTrue("124/78 mmHg z 7 pomiarów (zmiana +9/+2 mmHg)" in bp, bp)
        assertTrue(l.any { it == "Leki doraźne: 2 przyjęcia w okresie (Lek P: 2)." }, l.toString())
        assertTrue(l.any { it.startsWith("Terminy: Lek A: termin ważności opakowania za 3 dni") }, l.toString())
        assertEquals("Wyniki badań: ostatni wynik poza zakresem odniesienia w 1 z 2 parametrów (Marker K powyżej zakresu, ${plDate(today.minusDays(3))}).", l.first { it.startsWith("Wyniki") })
    }

    @Test fun `bez danych z poprzedniego okresu bez porownania, wylaczone czesci pominiete, sekcja w tekscie dla AI`() {
        val s = state().let { it.copy(bp = it.bp.filter { b -> b.id.startsWith("c") }) }
        val l = AiFacts.lines(s, per, today, now)
        assertTrue(l.first { it.startsWith("Ciśnienie") }.endsWith("(29%)."), "bez poprzednich pomiarów bez porównania")
        val off = AiFacts.lines(s, per, today, now, AiParts(bp = false, labs = false))
        assertTrue(off.none { it.startsWith("Ciśnienie") || it.startsWith("Wyniki") })
        val txt = AiReport.build(s, per, today, now, "test")
        assertTrue("## Najważniejsze liczby (policzone przez aplikację)" in txt)
        assertTrue("- `## Wnioski i plan`" in txt && "**Wnioski i plan:**" in txt)
        assertTrue(txt.indexOf("## Najważniejsze liczby") < txt.indexOf("## Leki aktualnie w planie"))
        assertEquals(Period(today.minusDays(13), today.minusDays(7)), AiFacts.previous(per))
    }
}
