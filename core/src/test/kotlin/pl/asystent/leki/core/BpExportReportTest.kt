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

    @Test fun `CSV eksportuje kolumny Zrodlo i Status urzadzenia bez rawHex i MAP`() {
        val csv = Csv.bp(sampleState())
        val lines = csv.trim().split("\r\n")
        assertEquals(3, lines.size)
        assertTrue(lines[0].endsWith(";Źródło;Status urządzenia"))
        assertTrue(lines[1].endsWith(";ręczny;"))
        assertTrue(lines[2].endsWith(";braun;0x0001"))
        assertFalse(csv.contains("1e 98"))
        assertFalse(csv.contains(";112;"))
    }

    @Test fun `raport dla lekarza i tekst dla AI maja komunikat o rytmie jako dana, bez MAP i bez rawHex`() {
        val s = sampleState()
        val per = Period(day.minusDays(1), day)

        val html = DoctorReport.html(s, per, day, now)
        assertTrue(html.contains(BpImport.IRREGULAR_HEARTBEAT_LABEL))
        assertTrue(html.contains("braun"))
        assertFalse(html.contains("1e 98"))
        assertFalse(html.contains("112")) // MAP nie trafia do raportu

        val ai = AiReport.build(s, per, day, now, "0.18.0-preview")
        assertTrue(ai.contains(BpImport.IRREGULAR_HEARTBEAT_LABEL))
        assertTrue(ai.contains("źródło: braun"))
        assertFalse(ai.contains("1e 98"))
        assertFalse(ai.contains("112"))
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
