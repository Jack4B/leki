package pl.asystent.leki.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BpMedLinkTest {

    private val day = LocalDate.of(2030, 1, 15)

    private fun med(id: String, name: String, bpRelated: Boolean = false) = Med(
        id = id,
        name = name,
        phases = listOf(Phase(day.minusDays(5), mapOf("morning" to 1.0, "night" to 1.0), Defaults.allDow)),
        bpRelated = bpRelated,
    )

    @Test fun `granice okna plus minus 60 minut wlaczaja 60 i wykluczaja 61`() {
        val mA = med("a", "Lek A")
        val mB = med("b", "Lek B")
        val mC = med("c", "Lek C")
        val mD = med("d", "Lek D")
        val mE = med("e", "Lek E")
        val rec = DayRec(
            taken = setOf("a|morning", "b|morning", "c|morning", "d|morning", "e|morning"),
            times = mapOf(
                "a|morning" to LocalTime.of(7, 0),  // -60 min (w oknie)
                "b|morning" to LocalTime.of(6, 59), // -61 min (poza oknem)
                "c|morning" to LocalTime.of(8, 0),  // 0 min (w oknie)
                "d|morning" to LocalTime.of(9, 0),  // +60 min (w oknie)
                "e|morning" to LocalTime.of(9, 1),  // +61 min (poza oknem)
            ),
        )
        val s = AppState(created = day.minusDays(5), meds = listOf(mA, mB, mC, mD, mE), days = mapOf(day to rec))
        val bp = Bp("bp1", day, LocalTime.of(8, 0), 130, 82, 70, "rano")

        val linked = BpMedLink.find(s, bp)
        assertEquals(listOf("c", "a", "d"), linked.map { it.medId })
        assertEquals(0L, linked[0].deltaMinutes)
        assertEquals(-60L, linked[1].deltaMinutes)
        assertEquals(60L, linked[2].deltaMinutes)
    }

    @Test fun `leki z bpRelated sa sortowane na gorze niezaleznie od mniejszej roznicy czasu innego leku`() {
        val vitamin = med("vit", "Witamina D", bpRelated = false)
        val bpMed = med("ram", "Lek Ciśnieniowy", bpRelated = true)
        val rec = DayRec(
            taken = setOf("vit|morning", "ram|morning"),
            times = mapOf(
                "vit|morning" to LocalTime.of(8, 5),  // +5 min
                "ram|morning" to LocalTime.of(7, 15), // -45 min, ale bpRelated = true
            ),
        )
        val s = AppState(created = day.minusDays(5), meds = listOf(vitamin, bpMed), days = mapOf(day to rec))
        val bp = Bp("bp1", day, LocalTime.of(8, 0), 135, 85, 72, "rano")

        val linked = BpMedLink.find(s, bp)
        assertEquals(listOf("ram", "vit"), linked.map { it.medId })
        assertTrue(linked[0].bpRelated)
        assertFalse(linked[1].bpRelated)
        assertEquals("Lek Ciśnieniowy (45 min przed)", linked[0].shortLabel())
        assertEquals("Witamina D (5 min po)", linked[1].shortLabel())
    }

    @Test fun `okno dziala poprawnie przez polnoc`() {
        val m = med("m1", "Lek Nocny", bpRelated = true)
        val prevDay = day.minusDays(1)
        val s = AppState(
            created = prevDay.minusDays(2),
            meds = listOf(m),
            days = mapOf(
                prevDay to DayRec(taken = setOf("m1|night"), times = mapOf("m1|night" to LocalTime.of(23, 35))),
            ),
        )
        val bpAfterMidnight = Bp("bp1", day, LocalTime.of(0, 15), 128, 78, 66, "inne")
        val linked = BpMedLink.find(s, bpAfterMidnight)
        assertEquals(1, linked.size)
        assertEquals(-40L, linked.single().deltaMinutes)
    }

    @Test fun `pominiete lub nieodhaczone dawki bez wpisu w taken nie sa laczone`() {
        val m = med("m1", "Lek A", bpRelated = true)
        val s = AppState(
            created = day.minusDays(5),
            meds = listOf(m),
            days = mapOf(day to DayRec(taken = emptySet(), times = mapOf("m1|morning" to LocalTime.of(8, 0)))),
        )
        val bp = Bp("bp1", day, LocalTime.of(8, 10), 125, 80)
        assertTrue(BpMedLink.find(s, bp).isEmpty())
    }

    @Test fun `Med bpRelated przetrwa kopie v3 i jest pomijane w JSON gdy false`() {
        val mNormal = med("m1", "Zwykły", bpRelated = false)
        val mBp = med("m2", "Ciśnieniowy", bpRelated = true)
        val s = AppState(created = day, meds = listOf(mNormal, mBp))
        val json = Backup.export(s)
        val medsArr = ((Json.parseToJsonElement(json) as JsonObject)["data"] as JsonObject)["meds"] as JsonArray
        assertTrue("bpRelated" !in (medsArr[0] as JsonObject))
        assertTrue("bpRelated" in (medsArr[1] as JsonObject))

        val back = Backup.parseState(json)
        assertFalse(back.med("m1")!!.bpRelated)
        assertTrue(back.med("m2")!!.bpRelated)
    }

    @Test fun `dawka z pory nocnej odhaczona po polnocy laczy sie z pomiarem z nastepnego dnia`() {
        val prevDay = day.minusDays(1)
        val nightSlot = Slot("night", "Na noc", LocalTime.of(23, 30))
        val m = med("m1", "Lek Nocny", bpRelated = true)
        val s = AppState(
            created = prevDay.minusDays(2),
            slots = listOf(nightSlot),
            meds = listOf(m),
            days = mapOf(
                prevDay to DayRec(taken = setOf("m1|night"), times = mapOf("m1|night" to LocalTime.of(0, 15))),
            ),
        )
        val bpNextDay = Bp("bp1", day, LocalTime.of(0, 30), 130, 80, 68, "inne")
        val linked = BpMedLink.find(s, bpNextDay)
        assertEquals(1, linked.size)
        assertEquals(day, linked.single().takenDate)
        assertEquals(-15L, linked.single().deltaMinutes)
        assertTrue("±30 min" in BpMedLink.summaryText(linked, windowMinutes = 30))
    }
}
