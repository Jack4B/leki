package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * Tętno z zegarka z jednego dnia i jednego źródła (aplikacji, która zapisała dane do Health Connect, np. OHealth albo Garmin Connect).
 * Aplikacja trzyma tylko dzienne podsumowania, a nie setki próbek na dobę, żeby kopia zapasowa nie puchła. [resting]: tętno spoczynkowe
 * zapisane przez aplikację zegarka (jeśli je zapisuje); aplikacja niczego sama nie ocenia ani nie wylicza.
 */
data class HrDay(val date: LocalDate, val source: String, val min: Int, val avg: Int, val max: Int, val n: Int, val resting: Int? = null)

/** Pojedynczy odczyt tętna z Health Connect (czas lokalny telefonu). [source]: nazwa pakietu aplikacji, która zapisała odczyt. */
data class HrSample(val time: LocalDateTime, val bpm: Int, val source: String)

object HeartRate {
    /** Odczyty spoza tego zakresu to błąd czujnika lub zapisu, nie są liczone. */
    val VALID = 25..250
    /** Najwięcej dziennych podsumowań w stanie osoby (ok. 3 lata dla dwóch zegarków). */
    const val MAX_DAYS = 2200
    /** Ile dni pokazują tabele w raportach. */
    const val TABLE_DAYS = 31

    /** Czytelna nazwa źródła z nazwy pakietu aplikacji. */
    fun sourceLabel(pkg: String): String {
        val p = pkg.lowercase()
        return when {
            "garmin" in p -> "Garmin Connect"
            "kaz.bpm" in p || "bpmandroid" in p -> "Braun Healthy Heart (ciśnieniomierz)"
            "heytap" in p || "oplus" in p || "oneplus" in p || "ohealth" in p -> "OHealth (OnePlus/OPPO)"
            "shealth" in p || "samsung" in p -> "Samsung Health"
            "fitbit" in p -> "Fitbit"
            "google.android.apps.fitness" in p -> "Google Fit"
            "polar" in p -> "Polar"
            "withings" in p -> "Withings"
            else -> pkg.ifEmpty { "nieznane źródło" }
        }
    }

    /**
     * Dzienne podsumowania (najniższe, średnie, najwyższe, liczba odczytów) osobno dla każdego dnia i źródła. Dwa zegarki noszone tego samego dnia
     * dają dwa podsumowania, a nie jedno pomieszane. Tętno spoczynkowe: najniższa wartość zapisana tego dnia przez to samo źródło (dni z samym
     * tętnem spoczynkowym, bez odczytów, są pomijane).
     */
    fun summarize(samples: List<HrSample>, resting: List<HrSample> = emptyList()): List<HrDay> {
        val acc = Accumulator()
        samples.forEach { acc.add(it.time, it.bpm, it.source) }
        resting.forEach { acc.addResting(it.time, it.bpm, it.source) }
        return acc.days()
    }

    /**
     * Liczenie dziennych podsumowań bez trzymania wszystkich odczytów w pamięci (rok z zegarka to setki tysięcy próbek): odczyty dodaje się
     * stronami prosto z Health Connect, a [days] zwraca wynik jak [summarize].
     */
    class Accumulator {
        private class Cell(var min: Int = Int.MAX_VALUE, var max: Int = Int.MIN_VALUE, var sum: Long = 0, var n: Int = 0, var rest: Int? = null)
        private val cells = HashMap<Pair<LocalDate, String>, Cell>()

        fun add(time: LocalDateTime, bpm: Int, source: String) {
            if (bpm !in VALID) return
            val c = cells.getOrPut(time.toLocalDate() to source) { Cell() }
            if (bpm < c.min) c.min = bpm
            if (bpm > c.max) c.max = bpm
            c.sum += bpm; c.n++
        }

        fun addResting(time: LocalDateTime, bpm: Int, source: String) {
            if (bpm !in VALID) return
            val c = cells.getOrPut(time.toLocalDate() to source) { Cell() }
            c.rest = c.rest?.let { minOf(it, bpm) } ?: bpm
        }

        fun days(): List<HrDay> = cells.filterValues { it.n > 0 }.map { (k, c) ->
            HrDay(k.first, k.second, c.min, Math.round(c.sum.toDouble() / c.n).toInt(), c.max, c.n, c.rest)
        }.sortedWith(compareBy({ it.date }, { it.source }))
    }

    /** Dołącza świeże podsumowania: ten sam dzień i źródło jest zastępowany (dzień jest zawsze odczytywany w całości), reszta zostaje. */
    fun merge(existing: List<HrDay>, fresh: List<HrDay>): List<HrDay> {
        val keys = fresh.map { it.date to it.source }.toHashSet()
        return (existing.filter { (it.date to it.source) !in keys } + fresh)
            .sortedWith(compareBy({ it.date }, { it.source })).takeLast(MAX_DAYS)
    }

    /** Od kiedy odczytać dane przy kolejnym pobraniu: od dnia przed ostatnim zapisanym (domyka niepełny dzień), najdalej [maxDays] wstecz. */
    fun fetchFrom(existing: List<HrDay>, today: LocalDate, maxDays: Int): LocalDate {
        val floor = today.minusDays(maxDays.toLong() - 1)
        val last = existing.maxOfOrNull { it.date } ?: return floor
        return maxOf(floor, minOf(today, last.minusDays(1)))
    }

    /** Podsumowanie okresu dla jednego źródła: średnia ze średnich dziennych, skrajne wartości i średnie tętno spoczynkowe (jeśli było). */
    data class Summary(val source: String, val days: Int, val avg: Int, val min: Int, val max: Int, val restingAvg: Int?)

    fun summary(days: List<HrDay>): List<Summary> = days.groupBy { it.source }.map { (src, l) ->
        Summary(src, l.size, l.map { it.avg }.average().roundToInt(), l.minOf { it.min }, l.maxOf { it.max },
            l.mapNotNull { it.resting }.takeIf { it.isNotEmpty() }?.average()?.roundToInt())
    }.sortedBy { sourceLabel(it.source) }

    fun inPeriod(s: AppState, per: Period): List<HrDay> = s.hr.filter { it.date >= per.from && it.date <= per.to }

    const val NOTE = "Tętno z zegarka (czujnik optyczny na nadgarstku) jest orientacyjne: ruch, luźny pasek i aktywność zmieniają odczyt. Dane z aplikacji zegarka przez Health Connect, bez oceny."

    /** Część raportu dla lekarza (w sekcji ciśnienia); pusta, gdy w okresie nie ma danych z zegarka. */
    fun reportHtml(s: AppState, per: Period): String {
        val days = inPeriod(s, per)
        if (days.isEmpty()) return ""
        val h = StringBuilder()
        h.append("<h4>Tętno z zegarka</h4>")
        summary(days).forEach { x ->
            h.append("<p>").append(esc(sourceLabel(x.source))).append(": ").append(x.days).append(" ").append(plN(x.days, "dzień", "dni", "dni"))
                .append(", średnio ").append(x.avg).append("/min (najniżej ").append(x.min).append(", najwyżej ").append(x.max).append(")")
            x.restingAvg?.let { h.append(", spoczynkowe średnio ").append(it).append("/min") }
            h.append(".</p>")
        }
        val shown = days.takeLast(TABLE_DAYS)
        val multi = days.map { it.source }.distinct().size > 1
        val rows = shown.map { d ->
            "<tr><td class=\"num\">${shortDate(d.date)}</td><td class=\"num\">${d.min}</td><td class=\"num\"><b>${d.avg}</b></td><td class=\"num\">${d.max}</td><td class=\"num\">${d.resting ?: ""}</td>" +
                (if (multi) "<td>${esc(sourceLabel(d.source))}</td>" else "") + "</tr>"
        }
        h.append(DoctorReport.printTable(listOf("Data", "Najniższe", "Średnie", "Najwyższe", "Spoczynkowe") + (if (multi) listOf("Źródło") else emptyList()), rows, "margin-top:8px"))
        if (days.size > shown.size) h.append("<p class=\"muted\" style=\"margin:4px 0 0\">Pokazano ${shown.size} ostatnich z ${days.size} dni.</p>")
        h.append("<p class=\"muted\" style=\"margin:6px 0 0\">").append(esc(NOTE)).append("</p>")
        return h.toString()
    }

    /** Część tekstu dla AI (w sekcji ciśnienia): podsumowanie i tabela ostatnich dni; null, gdy brak danych. */
    fun aiLines(s: AppState, per: Period): List<String>? {
        val days = inPeriod(s, per)
        if (days.isEmpty()) return null
        val out = ArrayList<String>()
        out.add("### Tętno z zegarka (podsumowania dzienne z Health Connect)")
        out.add("")
        summary(days).forEach { x ->
            out.add("- ${sourceLabel(x.source)}: ${x.days} ${plN(x.days, "dzień", "dni", "dni")}, średnio ${x.avg}/min, najniżej ${x.min}, najwyżej ${x.max}" +
                (x.restingAvg?.let { ", spoczynkowe średnio $it/min" } ?: "") + ".")
        }
        out.add("- Uwaga: $NOTE")
        out.add("")
        val shown = days.takeLast(TABLE_DAYS)
        out.add("| Data | Najniższe | Średnie | Najwyższe | Spoczynkowe | Źródło |")
        out.add("|---|---|---|---|---|---|")
        shown.forEach { d -> out.add("| ${plDate(d.date)} | ${d.min} | ${d.avg} | ${d.max} | ${d.resting ?: ""} | ${sourceLabel(d.source)} |") }
        if (days.size > shown.size) out.add("Pokazano ${shown.size} ostatnich z ${days.size} dni.")
        return out
    }
}

/** Dołącza dzienne podsumowania tętna z zegarka (patrz [HeartRate.merge]); źródła z [AppState.watchIgnored] są pomijane. */
fun AppState.mergeHr(fresh: List<HrDay>): AppState {
    val f = fresh.filter { it.source !in watchIgnored }
    return if (f.isEmpty()) this else copy(hr = HeartRate.merge(hr, f))
}

/** Źródła danych z zegarka w stanie osoby (tętno i inne parametry), od najczęstszego. */
fun AppState.watchSources(): List<String> = (hr.map { it.source } + vitals.map { it.source }).groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

/** Usuwa dane z jednego źródła (tętno i inne parametry) i pomija je przy kolejnych pobraniach. */
fun AppState.removeWatchSource(source: String): AppState =
    copy(hr = hr.filter { it.source != source }, vitals = vitals.filter { it.source != source }, watchIgnored = (watchIgnored + source).distinct())

/** Znów pobiera dane z pominiętego źródła (już usunięte dane wracają przy następnym pobraniu). */
fun AppState.unignoreWatchSource(source: String): AppState = copy(watchIgnored = watchIgnored - source)
