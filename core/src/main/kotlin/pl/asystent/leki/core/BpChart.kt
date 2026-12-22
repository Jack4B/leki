package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToInt

/** Treść dymka przy celowniku: kiedy ([head]), wartość ([value] z dopiskiem [unit]) i wiersze pod spodem ([lines]). */
data class ChartTip(val head: String, val value: String, val unit: String = "", val lines: List<String> = emptyList()) {
    /** Jednym zdaniem, dla czytnika ekranu. */
    val spoken: String get() = (listOf(head, "$value $unit".trim()) + lines).filter { it.isNotEmpty() }.joinToString(", ")
}

/** Punkt wykresu interaktywnego: położenie [x] (minuty od 1970-01-01), zakres [lo]..[hi], wartość główna [mid], dymek i wyróżnienie [flag]. */
data class ChartPt(val x: Double, val lo: Double, val mid: Double, val hi: Double, val tip: ChartTip, val flag: Boolean = false)

/** Poziom szczegółowości wykresu ciśnienia: pojedyncze pomiary albo średnie z [step] minut (doba, tydzień, 30 dni). */
data class BpChartLevel(val step: Int, val name: String, val gapX: Double, val sys: List<ChartPt>, val dia: List<ChartPt>)

/**
 * Dane do interaktywnego wykresu ciśnienia w aplikacji (z przybliżaniem): skurczowe i rozkurczowe na czterech poziomach (pomiary, doby,
 * tygodnie, okresy 30-dniowe), z wyróżnieniem wartości na progu lub powyżej (progi z Ustawień, jak w liście pomiarów), oraz przyjęte dawki
 * leków do paska zdarzeń. Wykres w raporcie dla lekarza zostaje w [Trend].
 */
object BpChart {
    const val DAY = 1440.0
    /** Nazwa najdrobniejszego poziomu, na którym każdy punkt jest pojedynczym pomiarem. */
    const val SINGLE = "pojedyncze pomiary"

    fun x(date: LocalDate, time: LocalTime): Double = date.toEpochDay() * DAY + time.toSecondOfDay() / 60.0
    fun x(t: LocalDateTime): Double = x(t.toLocalDate(), t.toLocalTime())

    /** Skrót dnia tygodnia z datą („nd 10.03”). */
    fun dayName(d: LocalDate): String = "${Pl.dowShort[d.jsDow].lowercase()} ${dm(d)}"

    /** Dawka powiązana z pomiarem, słowami („Lek A 35 min wcześniej”): pierwsza z [BpMedLink.find], czyli najpierw leki na ciśnienie. */
    fun doseText(l: List<LinkedDose>): String? = l.firstOrNull()?.let {
        it.medName + when { it.deltaMinutes == 0L -> " w tej samej minucie"; it.deltaMinutes < 0 -> " ${-it.deltaMinutes} min wcześniej"; else -> " ${it.deltaMinutes} min później" }
    }

    /**
     * Zdanie pod średnią okresu: o ile średnie skurczowe z ostatnich [days] dni różni się od poprzednich [days] dni. Samo porównanie liczb, bez
     * oceny. Różnica liczona ze średnich zaokrąglonych, żeby zgadzała się z tym, co widać. Bez pomiarów w poprzednim okresie: null.
     */
    fun comparison(all: List<Bp>, today: LocalDate, days: Int): String? {
        if (days <= 0) return null
        val from = today.minusDays(days - 1L)
        val cur = bpStats(all.filter { it.date in from..today }).s ?: return null
        val prev = bpStats(all.filter { it.date in from.minusDays(days.toLong())..from.minusDays(1) }).s ?: return null
        val per = if (days == 365) "poprzednim roku" else "poprzednich $days dniach"
        val than = if (days == 365) "poprzedni rok" else "poprzednie $days dni"
        val d = cur - prev
        return if (d == 0) "skurczowe takie samo jak w $per" else "skurczowe o ${kotlin.math.abs(d)} mmHg ${if (d > 0) "wyższe" else "niższe"} niż $than"
    }

    /** Ile pomiarów jest na progu [hiSys]/[hiDia] lub powyżej (któraś z wartości), jak w liście pomiarów. */
    fun raised(l: List<Bp>, hiSys: Int, hiDia: Int): Int = l.count { it.sys >= hiSys || it.dia >= hiDia }

    private fun dm(d: LocalDate) = "%02d.%02d".format(d.dayOfMonth, d.monthValue)
    private fun dayOf(x: Double) = LocalDate.ofEpochDay(kotlin.math.floor(x / DAY).toLong())

    /**
     * Poziomy od najdrobniejszego: pomiary, doby, tygodnie i 30 dni liczone od [from]. Średnia z grupy jest średnią pomiarów; wyróżniona,
     * gdy jest na progu [hiSys]/[hiDia] lub powyżej (pojedynczy pomiar: gdy on sam jest). Linia urywa się po [Trend.GAP_DAYS] dniach bez pomiaru.
     * [to]: ostatni dzień osi (niepełny ostatni okres kończy się na nim); [dose] podaje wiersz dymka o dawce wziętej w pobliżu pomiaru.
     */
    fun levels(readings: List<Bp>, from: LocalDate, hiSys: Int, hiDia: Int, to: LocalDate? = null, dose: (Bp) -> String? = { null }): List<BpChartLevel> {
        val l = readings.sortedWith(bpOrder)
        val gap = Trend.GAP_DAYS * DAY
        val single = l.map { b ->
            val label = ChartTip("${dayName(b.date)}, %02d:%02d".format(b.time.hour, b.time.minute), "${b.sys}/${b.dia}", b.pulse?.let { "tętno $it" } ?: "", listOfNotNull(dose(b)))
            val xx = x(b.date, b.time)
            Pair(ChartPt(xx, b.sys.toDouble(), b.sys.toDouble(), b.sys.toDouble(), label, b.sys >= hiSys), ChartPt(xx, b.dia.toDouble(), b.dia.toDouble(), b.dia.toDouble(), label, b.dia >= hiDia))
        }
        val out = arrayListOf(BpChartLevel(0, SINGLE, gap, single.map { it.first }, single.map { it.second }))
        val origin = from.toEpochDay() * DAY
        val end = to?.let { (it.toEpochDay() + 1) * DAY } ?: Double.POSITIVE_INFINITY
        listOf(1 to "średnia dnia", 7 to "średnia z tygodnia", 30 to "średnia z 30 dni").forEach { (k, name) ->
            val step = k * DAY
            val sysBins = ChartMath.bin(l.map { ChartMath.Value(x(it.date, it.time), it.sys.toDouble(), it.sys.toDouble(), it.sys.toDouble()) }, origin, step, end)
            val diaBins = ChartMath.bin(l.map { ChartMath.Value(x(it.date, it.time), it.dia.toDouble(), it.dia.toDouble(), it.dia.toDouble()) }, origin, step, end)
            val pulses = l.groupBy { kotlin.math.floor((x(it.date, it.time) - origin) / step + 1e-9).toLong() }.toSortedMap().values.map { g -> g.mapNotNull { it.pulse }.takeIf { it.isNotEmpty() }?.average()?.roundToInt() }
            val labels = sysBins.indices.map { i ->
                val s = sysBins[i]; val d = diaBins[i]
                ChartTip(
                    if (k == 1) "${dayName(dayOf(s.start))}, średnia dnia" else "${dm(dayOf(s.start))}–${dm(dayOf(minOf(s.start + step, end) - 1))}, średnia",
                    "${s.mid.roundToInt()}/${d.mid.roundToInt()}", pulses[i]?.let { "tętno $it" } ?: "",
                    listOf("${s.n} ${plN(s.n, "pomiar", "pomiary", "pomiarów")}" + if (s.n > 1) ", skurczowe ${s.lo.roundToInt()}–${s.hi.roundToInt()}" else ""),
                )
            }
            out.add(BpChartLevel(
                (k * DAY).toInt(), name, maxOf(gap, step * 2.5),
                sysBins.mapIndexed { i, b -> ChartPt(b.x, b.lo, b.mid, b.hi, labels[i], b.mid.roundToInt() >= hiSys) },
                diaBins.mapIndexed { i, b -> ChartPt(b.x, b.lo, b.mid, b.hi, labels[i], b.mid.roundToInt() >= hiDia) },
            ))
        }
        return out
    }

    /**
     * Przyjęte dawki (z godziną przyjęcia, także doraźne) między [from] a [to]. Jeśli któryś lek jest oznaczony jako lek na ciśnienie
     * ([Med.bpRelated]), tylko takie leki ([onlyBp] = true), żeby pasek zdarzeń nie był zapchany witaminami.
     */
    fun doses(s: AppState, from: LocalDateTime, to: LocalDateTime): Pair<List<TimelineEvent>, Boolean> {
        val all = WatchTimeline.events(s, from, to).filter { it.kind == TimelineEvent.Kind.Dose }
        val bpNames = s.meds.filter { it.bpRelated }.map { it.name }.toSet()
        if (bpNames.isEmpty()) return all to false
        return all.filter { e -> bpNames.any { e.label == it || e.label.startsWith("$it (") } } to true
    }
}
