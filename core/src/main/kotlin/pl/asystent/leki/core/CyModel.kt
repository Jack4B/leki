package pl.asystent.leki.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Typy wpisów dziennika cyklu; nazwy są częścią formatu zapisu i kopii, więc nie wolno ich zmieniać. */
object CyType {
    const val START = "period_start"
    const val END = "period_end"
    const val SEX = "sex"
    const val PROT = "protected"
    const val SOLO = "masturb"
    const val HIM = "him"
    const val LH = "lh"
    const val SPOT = "spotting"
    const val CLOT = "clot"
    const val FLOW = "flow"
    const val PAIN = "pain"
    const val PILL = "painkiller"
    const val TEST = "preg_test"
    const val NOTE = "note"
    /** Typy, którymi zarządza formularz dnia; pozostałe (np. z importu) zostają nietknięte. */
    val MANAGED = setOf(START, END, SEX, PROT, SOLO, HIM, LH, SPOT, CLOT, FLOW, PAIN, PILL, TEST, NOTE)
    /** Wpisy intymne: nie wpływają na raporty bez wyraźnego życzenia. */
    val INTIMATE = setOf(SEX, PROT, SOLO, HIM)
}

/** Tryb prognoz: zwykły, antykoncepcja hormonalna (bez prognoz płodności) albo ciąża, połóg i karmienie (bez żadnych prognoz). */
enum class CyMode(val id: String) { Normal("normal"), Hormonal("hormonal"), Pause("pause") }

data class CyEntry(
    val type: String, val date: LocalDate, val id: JsonPrimitive? = null, val value: JsonPrimitive? = null,
    val text: String? = null, val result: String? = null, val limits: Boolean = false,
) {
    /** Liczba z pola `value` (0, gdy jej nie ma albo to nie liczba). */
    val num: Double get() = value?.content?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
}

/** Ustawienia dziennika. Nieznane pola zostają w zapisie, bo całość jest trzymana jako [raw]. */
class CySettings(val raw: JsonObject = JsonObject(emptyMap())) {
    private fun str(k: String): String? = (raw[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
    val ageBand: String get() = str("ageBand") ?: DEFAULT_BAND
    val mode: CyMode get() = CyMode.entries.firstOrNull { it.id == str("mode") } ?: CyMode.Normal
    val lutealDays: Int get() = str("lutealDays")?.toDoubleOrNull()?.toInt()?.takeIf { it in 5..25 } ?: 14
    val averageCycleLength: Int get() = str("averageCycleLength")?.toDoubleOrNull()?.toInt()?.takeIf { it in 15..90 } ?: 29
    fun health(k: String): String = ((raw["health"] as? JsonObject)?.get(k) as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content ?: ""

    fun with(key: String, value: JsonElement): CySettings = CySettings(JsonObject(raw + (key to value)))
    fun withHealth(values: Map<String, String>): CySettings {
        val old = raw["health"] as? JsonObject ?: JsonObject(emptyMap())
        return with("health", JsonObject(old + values.mapValues { JsonPrimitive(it.value.trim()) }))
    }

    companion object {
        const val DEFAULT_BAND = "26-41"
        val BANDS = listOf("18-25", "26-41", "42-45", "46-50", "51+")
        fun bandLabel(b: String): String = if (b == "51+") "powyżej 50 lat" else "${b.replace('-', '–')} lat"
    }
}

/** Baza dziennika w postaci używanej przez ekrany. Zapis: [encode], odczyt: [parse]. */
class CyDb(val entries: List<CyEntry> = emptyList(), val cycles: JsonObject = JsonObject(emptyMap()), val settings: CySettings = CySettings()) {
    fun withEntries(e: List<CyEntry>) = CyDb(e, cycles, settings)
    fun withSettings(s: CySettings) = CyDb(entries, cycles, s)

    fun encode(): String {
        val list = entries.map { e ->
            val m = LinkedHashMap<String, JsonElement>()
            m["type"] = JsonPrimitive(e.type); m["date"] = JsonPrimitive(e.date.toString())
            e.id?.let { m["id"] = it }
            e.value?.let { m["value"] = it }
            e.text?.let { m["text"] = JsonPrimitive(it) }
            e.result?.let { m["result"] = JsonPrimitive(it) }
            if (e.limits) m["limits"] = JsonPrimitive(true)
            JsonObject(m)
        }
        return Json.encodeToString(JsonElement.serializer(), JsonObject(mapOf("entries" to JsonArray(list), "cycles" to cycles, "settings" to settings.raw)))
    }

    companion object {
        /** Baza z zapisu aplikacji; pusta, gdy tekst jest pusty. Wpisy bez daty lub typu są pomijane tak samo jak przy wczytywaniu pliku. */
        fun parse(text: String): CyDb {
            if (text.isBlank()) return CyDb()
            val inc = Cykl.readIncoming(text)
            val root = try { Json.parseToJsonElement(inc?.db ?: text) as? JsonObject } catch (e: Exception) { null } catch (e: StackOverflowError) { null }
            root ?: return CyDb()
            fun obj(k: String) = root[k] as? JsonObject ?: JsonObject(emptyMap())
            // sama lista ustawień (po usunięciu ostatniego wpisu) też jest poprawną bazą
            val list = if (inc == null) emptyList() else (root["entries"] as JsonArray).map { x ->
                val o = x as JsonObject
                fun s(k: String) = (o[k] as? JsonPrimitive)?.content
                CyEntry(s("type")!!, LocalDate.parse(s("date")!!), o["id"] as? JsonPrimitive, o["value"] as? JsonPrimitive, s("text"), s("result"), s("limits") == "true")
            }
            return CyDb(list, obj("cycles"), CySettings(obj("settings")))
        }
    }
}

/** Co jest zapisane w danym dniu (do kafelków, kalendarza i formularza). */
data class CyDay(
    val start: Boolean = false, val end: Boolean = false, val sex: Boolean = false, val prot: Boolean = false,
    val solo: Boolean = false, val soloType: String = CyType.HIM, val spot: Boolean = false, val clot: Boolean = false, val lh: Boolean = false,
    val flow: Int = 0, val pain: Int = 0, val limits: Boolean = false, val test: String = "", val note: String = "", val pill: String = "",
) {
    val isEmpty: Boolean get() = this == CyDay(soloType = soloType)
    fun has(type: String): Boolean = when (type) {
        CyType.START -> start; CyType.END -> end; CyType.SEX -> sex; CyType.PROT -> prot; CyType.HIM, CyType.SOLO -> solo
        CyType.SPOT -> spot; CyType.CLOT -> clot; CyType.LH -> lh; else -> false
    }
}

object CyLog {
    private fun prim(v: Int) = JsonPrimitive(v)

    fun day(entries: List<CyEntry>, date: LocalDate): CyDay = dayOf(entries.filter { it.date == date })

    /** [day] dla listy wpisów jednego dnia. */
    fun dayOf(list: List<CyEntry>): CyDay {
        var f = CyDay()
        for (e in list) f = when (e.type) {
            CyType.START -> f.copy(start = true)
            CyType.END -> f.copy(end = true)
            CyType.SEX -> f.copy(sex = true)
            CyType.PROT -> f.copy(prot = true)
            CyType.SOLO -> f.copy(solo = true, soloType = CyType.SOLO)
            CyType.HIM -> f.copy(solo = true, soloType = CyType.HIM)
            CyType.SPOT -> f.copy(spot = true)
            CyType.CLOT -> f.copy(clot = true)
            CyType.LH -> f.copy(lh = e.result != "neg")
            CyType.FLOW -> f.copy(flow = e.num.toInt())
            CyType.PAIN -> f.copy(pain = e.num.toInt(), limits = e.limits)
            CyType.TEST -> f.copy(test = e.result ?: "")
            CyType.NOTE -> f.copy(note = e.text ?: "")
            CyType.PILL -> f.copy(pill = e.text ?: "")
            else -> f
        }
        return f
    }

    /** Przełącza jeden znacznik dnia (szybkie kafelki). „Zabezpieczenie” dopisuje stosunek, a usunięcie stosunku usuwa też zabezpieczenie. */
    fun toggle(entries: List<CyEntry>, date: LocalDate, type: String): List<CyEntry> {
        val group = if (type == CyType.HIM) setOf(CyType.HIM, CyType.SOLO) else setOf(type)
        fun has(g: Set<String>) = entries.any { it.date == date && it.type in g }
        if (has(group)) {
            val drop = if (type == CyType.SEX) group + CyType.PROT else group
            return entries.filterNot { it.date == date && it.type in drop }
        }
        val out = entries + CyEntry(type, date, result = if (type == CyType.LH) "pos" else null)
        return if (type == CyType.PROT && !has(setOf(CyType.SEX))) out + CyEntry(CyType.SEX, date) else out
    }

    /** Zapis pełnego formularza dnia; wpisy nieznanych typów zostają. */
    fun save(entries: List<CyEntry>, date: LocalDate, f: CyDay): List<CyEntry> {
        val out = ArrayList(entries.filterNot { it.date == date && it.type in CyType.MANAGED })
        fun add(on: Boolean, type: String) { if (on) out.add(CyEntry(type, date)) }
        add(f.start, CyType.START); add(f.end, CyType.END); add(f.spot, CyType.SPOT); add(f.clot, CyType.CLOT)
        add(f.sex || f.prot, CyType.SEX); add(f.prot, CyType.PROT)
        add(f.solo, f.soloType)
        if (f.lh) out.add(CyEntry(CyType.LH, date, result = "pos"))
        if (f.flow > 0) out.add(CyEntry(CyType.FLOW, date, value = prim(f.flow)))
        if (f.pain > 0) out.add(CyEntry(CyType.PAIN, date, value = prim(f.pain), limits = f.limits))
        if (f.pill.isNotBlank()) out.add(CyEntry(CyType.PILL, date, text = f.pill.trim()))
        if (f.test.isNotEmpty()) out.add(CyEntry(CyType.TEST, date, result = f.test))
        if (f.note.isNotBlank()) out.add(CyEntry(CyType.NOTE, date, text = f.note.trim()))
        return out
    }
}

// ---------- historia okresów ----------

/** Krwawienie od [start] do [last]; [end] tylko wtedy, gdy koniec okresu jest zapisany. */
data class CyEpisode(val start: LocalDate, val end: LocalDate?, val next: LocalDate?, val last: LocalDate, val days: Int?)
data class CyCycle(val start: LocalDate, val end: LocalDate, val days: Int, val bleed: Int?)
class CyHistory(
    val starts: List<LocalDate>, val eps: List<CyEpisode>, val cycles: List<CyCycle>, val bleed: Set<LocalDate>, val bleedLen: Int,
) {
    val lastStart: LocalDate? get() = starts.lastOrNull()

    companion object {
        /** Najkrótszy możliwy cykl: dwa „starty” bliżej niż 15 dni to zwykle podwójny wpis (liczony jest pierwszy). */
        const val MIN_CYCLE = 15
        const val MAX_CYCLE = 90

        fun of(entries: List<CyEntry>): CyHistory {
            fun dates(type: String) = entries.filter { it.type == type }.map { it.date }.distinct().sorted()
            val starts = ArrayList<LocalDate>()
            for (d in dates(CyType.START)) if (starts.isEmpty() || dd(starts.last(), d) >= MIN_CYCLE) starts.add(d)
            val ends = dates(CyType.END)
            // koniec okresu należy do startu tylko wtedy, gdy wypada przed następnym startem
            val raw = starts.mapIndexed { i, s ->
                val next = starts.getOrNull(i + 1)
                val end = ends.firstOrNull { it >= s && (next == null || it < next) }
                CyEpisode(s, end, next, end ?: s, end?.let { dd(s, it) + 1 })
            }
            val known = raw.mapNotNull { it.days }
            val len = if (known.isEmpty()) 5 else Math.round(known.average()).toInt().coerceIn(3, 8)
            val bleed = LinkedHashSet<LocalDate>()
            val eps = raw.map { e ->
                var last = e.end ?: e.start.plusDays(len - 1L)
                if (e.next != null && last >= e.next) last = e.next.minusDays(1)
                var d = e.start
                while (d <= last) { bleed.add(d); d = d.plusDays(1) }
                e.copy(last = last)
            }
            val cycles = starts.zipWithNext().mapIndexedNotNull { i, (a, b) ->
                dd(a, b).takeIf { it in MIN_CYCLE..MAX_CYCLE }?.let { CyCycle(a, b, it, eps[i].days) }
            }
            return CyHistory(starts, eps, cycles, bleed, len)
        }
    }
}

/** Liczba dni od [a] do [b]. */
internal fun dd(a: LocalDate, b: LocalDate): Int = ChronoUnit.DAYS.between(a, b).toInt()

internal object CyStat {
    fun median(a: List<Double>): Double {
        val s = a.sorted(); val m = s.size / 2
        return if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2
    }
    fun sd(a: List<Double>): Double { val m = a.average(); return Math.sqrt(a.map { (it - m) * (it - m) }.average()) }
    /** Theil–Sen: mediana nachyleń par punktów, odporna na wartości odstające; zwraca nachylenie i wartość początkową. */
    fun theilSen(y: List<Double>): Pair<Double, Double> {
        if (y.size < 2) return 0.0 to (y.firstOrNull() ?: 0.0)
        val slopes = ArrayList<Double>()
        for (i in y.indices) for (j in i + 1 until y.size) slopes.add((y[j] - y[i]) / (j - i))
        val slope = median(slopes)
        return slope to median(y.mapIndexed { i, v -> v - slope * i })
    }
}
