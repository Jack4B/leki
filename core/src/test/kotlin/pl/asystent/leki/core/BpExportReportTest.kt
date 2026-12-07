package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BpExportReportTest {

    private val day = LocalDate.of(2030, 1, 15)
    private val now = LocalDateTime.of(2030, 1, 15, 12, 0)

    private fun sampleState(): AppState {
        val manual = Bp("m1", day, LocalTime.of(7, 30), 124, 78, 65, "rano", "spokojnie")
        val braun = Bp(
            id = "b1",
            date = day,
            time = LocalTime.of(8, 10),
            sys = 152,
            dia = 96,
            pulse = 72,
            ctx = "rano",
            note = "po kawie",
            source = "braun",
            map = 112,
            deviceId = "AA:BB:CC:DD:EE:FF",
            deviceUser = 0,
            statusRaw = 0x0001,
            rawHex = "1e 98 00 60 00 70 00 ee 07 01 0f 08 0a 00 48 00 00 01 00",
            originKey = "AA:BB:CC:DD:EE:FF|0|2030-01-15T08:10|152|96|72",
        )
        return AppState(created = day.minusDays(2), bp = listOf(manual, braun))
    }

    @Test fun `CSV eksportuje kolumny Zrodlo, Status urzadzenia i Nieregularny rytm bez rawHex i MAP`() {
        val csv = Csv.bp(sampleState())
        val lines = csv.trim().split("\r\n")
        assertEquals(3, lines.size)
        assertTrue(lines[0].endsWith(";Źródło;Status urządzenia;Nieregularny rytm (urządzenie)"))
        assertTrue(lines[1].endsWith(";ręczny;;"))
        assertTrue(lines[2].endsWith(";braun;0x0001;tak"))
        assertFalse(csv.contains("1e 98"))
        assertFalse(csv.contains(";112;"))
    }

    @Test fun `raport dla lekarza i tekst dla AI maja komunikat o rytmie jako dana, bez MAP i bez rawHex`() {
        val s = sampleState()
        val per = Period(day.minusDays(1), day)

        val html = DoctorReport.html(s, per, day, now)
        assertTrue(html.contains(BpImport.IRREGULAR_HEARTBEAT_LABEL))
        assertTrue(html.contains("Braun (A)"))
        assertFalse(html.contains("1e 98"))
        assertFalse(html.contains("112")) // MAP nie trafia do raportu

        val ai = AiReport.build(s, per, day, now, "0.18.0-preview")
        assertTrue(ai.contains(BpImport.IRREGULAR_HEARTBEAT_LABEL))
        assertTrue(ai.contains("źródło: Braun (A)"))
        assertFalse(ai.contains("1e 98"))
        assertFalse(ai.contains("112"))
    }

    @Test fun `dlugi okres ponad 45 dni zachowuje podsumowanie nieregularnego rytmu i nie rozciaga SVG BP`() {
        val bpList = (0 until 130).map { i ->
            Bp(
                id = "b$i",
                date = day.minusDays((129 - i).toLong()),
                time = LocalTime.of(8, 0),
                sys = 130,
                dia = 82,
                pulse = 70,
                source = "braun",
                statusRaw = if (i == 0 || i == 50) 0x0001 else 0x0000,
            )
        }
        val s = AppState(created = day.minusDays(140), bp = bpList)
        val per = Period(day.minusDays(129), day)
        val html = DoctorReport.html(s, per, day, now)
        assertTrue(html.contains("2 z 130"), "podsumowanie nieregularnego rytmu widoczne także powyżej 45 dni")
        // Każdy segment SVG dla okresu 130 dni ma szerokość ~720-760 px, nie ~1250 px
        val widths = Regex("""viewBox="0 0 (\d+(?:\.\d+)?) """).findAll(html).map { it.groupValues[1].toDouble() }.toList()
        assertTrue(widths.isNotEmpty() && widths.all { it <= 780.0 }, "szerokości segmentów BP powinny mieścić się w szerokości strony: $widths")
    }

    @Test fun `Markdown obsluguje ulamki frac, nawiasy LaTeX i chroni inline code`() {
        assertEquals("Dawka: 1/2 tabletki", Markdown.cleanLatex("Dawka: \$\\frac{1}{2}\$ tabletki"))
        assertEquals("Potas: 4,2 mmol/l", Markdown.cleanLatex("Potas: \\(4{,}2\\text{ mmol/l}\\)"))
        assertEquals("Średnia: 120/80", Markdown.cleanLatex("Średnia: \\[\\frac{120}{80}\\]"))
        val html = Markdown.toHtml("Użyj `a * b` oraz `[WYSOKIE]` i **ważne**.")
        assertTrue("<code>a * b</code>" in html)
        assertTrue("<code>[WYSOKIE]</code>" in html)
        assertTrue("<b>ważne</b>" in html)
    }

    @Test fun `alert po synchronizacji wyzwala sie tylko dla bardzo wysokiego lub bardzo niskiego w ciagu 24h`() {
        val normal = Bp("1", day, LocalTime.of(10, 0), 130, 82, 70, "rano", source = "braun")
        val elevated = Bp("2", day, LocalTime.of(10, 5), 155, 95, 74, "rano", source = "braun")
        val veryHigh = Bp("3", day, LocalTime.of(10, 10), 182, 102, 80, "rano", source = "braun")
        val veryLow = Bp("4", day, LocalTime.of(10, 15), 86, 54, 62, "rano", source = "braun")
        val oldVeryHigh = Bp("5", day.minusDays(2), LocalTime.of(9, 0), 190, 115, 85, "rano", source = "braun")

        assertEquals(BpSyncAlertKind.NONE, BpImport.safetyAlertForSync(listOf(normal, elevated), now))
        assertEquals(BpSyncAlertKind.NONE, BpImport.safetyAlertForSync(listOf(oldVeryHigh), now))
        assertEquals(BpSyncAlertKind.VERY_LOW, BpImport.safetyAlertForSync(listOf(normal, veryLow), now))
        assertEquals(BpSyncAlertKind.VERY_HIGH, BpImport.safetyAlertForSync(listOf(veryLow, veryHigh), now))
    }
}
