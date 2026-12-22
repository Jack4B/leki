package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Strona „w skrócie” i układ oszczędny raportu dla lekarza (dane zmyślone). */
class ReportSummaryTest {
    private val today = LocalDate.of(2030, 11, 30)
    private val now = today.atTime(20, 30)
    private val per = Period(LocalDate.of(2030, 11, 1), today)
    private val change = LocalDate.of(2030, 11, 12)
    private val start = LocalDate.of(2030, 8, 1)
    private val all = (0..6).toList()
    private val slots = listOf(Slot("r", "Rano", LocalTime.of(8, 0)), Slot("w", "Wieczór", LocalTime.of(20, 0)))

    private fun med(id: String, name: String, vararg ph: Phase) = Med(id, name, "", phases = ph.toList())
    private fun bp(d: LocalDate, sys: Int, dia: Int, ctx: String = "rano", h: Int = 8, status: Int? = null) = Bp("$d$ctx$h$sys", d, LocalTime.of(h, 0), sys, dia, 70, ctx, statusRaw = status)

    private val base: AppState = run {
        val a = med("a", "Lek A", Phase(start, mapOf("r" to 1.0), all), Phase(change, mapOf("r" to 1.0, "w" to 1.0), all))
        val b = med("b", "Lek B", Phase(start, mapOf("r" to 2.0), all))
        val days = dayList(LocalDate.of(2030, 10, 2), today).associateWith { d ->
            DayRec(taken = (listOf("a|r", "b|r") + if (d >= change) listOf("a|w") else emptyList()).toSet())
        }.toMutableMap()
        days[LocalDate.of(2030, 11, 5)] = DayRec(taken = setOf("a|r"), skipped = mapOf("b|r" to Skipped("zapomniane")))
        days[LocalDate.of(2030, 11, 6)] = DayRec(taken = setOf("a|r"))
        AppState(
            patient = "Jan Testowy", created = start, slots = slots, meds = listOf(a, b), days = days,
            bp = dayList(LocalDate.of(2030, 10, 2), today).map { bp(it, if (it < change) 145 else 125, if (it < change) 90 else 78) },
            markers = listOf(Marker("na", "Sód", "mmol/l", 136.0, 146.0), Marker("ldl", "LDL", "mg/dl", null, 115.0), Marker("k", "Potas", "mmol/l", 3.5, 5.1)),
            labs = listOf(
                Lab("1", LocalDate.of(2030, 7, 9), "na", 135.0), Lab("2", LocalDate.of(2030, 11, 15), "na", 134.0),
                Lab("3", LocalDate.of(2030, 7, 9), "ldl", 110.0), Lab("4", LocalDate.of(2030, 11, 15), "ldl", 121.0), Lab("5", LocalDate.of(2030, 11, 15), "k", 4.2),
            ),
        )
    }

    private fun AppState.rp(f: (ReportParts) -> ReportParts) = copy(settings = settings.copy(rp = f(settings.rp)))
    private fun AppState.facts(p: Period = per) = ReportSummary.facts(this, p, today, now).map { it.second.replace(Regex("<[^>]*>"), "") }
    private fun AppState.compact(p: Period = per) = ReportCompact.html(this, p, today, now)

    @Test fun `wybor strony w skrocie i ukladu, a bez nich raport jest dokladnie taki jak dotad`() {
        val both = DoctorReport.build(base, per, today, now)
        assertTrue(both.startsWith("<section class=\"pg1\">") && "Ciśnienie i dawki dzień po dniu" in both)
        assertEquals(DoctorReport.html(base, per, today, now), DoctorReport.build(base.rp { it.copy(summary = false, compact = false) }, per, today, now))
        val full = DoctorReport.build(base.rp { it.copy(compact = false) }, per, today, now)
        assertTrue("class=\"pg1\"" in full && full.endsWith(DoctorReport.html(base, per, today, now)))
        val none = base.rp { ReportParts(bp = false, labs = false, meds = false, plan = false, events = false, analysis = false, ecg = false) }
        assertTrue("Nie wybrano żadnych sekcji" in DoctorReport.build(none, per, today, now))
        assertFalse("class=\"pg1\"" in DoctorReport.build(none, per, today, now))
    }

    @Test fun `ustawienia ukladu w kopii tylko gdy inne niz domyslne`() {
        val txt = Backup.serialize(base)
        assertFalse("\"summary\"" in txt || "\"compact\"" in txt)
        val off = base.rp { it.copy(summary = false, compact = false) }
        val back = Backup.parseState(Backup.serialize(off)).settings.rp
        assertEquals(false to false, back.summary to back.compact)
        assertEquals(true to true, Backup.parseState(txt).settings.rp.let { it.summary to it.compact })
    }

    @Test fun `cztery liczby z poprzednim okresem`() {
        val t = ReportSummary.tiles(base, per, today, now)
        assertEquals(listOf("132/82", "37%", "97%", "2 z 3"), t.map { it.value })
        assertEquals(listOf("poprzednio 145/90", "poprzednio 100%", "poprzednio 100%", "ostatnie z 15.11.2030"), t.map { it.sub })
        // bez poprzedniego okresu: z ilu
        val fresh = ReportSummary.tiles(base.copy(bp = base.bp.filter { it.date >= per.from }), per, today, now)
        assertEquals(listOf("z 30 pomiarów", "11 z 30"), fresh.take(2).map { it.sub })
        // 100% tylko przy komplecie, 0% tylko przy zerze
        assertEquals(listOf(99, 1, 100, 0, 0), listOf(999 to 1000, 1 to 1000, 5 to 5, 0 to 5, 0 to 0).map { ReportFacts.pct(it.first, it.second) })
        // ukryty moduł i niewybrane sekcje nie zostawiają pustych pól
        assertEquals(1, ReportSummary.tiles(base.copy(settings = base.settings.copy(bpOn = false, labsOn = false)), per, today, now).size)
        assertTrue(ReportSummary.tiles(AppState(created = today), per, today, now).isEmpty())
    }

    @Test fun `najwazniejsze fakty z wynikami, zmiana dawki i dawkami`() {
        val f = base.facts()
        assertEquals("Sód 134 mmol/l (15.11.2030), poniżej zakresu 136-146, drugi raz z rzędu, poprzednio 135", f[0])
        assertEquals("LDL 121 mg/dl (15.11.2030), powyżej zakresu do 115, poprzednio 110 (09.07.2030)", f[1])
        assertEquals("Lek A od 12.11 także wieczorem 1 tabl.: ciśnienie średnio 145/90 przed zmianą, 125/78 od 16.11", f[2])
        assertEquals("Dawki: 1 pominięta, 1 bez odhaczenia (z 79)", f[3])
        // za mało pomiarów po jednej stronie: bez średnich
        assertFalse(base.copy(bp = base.bp.filter { it.date < change.plusDays(6) }).facts().any { "średnio" in it })
        // bez części o ciśnieniu nie ma też średnich przy zmianie dawki
        assertFalse(base.rp { it.copy(bp = false) }.facts().any { "średnio" in it })
        assertTrue("wszystkie zaplanowane odhaczone" in base.facts(Period(LocalDate.of(2030, 11, 20), today)).last())
    }

    @Test fun `bardzo wysokie, bardzo niskie i nieregularny rytm sa na gorze listy i w szczegolach`() {
        val s = base.copy(bp = base.bp + bp(LocalDate.of(2030, 11, 20), 184, 112, "inne", 15, 1) + bp(LocalDate.of(2030, 11, 21), 84, 48, "inne", 15))
        val f = s.facts()
        assertEquals("Bardzo wysokie ciśnienie (od 180/110): 1 pomiar, najwyższy 184/112 (20.11, 15:00)", f[0])
        assertEquals("Bardzo niskie ciśnienie (poniżej 90/50): 1 pomiar, najniższy 84/48 (21.11, 15:00)", f[1])
        assertTrue("1 z 32 pomiarów" in f[2])
        val c = s.compact()
        assertTrue("20.11 15:00 <b>184/112</b>" in c && "21.11 15:00 <b>84/48</b>" in c && "Wykryto nieregularny rytm" in c, c)
        assertTrue("<th>Inne</th>" in c); assertFalse("<th>Inne</th>" in base.compact())
    }

    @Test fun `zmiany dawek opisane slowami, a leki z poczatku nie sa nowe`() {
        val d = LocalDate.of(2030, 11, 10)
        fun one(vararg m: Med) = ReportFacts.changes(base.copy(meds = m.toList()), per, today).map { "${shortDate(it.date)} ${it.med.name} ${it.text} | ${it.short}" }
        assertEquals(listOf("10.11 X rano 2 tabl. zamiast 1 | rano 2 zamiast 1"), one(med("x", "X", Phase(start, mapOf("r" to 1.0), all), Phase(d, mapOf("r" to 2.0), all))))
        assertEquals(listOf("10.11 X bez dawki wieczorem | bez dawki wieczorem"), one(med("x", "X", Phase(start, mapOf("r" to 1.0, "w" to 1.0), all), Phase(d, mapOf("r" to 1.0), all))))
        assertEquals(listOf("10.11 X także wieczorem 1 tabl., tylko Pn, Śr | zmiana dawki"), one(med("x", "X", Phase(start, mapOf("r" to 1.0), all), Phase(d, mapOf("r" to 1.0, "w" to 1.0), listOf(1, 3)))))
        assertEquals(listOf("10.11 X codziennie | codziennie"), one(med("x", "X", Phase(start, mapOf("r" to 1.0), listOf(1)), Phase(d, mapOf("r" to 1.0), all))))
        assertEquals(emptyList(), one(med("x", "X", Phase(d, mapOf("r" to 1.0), all))), "pierwsze leki w aplikacji nie są nowe")
        assertEquals(listOf("10.11 Y nowy lek, Rano 1 tabl. | nowy lek"), one(med("x", "X", Phase(start, mapOf("r" to 1.0), all)), med("y", "Y", Phase(d, mapOf("r" to 1.0), all))))
        assertEquals(listOf("11.11 X zakończony, ostatni dzień 10.11 | koniec"), one(med("x", "X", Phase(start, mapOf("r" to 1.0), all)).copy(end = d)))
        assertEquals("o porze „Po obiedzie”", ReportFacts.atSlot("Po obiedzie"))
        // zmiana z przyszłości i spoza okresu się nie liczy
        assertEquals(emptyList(), one(med("x", "X", Phase(start, mapOf("r" to 1.0), all), Phase(today.plusDays(1), mapOf("r" to 2.0), all))))
    }

    @Test fun `sasiednie zmiany nie mieszaja srednich`() {
        val d1 = LocalDate.of(2030, 11, 10); val d2 = LocalDate.of(2030, 11, 20)
        val list = dayList(per.from, today).map { bp(it, when { it < d1 -> 150; it < d2 -> 140; else -> 120 }, 80) }
        assertEquals("ciśnienie średnio 150/80 przed zmianą, 140/80 od 14.11", ReportFacts.aroundChange(list, d1, listOf(d1, d2)))
        assertEquals("ciśnienie średnio 140/80 przed zmianą, 120/80 od 24.11", ReportFacts.aroundChange(list, d2, listOf(d1, d2)))
    }

    @Test fun `strona w skrocie ma wykres z linia zmiany, leki i miejsce na notatki`() {
        val h = ReportSummary.html(base, per, today, now)
        assertTrue("1–30 listopada 2030" in h && "Notatki lekarza" in h && "nie zawiera oceny klinicznej" in h)
        assertEquals(1, Regex("class=\"ev\"").findAll(h).count())
        assertTrue(">12.11 Lek A także wieczorem</text>" in h)
        assertTrue("<th>Rano 8:00</th><th>Wieczór 20:00</th>" in h)
        assertTrue("„Poprzednio” to okres 02.10.2030–31.10.2030" in h)
        val html = ReportSummary.html(base.copy(patient = "<b>Jan</b>", meds = base.meds.map { it.copy(name = "<i>" + it.name) }), per, today, now)
        assertFalse("<b>Jan</b>" in html || "<i>Lek" in html, "nazwy są zabezpieczone")
        // podpisy bliskich zmian są w różnych rzędach, a przy prawym brzegu po lewej stronie linii
        val g = Trend.build(base.bp, per.from, per.to, 690f, 135, 85, fit = true, aggregate = true)!!
        val svg = Trend.svg(g, per.from, listOf(change to "pierwsza zmiana", change.plusDays(2) to "druga zmiana", today to "trzecia zmiana"))
        val y = Regex("class=\"evtx\" x=\"[^\"]+\" y=\"([^\"]+)\" text-anchor=\"(\\w+)\"").findAll(svg).map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertEquals(3, y.size); assertTrue(y[0].first != y[1].first); assertEquals("end", y[2].second)
        assertEquals(Trend.svg(g), Trend.svg(g, per.from, emptyList()))
    }

    @Test fun `duzo lekow i faktow miesci sie na stronie, a reszta jest dalej`() {
        val many = base.copy(
            meds = base.meds + (1..20).map { med("m$it", "Lek o dość długiej nazwie $it", Phase(start.plusDays(it.toLong()), mapOf("r" to 1.0), all)).copy(expires = today.plusDays(it.toLong())) },
        )
        val fit = ReportSummary.medsFit(many, per, today, now)
        assertTrue(fit in 3..12, "$fit")
        val h = ReportSummary.html(many, per, today, now)
        assertEquals(fit, Regex("<tr><th scope=\"row\">").findAll(h).count())
        assertTrue("Oraz ${22 - fit} " in h)
        assertEquals(ReportSummary.MAX_FACTS, ReportSummary.facts(many, per, today, now).size)
        val rest = many.compact()
        many.meds.forEach { assertTrue(">${it.name}<" in rest, it.name) }
        assertFalse("Leki, stan na" in base.compact(), "krótka lista jest tylko na pierwszej stronie")
        assertTrue("Leki, stan na" in base.rp { it.copy(summary = false) }.compact())
    }

    @Test fun `dzien po dniu bez utraty dni i odstepstw`() {
        val c = base.compact()
        dayList(per.from, per.to).forEach { assertTrue("<tr><td>${shortDate(it)}</td>" in c, "$it") }
        assertTrue("<b>1/2</b>" in c && "zapomniane: 05.11 Lek B (rano)" in c)
        assertTrue("Bez odhaczenia (1)</th><td>06.11 Lek B (rano)" in c)
        assertTrue("12.11 <b>Lek A</b> także wieczorem 1 tabl." in c)
        // pora, która jeszcze nie minęła, nie jest brakiem
        val morning = base.copy(days = base.days + (today to DayRec(taken = setOf("a|r", "b|r"))))
        val early = ReportCompact.html(morning, per, today, today.atTime(12, 0))
        assertTrue("Bez odhaczenia (1)" in early && "<td>2/2</td></tr></tbody>" in early)
        // kilka pomiarów w jednej porze: średnia z liczbą i trójkąt, gdy choć jeden był na progu
        val two = base.copy(bp = base.bp + bp(today, 137, 80, "rano", 9)).compact()
        assertTrue("<b>131/79<small> ×2</small></b> ${ReportFacts.tri(true)}" in two && "średnia z dwóch pomiarów" in two)
    }

    @Test fun `dlugi okres ma zestawienie tygodniowe z dawkami, a duzo pominiec jest policzonych`() {
        val p = Period(LocalDate.of(2030, 9, 2), today)
        val c = base.copy(days = base.days.mapValues { it.value.copy(taken = it.value.taken - "b|r") }).compact(p)
        assertTrue("tydzień po tygodniu" in c && "zestawienie tygodniowe" in c)
        assertTrue("Lek B: 90 razy" in c || "Lek B: 89 razy" in c, c.substringAfter("Bez odhaczenia").take(200))
        assertTrue("<td>02.09.2030</td><td>0</td>" in c, "tydzień bez pomiarów, ale z lekami, zostaje")
        assertTrue("miesiąc po miesiącu" in base.compact(Period(LocalDate.of(2030, 1, 1), today)))
    }

    @Test fun `badania w jednej tabeli z trojkatami, starsze wyniki osobno`() {
        val c = base.compact()
        assertTrue("<th>09.07.30</th><th>15.11.30</th>" in c)
        assertTrue("<b>134</b> ${ReportFacts.tri(false)}" in c && "<b>121</b> ${ReportFacts.tri(true)}" in c && "<td>4,2</td>" in c)
        assertEquals(2, Regex("class=\"spark\"").findAll(c).count(), "przebieg tylko przy co najmniej dwóch wynikach")
        val dates = (1..6).map { LocalDate.of(2030, 5 + it, 1) }
        val old = base.copy(labs = listOf(Lab("o", LocalDate.of(2029, 3, 2), "k", 5.6)) + dates.mapIndexed { i, d -> Lab("n$i", d, "na", 140.0) }).compact()
        assertTrue("Wcześniejsze: Potas <b>5,6</b> ${ReportFacts.tri(true)} mmol/l (02.03.2029)" in old)
        assertFalse("Wcześniejsze" in base.rp { it.copy(labsPeriod = true) }.compact())
        assertFalse("09.07.30" in base.rp { it.copy(labsPeriod = true) }.compact())
        assertFalse("Badania" in base.copy(settings = base.settings.copy(labsOn = false)).compact())
    }

    @Test fun `opis okresu po polsku`() {
        assertEquals("1–30 listopada 2030", ReportFacts.periodText(per))
        assertEquals("15 października – 14 listopada 2030", ReportFacts.periodText(Period(LocalDate.of(2030, 10, 15), LocalDate.of(2030, 11, 14))))
        assertEquals("20 grudnia 2030 – 3 stycznia 2031", ReportFacts.periodText(Period(LocalDate.of(2030, 12, 20), LocalDate.of(2031, 1, 3))))
        assertEquals("30 listopada 2030", ReportFacts.periodText(Period(today, today)))
    }
}
