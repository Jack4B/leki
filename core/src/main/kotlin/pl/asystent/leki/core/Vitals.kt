package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Inne parametry z zegarka odczytywane z Health Connect (oprócz tętna, patrz [HrDay]). [valid]: zakres przyjmowanych odczytów (poza nim błąd
 * czujnika lub zapisu); [lowBelow]: próg, poniżej którego odczyty są liczone osobno (tylko saturacja: opis liczby odczytów, nie ocena).
 */
enum class VitalKind(val id: String, val label: String, val unit: String, val valid: ClosedFloatingPointRange<Double>, val lowBelow: Double? = null) {
    Spo2("spo2", "Saturacja (SpO₂)", "%", 70.0..100.0, 90.0),
    Hrv("hrv", "Zmienność rytmu serca (HRV, RMSSD)", "ms", 1.0..300.0),
    Resp("resp", "Częstość oddechu", "/min", 4.0..60.0);

    companion object { fun of(id: String?): VitalKind? = values().firstOrNull { it.id == id } }
}

/** Dzienne podsumowanie jednego parametru z jednego źródła; [low]: liczba odczytów poniżej [VitalKind.lowBelow] (np. saturacja < 90%). */
data class VitalDay(val kind: VitalKind, val date: LocalDate, val source: String, val min: Double, val avg: Double, val max: Double, val n: Int, val low: Int = 0)

object Vitals {
    const val MAX_DAYS = 3 * HeartRate.MAX_DAYS

    /** Wartość zaokrąglona do 1 miejsca (zapis i raporty). */
    fun r1(v: Double): Double = Math.round(v * 10) / 10.0

    /** Liczenie dziennych podsumowań przyrostowo (odczyty stronami z Health Connect), osobno dla parametru, dnia i źródła. */
    class Accumulator {
        private class Cell(var min: Double = Double.MAX_VALUE, var max: Double = -Double.MAX_VALUE, var sum: Double = 0.0, var n: Int = 0, var low: Int = 0)
        private val cells = HashMap<Triple<VitalKind, LocalDate, String>, Cell>()

        fun add(kind: VitalKind, time: LocalDateTime, value: Double, source: String) {
            if (value.isNaN() || value !in kind.valid) return
            val c = cells.getOrPut(Triple(kind, time.toLocalDate(), source)) { Cell() }
            if (value < c.min) c.min = value
            if (value > c.max) c.max = value
            c.sum += value; c.n++
            if (kind.lowBelow != null && value < kind.lowBelow) c.low++
        }

        fun days(): List<VitalDay> = cells.map { (k, c) -> VitalDay(k.first, k.second, k.third, r1(c.min), r1(c.sum / c.n), r1(c.max), c.n, c.low) }
            .sortedWith(compareBy({ it.kind.ordinal }, { it.date }, { it.source }))
    }

    /** Dołącza świeże podsumowania: ten sam parametr, dzień i źródło jest zastępowany, reszta zostaje. */
    fun merge(existing: List<VitalDay>, fresh: List<VitalDay>): List<VitalDay> {
        val keys = fresh.map { Triple(it.kind, it.date, it.source) }.toHashSet()
        return (existing.filter { Triple(it.kind, it.date, it.source) !in keys } + fresh)
            .sortedWith(compareBy({ it.kind.ordinal }, { it.date }, { it.source })).takeLast(MAX_DAYS)
    }

    /** Podsumowanie okresu dla parametru i źródła: dni, średnia ze średnich dziennych, skrajne wartości, suma odczytów poniżej progu. */
    data class Summary(val kind: VitalKind, val source: String, val days: Int, val avg: Double, val min: Double, val max: Double, val n: Int, val low: Int)

    fun summary(days: List<VitalDay>): List<Summary> = days.groupBy { it.kind to it.source }.map { (k, l) ->
        Summary(k.first, k.second, l.size, r1(l.map { it.avg }.average()), l.minOf { it.min }, l.maxOf { it.max }, l.sumOf { it.n }, l.sumOf { it.low })
    }.sortedWith(compareBy({ it.kind.ordinal }, { HeartRate.sourceLabel(it.source) }))

    fun inPeriod(s: AppState, per: Period): List<VitalDay> = s.vitals.filter { it.date >= per.from && it.date <= per.to }

    /** Liczba w zapisie polskim (przecinek, bez zbędnego „,0”). */
    fun fmt(v: Double): String = lnum(r1(v))

    /** Jedno zdanie podsumowania parametru (karta, raporty). */
    fun line(x: Summary): String {
        val u = x.kind.unit
        val sep = if (u.startsWith("/")) "" else " "
        return "${x.days} ${plN(x.days, "dzień", "dni", "dni")}, średnio ${fmt(x.avg)}$sep$u (najniżej ${fmt(x.min)}, najwyżej ${fmt(x.max)})" +
            (if (x.kind.lowBelow != null && x.low > 0) ", odczyty poniżej ${fmt(x.kind.lowBelow)}$sep$u: ${x.low} z ${x.n}" else "")
    }

    const val NOTE = "Parametry z zegarka są orientacyjne: zegarek nie jest urządzeniem do rozpoznawania bezdechu ani chorób serca. Spadki saturacji w nocy i inne odchylenia to informacja do omówienia z lekarzem, nie ocena."

    /** Część raportu dla lekarza (po tętnie z zegarka); pusta bez danych w okresie. */
    fun reportHtml(s: AppState, per: Period): String {
        val days = inPeriod(s, per)
        if (days.isEmpty()) return ""
        val h = StringBuilder("<h4>Inne parametry z zegarka</h4>")
        val rows = summary(days).map { x ->
            "<tr><td>${esc(x.kind.label)}</td><td>${esc(HeartRate.sourceLabel(x.source))}</td><td>${esc(line(x))}</td></tr>"
        }
        h.append(DoctorReport.printTable(listOf("Parametr", "Źródło", "Okres"), rows, "margin-top:8px"))
        h.append("<p class=\"muted\" style=\"margin:6px 0 0\">").append(esc(NOTE)).append("</p>")
        return h.toString()
    }

    /** Część tekstu dla AI (po tętnie z zegarka); null bez danych. */
    fun aiLines(s: AppState, per: Period): List<String>? {
        val days = inPeriod(s, per)
        if (days.isEmpty()) return null
        val out = arrayListOf("### Inne parametry z zegarka (podsumowania dzienne z Health Connect)", "")
        summary(days).forEach { x -> out.add("- ${x.kind.label}, ${HeartRate.sourceLabel(x.source)}: ${line(x)}.") }
        out.add("- Uwaga: $NOTE")
        val spo2 = days.filter { it.kind == VitalKind.Spo2 }.takeLast(HeartRate.TABLE_DAYS)
        if (spo2.isNotEmpty()) {
            out.add("")
            out.add("| Data | SpO₂ najniżej | SpO₂ średnio | Odczyty < 90% | Źródło |")
            out.add("|---|---|---|---|---|")
            spo2.forEach { d -> out.add("| ${plDate(d.date)} | ${fmt(d.min)} | ${fmt(d.avg)} | ${d.low} z ${d.n} | ${HeartRate.sourceLabel(d.source)} |") }
        }
        return out
    }
}

/** Dołącza dzienne podsumowania innych parametrów z zegarka (patrz [Vitals.merge]). */
fun AppState.mergeVitals(fresh: List<VitalDay>): AppState {
    val f = fresh.filter { it.source !in watchIgnored }
    return if (f.isEmpty()) this else copy(vitals = Vitals.merge(vitals, f))
}
