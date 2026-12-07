package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToInt

/** Punkt wykresu interaktywnego: położenie [x] (minuty od 1970-01-01), zakres [lo]..[hi], wartość główna [mid], podpis i wyróżnienie [flag]. */
data class ChartPt(val x: Double, val lo: Double, val mid: Double, val hi: Double, val label: String, val flag: Boolean = false)

/** Poziom szczegółowości wykresu ciśnienia: pojedyncze pomiary albo średnie z [step] minut (doba, tydzień, 30 dni). */
data class BpChartLevel(val step: Int, val name: String, val gapX: Double, val sys: List<ChartPt>, val dia: List<ChartPt>)

/**
 * Dane do interaktywnego wykresu ciśnienia w aplikacji (z przybliżaniem): skurczowe i rozkurczowe na czterech poziomach (pomiary, doby,
 * tygodnie, okresy 30-dniowe), z wyróżnieniem wartości na progu lub powyżej (progi z Ustawień, jak w liście pomiarów), oraz przyjęte dawki
 * leków do paska zdarzeń. Wykres w raporcie dla lekarza zostaje w [Trend].
 */
object BpChart {
    const val DAY = 1440.0

    fun x(date: LocalDate, time: LocalTime): Double = date.toEpochDay() * DAY + time.toSecondOfDay() / 60.0
    fun x(t: LocalDateTime): Double = x(t.toLocalDate(), t.toLocalTime())

    private fun dm(d: LocalDate) = "%02d.%02d".format(d.dayOfMonth, d.monthValue)
    private fun dayOf(x: Double) = LocalDate.ofEpochDay(kotlin.math.floor(x / DAY).toLong())

    /**
     * Poziomy od najdrobniejszego: pomiary, doby, tygodnie i 30 dni liczone od [from]. Średnia z grupy jest średnią pomiarów; wyróżniona,
     * gdy jest na progu [hiSys]/[hiDia] lub powyżej (pojedynczy pomiar: gdy on sam jest). Linia urywa się po [Trend.GAP_DAYS] dniach bez pomiaru.
     */
    fun levels(readings: List<Bp>, from: LocalDate, hiSys: Int, hiDia: Int): List<BpChartLevel> {
        val l = readings.sortedWith(bpOrder)
        val gap = Trend.GAP_DAYS * DAY
        val single = l.map { b ->
            val label = "${dm(b.date)} %02d:%02d: ${b.sys}/${b.dia}".format(b.time.hour, b.time.minute) + (b.pulse?.let { ", tętno $it/min" } ?: "")
            val xx = x(b.date, b.time)
            Pair(ChartPt(xx, b.sys.toDouble(), b.sys.toDouble(), b.sys.toDouble(), label, b.sys >= hiSys), ChartPt(xx, b.dia.toDouble(), b.dia.toDouble(), b.dia.toDouble(), label, b.dia >= hiDia))
        }
        val out = arrayListOf(BpChartLevel(0, "pojedyncze pomiary", gap, single.map { it.first }, single.map { it.second }))
        val origin = from.toEpochDay() * DAY
        listOf(1 to "średnia dnia", 7 to "średnia z tygodnia", 30 to "średnia z 30 dni").forEach { (k, name) ->
            val step = k * DAY
            val sysBins = ChartMath.bin(l.map { ChartMath.Value(x(it.date, it.time), it.sys.toDouble(), it.sys.toDouble(), it.sys.toDouble()) }, origin, step)
            val diaBins = ChartMath.bin(l.map { ChartMath.Value(x(it.date, it.time), it.dia.toDouble(), it.dia.toDouble(), it.dia.toDouble()) }, origin, step)
            val labels = sysBins.zip(diaBins).map { (s, d) ->
                val period = if (k == 1) dm(dayOf(s.start)) else "${dm(dayOf(s.start))}–${dm(dayOf(s.start + step - 1))}"
                "$period: średnio ${s.mid.roundToInt()}/${d.mid.roundToInt()}, skurczowe ${s.lo.roundToInt()}–${s.hi.roundToInt()} " +
                    "(${s.n} ${plN(s.n, "pomiar", "pomiary", "pomiarów")})"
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
