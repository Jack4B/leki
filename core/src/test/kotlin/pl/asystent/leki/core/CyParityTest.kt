package pl.asystent.leki.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Prognoza, ocena i raport dają to samo co dawny moduł TypeScript dla 80 wymyślonych, losowanych dzienników. Wyniki wzorca są zapisane w `cykl-parity.json`;
 * sam moduł usunięto w 0.42.1 (jest w historii gita). Reguły po kolei, z nazwami: [CyRulesTest].
 */
class CyParityTest {
    private val cases = Json.parseToJsonElement(javaClass.getResource("/fixtures/cykl-parity.json")!!.readText()).jsonArray.map { it.jsonObject }
    private fun JsonObject.s(k: String) = getValue(k).jsonPrimitive.content
    private fun JsonElement.orNull() = if (this is JsonNull) null else jsonPrimitive.content
    private fun JsonObject.list(k: String) = getValue(k).jsonArray.map { it.jsonPrimitive.content }
    private fun near(name: String, want: Double, got: Double, tol: Double) = assertTrue(abs(want - got) <= tol, "$name: miało być $want, jest $got")

    private fun each(f: (String, JsonObject, CyAnalysis) -> Unit) = cases.forEach { c -> f("dziennik ${c.s("n")}", c, CyAnalysis(CyDb.parse(c.s("db")), LocalDate.parse(c.s("today")))) }

    @Test fun historyAndForecast() = each { n, c, a ->
        assertEquals(c.s("cycleDay").toInt(), a.cycleDay, n); assertEquals(c.s("phase"), a.phase, n); assertEquals(c.s("bleedLen").toInt(), a.hist.bleedLen, n)
        assertEquals(c.list("cycles"), a.hist.cycles.map { "${it.start} ${it.days} ${it.bleed}" }, n)
        val p = a.pred; val w = c.getValue("pred").jsonArray
        assertEquals(listOf(w[0].jsonPrimitive.int, w[1].jsonPrimitive.int, w[2].jsonPrimitive.int), listOf(p.lengthMedian, p.lengthLow, p.lengthHigh), n)
        near("$n odchylenie", w[3].jsonPrimitive.double, p.lengthSd, 1e-5)
        assertEquals(listOf(w[4].orNull(), w[5].orNull(), w[6].orNull(), w[7].orNull(), w[8].orNull(), w[9].orNull(), w[10].orNull(), w[11].orNull()), listOf(
            p.confidence.name.lowercase(), p.expectedOvulation?.toString(), p.lhUsed.toString(), p.overdueDays.toString(), p.noForecast.toString(), p.mode.id,
            p.nextRun?.let { "${it.from} ${it.to} ${it.peak}" }, p.calendar?.let { "${it.from} ${it.to} ${it.n} ${it.standardDays}" }), n)
        assertEquals(c.list("next"), p.nextPeriods.map { "${it.date} ${it.from} ${it.to}" }, n)
    }

    @Test fun everyDayOfTheCalendar() = each { n, c, a ->
        val from = LocalDate.parse(c.s("from")); val days = (0L until 180).map { a.info(from.plusDays(it)) }
        assertEquals(c.s("level"), days.joinToString("") { when (it.level) { CyLevel.High -> "H"; CyLevel.Mid -> "M"; CyLevel.Low -> "-" } }, n)
        assertEquals(c.s("bleed"), days.joinToString("") { if (it.bleed) "B" else if (it.predBleed) "p" else "-" }, n)
        assertEquals(c.s("marks"), days.joinToString("") { if (it.ovulation) "o" else if (it.lh) "l" else if (it.calendar) "c" else "-" }, n)
        val fert = c.s("fert").split(" ").map { it.ifEmpty { "0" }.toDouble() }
        assertEquals(180, fert.size, n)
        fert.forEachIndexed { i, f -> near("$n szansa, dzień $i", f, days[i].fertility, 6e-5) }
        near("$n okno", c.s("win").toDouble(), days.sumOf { it.window }, 2e-5)
    }

    @Test fun assessmentAndReport() = each { n, c, a ->
        val t = c.getValue("trend").jsonArray
        assertEquals(t[0].orNull(), a.trend.direction.name.lowercase(), n)
        near("$n nachylenie", t[1].jsonPrimitive.double, a.trend.slope, 1e-5)
        assertEquals(t[2] is JsonNull, a.trend.recent3 == null, n); assertEquals(t[3] is JsonNull, a.trend.prev3 == null, n)
        assertEquals(c.s("straw").replace("-", ""), a.straw.stage.name.lowercase(), n)
        val f = a.figo
        assertEquals(c.getValue("figo").jsonArray.map { it.jsonPrimitive.content }, listOf(f.freqOk, f.regOk, f.durOk, f.hmb, f.anemia, f.urgent, f.urgentWhy, f.nCycles).map { it.toString() }, n)
        assertEquals(c.s("brief"), a.brief(c.s("n").toInt() % 2 == 1), n)
    }

    @Test fun summariesOfEntries() = each { n, c, a ->
        val i = a.intimacy(); val w = c.getValue("intimacy").jsonArray.map { it.jsonPrimitive.int }     // sex, protected, unprotected, solo, pct, unprotectedAtRisk, atRiskTotal
        assertEquals(w, listOf(i.sex, i.secured, i.sex - i.secured, i.solo, i.pct, i.inWindowUnsecured, i.inWindow), n)
        assertEquals(c.list("months"), a.months().map { "${it.month} ${it.sex} ${it.solo} ${it.bleed}" }, n)
        assertEquals(c.list("lanes"), a.lanes().map { l -> "${l.start} ${l.length} ${l.open} ${l.bleed} ${l.win?.let { "${it.first},${it.last}" } ?: "-"} ${l.events.joinToString("/") { "${it.day}${if (it.prot) "z" else ""}" }} ${l.solo}" }, n)
    }

    @Test fun editingADay() = each { n, c, a ->
        val e = c.getValue("edit").jsonObject; val d = LocalDate.parse(e.s("date"))
        fun flat(l: List<CyEntry>) = l.map { x -> listOf(x.date, x.type, x.value?.content ?: "", x.text ?: "", x.result ?: "", if (x.limits) 1 else 0).joinToString("|") }.sorted()
        assertEquals(e.list("toggled").sorted(), flat(CyLog.toggle(a.db.entries, d, e.s("type"))), n)
        val f = e.getValue("form").jsonObject; val on = (f.getValue("toggles") as JsonArray).map { it.jsonPrimitive.content }.toSet()
        val form = CyDay(CyType.START in on, false, CyType.SEX in on, CyType.PROT in on, CyType.HIM in on, f.s("soloType"), false, CyType.CLOT in on, CyType.LH in on,
            f.s("flow").toInt(), f.s("pain").toInt(), f.getValue("limits").jsonPrimitive.boolean, f.s("test"), f.s("note"), f.s("pill"))
        assertEquals(e.list("saved").sorted(), flat(CyLog.save(a.db.entries, d, form)), n)
    }
}
