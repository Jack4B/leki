package pl.asystent.leki.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.asystent.leki.Store
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.BpChart
import pl.asystent.leki.core.ChartMath
import pl.asystent.leki.core.ChartPt
import pl.asystent.leki.core.ChartTip
import pl.asystent.leki.core.Pl
import pl.asystent.leki.core.VitalDay
import pl.asystent.leki.core.jsDow
import pl.asystent.leki.core.HeartRate
import pl.asystent.leki.core.HrSample
import pl.asystent.leki.core.VitalKind
import pl.asystent.leki.core.Vitals
import pl.asystent.leki.core.WatchAnalysis
import pl.asystent.leki.core.lnum
import pl.asystent.leki.core.mergeHr
import pl.asystent.leki.core.mergeVitals
import pl.asystent.leki.core.plN
import pl.asystent.leki.core.removeWatchSource
import pl.asystent.leki.core.shortDate
import pl.asystent.leki.core.unignoreWatchSource
import pl.asystent.leki.core.watchSources
import pl.asystent.leki.health.HealthHr
import java.time.LocalDate
import pl.asystent.leki.core.TimelineEvent
import pl.asystent.leki.core.WatchRefs
import pl.asystent.leki.core.WatchTimeline
import pl.asystent.leki.core.plDate
import java.time.LocalDateTime
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Kafelek „Zegarek” na ekranie Ciśnienia: kilka liczb z ostatnich 7 dni i liczba odchyleń, bez rozciągania ekranu. Dotknięcie otwiera
 * pełny widok [WatchScreen] (przegląd z możliwymi przyczynami, wykresy, źródła). Widoczny po włączeniu w Ustawieniach (Moduły aplikacji).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchTile(s: AppState, store: Store, today: LocalDate, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val findings = remember(s.hr, s.vitals, s.meds, today) { WatchAnalysis.findings(s, today) }
    val deviations = findings.count { it.note }
    val week = s.hr.filter { it.date > today.minusDays(7) }
    val vWeek = s.vitals.filter { it.date > today.minusDays(7) }
    // główne źródło tętna (najwięcej dni) do liczb na kafelku; reszta jest w pełnym widoku
    val main = week.groupBy { it.source }.maxByOrNull { it.value.size }?.key
    val chips = ArrayList<Pair<String, Boolean>>()
    week.filter { it.source == main }.let { l ->
        l.mapNotNull { it.resting }.takeIf { it.isNotEmpty() }?.average()?.let { r -> chips.add("Spoczynkowe ${r.roundToInt()}/min" to (findings.any { f -> f.note && f.title.startsWith("Tętno spoczynkowe") })) }
        if (l.isNotEmpty()) chips.add("Średnie ${l.map { it.avg }.average().roundToInt()}/min" to false)
    }
    fun vit(k: VitalKind, fmt: (Double) -> String) = vWeek.filter { it.kind == k }.takeIf { it.isNotEmpty() }?.let { l ->
        chips.add(fmt(l.map { it.avg }.average()) to findings.any { f -> f.note && f.title.startsWith(k.label) })
    }
    vit(VitalKind.Spo2) { "SpO₂ ${lnum(Vitals.r1(it))}%" }
    vit(VitalKind.Resp) { "Oddech ${lnum(Vitals.r1(it))}/min" }
    vit(VitalKind.Hrv) { "HRV ${it.roundToInt()} ms" }
    val last = (s.hr.map { it.date } + s.vitals.map { it.date }).maxOrNull()

    LekiCard(modifier.clickable(role = Role.Button, onClickLabel = "Otwórz dane z zegarka") { open = true }) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhIcon(Ph.Heartbeat, size = 20.dp, tint = pal.accent)
                Column(Modifier.weight(1f)) {
                    Text("Dane z zegarka", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                    Text(
                        if (last == null) "Tętno, saturacja, oddech i HRV z Health Connect" else "Ostatnie 7 dni · dane do ${shortDate(last)}",
                        style = TextStyle(fontSize = 12.5.sp, color = pal.ink3),
                    )
                }
                if (deviations > 0) StatusPill("$deviations ${plN(deviations, "odchylenie", "odchylenia", "odchyleń")}", kind = "warn")
                PhIcon(Ph.CaretRight, size = 16.dp, tint = pal.ink3)
            }
            if (chips.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                chips.forEach { (t, warn) -> StatusPill(t, kind = if (warn) "warn" else "neutral") }
            }
        }
    }
    if (open) WatchScreen(s, store, today, onClose = { open = false })
}

/**
 * Pełny widok danych z zegarka (etap 3, wariant A): kobaltowe pole z tętnem (doba z surowych odczytów albo 7 dni – rok z dziennych podsumowań),
 * pod nim pobieranie z Health Connect, liczby, karty saturacji, HRV i oddechu, przegląd z możliwymi przyczynami i źródła danych.
 */
@Composable
fun WatchScreen(s: AppState, store: Store, today: LocalDate, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val toast = LocalToast.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var range by rememberSaveable { mutableStateOf(1) }
    var showSources by rememberSaveable { mutableStateOf(false) }
    val availability = remember { HealthHr.availability(ctx) }
    // najnowszy odczyt tętna w Health Connect (czas, aplikacja): pokazuje, czy zegarek przekazał już nowe dane
    var latest by remember { mutableStateOf<Pair<LocalDateTime, String>?>(null) }
    var latestChecked by remember { mutableStateOf(false) }
    // zwiększany po każdym pobraniu, żeby „Doba” wczytała odczyty jeszcze raz (wcześniej zostawały te sprzed „Pobierz”)
    var refresh by remember { mutableIntStateOf(0) }
    var lastFetchMs by remember { mutableLongStateOf(0L) }
    // „Pobierz” w trakcie cichego pobierania (po otwarciu lub powrocie do aplikacji) nie przepada: wynik zostanie pokazany
    var loud by remember { mutableStateOf(false) }

    fun fetch(quiet: Boolean) {
        if (!quiet) loud = true
        if (busy) return
        busy = true; error = ""
        scope.launch {
            try {
                val client = HealthHr.client(ctx)
                val granted = HealthHr.granted(client)
                if (HealthHr.READ_HR !in granted) { if (loud) error = "Brak zgody na odczyt tętna. Dotknij „Pobierz” jeszcze raz albo nadaj ją w Health Connect."; return@launch }
                val maxDays = HealthHr.maxDays(granted)
                val from = HeartRate.fetchFrom(s.hr, today, maxDays)
                val days = HealthHr.read(client, from, granted)
                val floor = today.minusDays(maxDays - 1L)
                val vFrom = s.vitals.maxOfOrNull { it.date }?.let { maxOf(floor, minOf(today, it.minusDays(1))) } ?: floor
                val vitals = HealthHr.readVitals(client, vFrom, granted)
                // najnowszy odczyt to tylko informacja: jego błąd nie może zatrzymać zapisu pobranych dni
                try { latest = HealthHr.latestSample(client, s.watchIgnored); latestChecked = true } catch (e: CancellationException) { throw e } catch (ignored: Exception) { }
                val newestTxt = latest?.let { " (najnowszy odczyt tętna: ${WatchTimeline.stamp(it.first, LocalDateTime.now())})" } ?: ""
                val fresh = days.filter { it.source !in s.watchIgnored }.size + vitals.filter { it.source !in s.watchIgnored }.size
                if (fresh == 0) {
                    if (loud) toast("Brak nowych danych w Health Connect od ${shortDate(minOf(from, vFrom))}.")
                } else {
                    val beforeHr = s.hr; val beforeVitals = s.vitals
                    store.update { it.mergeHr(days).mergeVitals(vitals) }
                    if (loud) undo("Pobrano dane z zegarka$newestTxt") { store.update { it.copy(hr = beforeHr, vitals = beforeVitals) } }
                }
                refresh++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // bez treści wyjątku (może zawierać dane): tylko nazwa klasy
                error = "Nie udało się odczytać danych z Health Connect (${e.javaClass.simpleName}). Spróbuj ponownie."
            } finally {
                busy = false; loud = false; lastFetchMs = System.currentTimeMillis()
            }
        }
    }

    val permission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (HealthHr.READ_HR in granted) fetch(quiet = false)
        else error = "Bez zgody na odczyt tętna nie da się pobrać danych. Zgodę nadasz też w Health Connect → Uprawnienia aplikacji."
    }

    fun start() {
        error = ""
        scope.launch {
            try {
                val client = HealthHr.client(ctx)
                if (HealthHr.READ_HR in HealthHr.granted(client)) fetch(quiet = false) else permission.launch(HealthHr.permissionsToRequest(client))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Health Connect nie odpowiada (${e.javaClass.simpleName})."
            }
        }
    }

    // po otwarciu widoku i po każdym powrocie do aplikacji (np. z aplikacji zegarka po synchronizacji) dociągamy nowe dane po cichu,
    // jeśli zgoda już jest (bez okna zgody). Odczyty nie częściej niż co 30 s (limit Health Connect), ale powrót w tym czasie nie przepada:
    // pobieranie czeka do końca przerwy. Drugi odczyt po 30 s łapie dane, które aplikacja zegarka przekazuje do Health Connect z opóźnieniem.
    val fetchNow by rememberUpdatedState<(Boolean) -> Unit>({ q -> fetch(q) })
    var resumeJob by remember { mutableStateOf<Job?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        resumeJob?.cancel()
        resumeJob = if (availability != HealthHr.Availability.Available) null else scope.launch {
            try {
                if (HealthHr.READ_HR !in HealthHr.granted(HealthHr.client(ctx))) return@launch
                delay((30_000 - (System.currentTimeMillis() - lastFetchMs)).coerceIn(0L, 30_000L))
                fetchNow(true)
                delay(30_000)
                fetchNow(true)
            } catch (e: CancellationException) {
                throw e
            } catch (ignored: Exception) {
                // ciche pobieranie: błąd pokaże dopiero „Pobierz”
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { resumeJob?.cancel(); resumeJob = null }

    FullScreenDialog("Dane z zegarka", onClose, hero = availability == HealthHr.Availability.Available) {
        when (availability) {
            HealthHr.Availability.Unavailable -> Hint("Health Connect nie jest dostępny na tym telefonie, więc nie da się pobrać danych z zegarka.")
            HealthHr.Availability.NeedsInstall -> {
                Hint("Potrzebna jest aplikacja Health Connect (na Androidzie 14 i nowszym jest wbudowana).")
                LekiButton("Zainstaluj Health Connect", { if (!HealthHr.openInstall(ctx)) toast("Nie udało się otworzyć sklepu.") }, Modifier.fillMaxWidth(), tonal = true)
            }
            HealthHr.Availability.Available -> {
                val fetchRow: @Composable () -> Unit = {
                    val last = (s.hr.map { it.date } + s.vitals.map { it.date }).maxOrNull()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (busy) "Pobieram z Health Connect…" else if (last == null) "Brak pobranych danych"
                            else "Dane do ${shortDate(last)}" + (latest?.let { ", najnowszy odczyt ${WatchTimeline.stamp(it.first, LocalDateTime.now())}" } ?: ""),
                            style = TextStyle(fontSize = 13.sp, color = if (busy) pal.accent else pal.ink3), modifier = Modifier.weight(1f),
                        )
                        LekiButton("Pobierz", { start() }, small = true, tonal = true, enabled = !busy, icon = Ph.Heartbeat)
                    }
                    if (error.isNotEmpty()) Text(error, style = TextStyle(fontSize = 13.sp, color = pal.warn))
                    // zegarek przekazuje odczyty do Health Connect z opóźnieniem: mówimy o tym, zamiast udawać, że pobieranie nie działa
                    if (latestChecked && !busy) WatchTimeline.freshness(latest?.first, LocalDateTime.now(), latest?.second?.let { HeartRate.sourceLabel(it) })?.let { Hint(it) }
                }
                val ranges = ChartRanges(HR_RANGES.map { it.second }, HR_RANGES.indexOfFirst { it.first == range }) { range = HR_RANGES[it].first }
                if (range == 1) WatchDay(s, today, refresh, ranges, fetchRow) else WatchTrend(s, today, range, ranges, fetchRow)
                VitalCards(s, today)
                SectionTitle("Co widać w danych")
                WatchOverview(s, today)
                LinkButton((if (showSources) "▾ " else "▸ ") + "Źródła danych i usuwanie", { showSources = !showSources })
                if (showSources) WatchSources(s, store, onRemoved = { label, before ->
                    undo("Usunięto dane: $label") { store.update { before } }
                }, onOpenHc = { if (!HealthHr.openSettings(ctx)) toast("Nie udało się otworzyć Health Connect.") })
            }
        }
    }
}

/** Zakresy tętna: 1 = doba z surowych odczytów, dalej dzienne podsumowania z tylu dni. */
private val HR_RANGES = listOf(1 to "Doba", 7 to "7 dni", 30 to "30 dni", 90 to "90 dni", 365 to "Rok")

@Composable
private fun SectionTitle(t: String) = Text(t, Modifier.padding(top = 4.dp), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.ink))

@Composable
private fun WatchOverview(s: AppState, today: LocalDate) {
    val findings = remember(s.hr, s.vitals, s.meds, today) { WatchAnalysis.findings(s, today) }
    if (findings.isEmpty()) { Hint("Brak danych z ostatnich ${WatchAnalysis.WINDOW} dni. Dotknij „Pobierz”."); return }
    findings.forEach { f ->
        LekiCard {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(f.title, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (f.note) pal.warn else pal.ink), modifier = Modifier.weight(1f))
                    if (f.note) StatusPill("odchylenie", kind = "warn")
                }
                Text(f.text, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = TNUM, color = pal.ink2))
                if (f.causes.isNotEmpty()) {
                    Text("Możliwe przyczyny (do omówienia z lekarzem):", style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink2))
                    f.causes.forEach { c -> Text("• $c", style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, color = pal.ink2)) }
                    Text("Źródło: ${f.causesSource}", style = TextStyle(fontSize = 11.5.sp, color = pal.ink3))
                }
            }
        }
    }
    Hint(WatchAnalysis.NOTE)
}

private const val DAY_MIN = 1440.0
private fun dayX(d: LocalDate) = d.toEpochDay() * DAY_MIN + DAY_MIN / 2
private fun dayLabel(x: Double): String = LocalDate.ofEpochDay(floor(x / DAY_MIN).toLong()).let { "%02d.%02d".format(it.dayOfMonth, it.monthValue) }
/** Przy kilku dniach dzień tygodnia, dalej daty. */
@Suppress("UNUSED_PARAMETER")
private fun dayAxis(x: Double, step: Double, span: Double): String = if (span <= 9 * DAY_MIN) Pl.dowShort[LocalDate.ofEpochDay(floor((x + 1) / DAY_MIN).toLong()).jsDow].lowercase() else dayLabel(x + 1)
/**
 * Poziomy trendów: dni, tygodnie i okresy 30-dniowe liczone od początku zakresu ([ChartMath.bin]: najniższa, średnia z dziennych średnich,
 * najwyższa). Przy roku na ekranie mieszczą się tygodnie albo miesiące, po przybliżeniu pojedyncze dni.
 */
private fun trendLevels(pts: List<ChartPt>, origin: Double, end: Double, tip: (String, ChartMath.Bin) -> ChartTip): List<ZLevel> {
    val sorted = pts.sortedBy { it.x }
    fun binned(k: Int): List<ChartPt> = if (k == 1) sorted else
        ChartMath.bin(sorted.map { ChartMath.Value(it.x, it.lo, it.mid, it.hi) }, origin, k * DAY_MIN, end).map { b ->
            ChartPt(b.x, b.lo, b.mid, b.hi, tip("${dayLabel(b.start)}–${dayLabel(minOf(b.start + k * DAY_MIN, end) - 1)}", b))
        }
    return listOf(1 to "średnia dnia", 7 to "średnia z tygodnia", 30 to "średnia z 30 dni").map { (k, name) ->
        ZLevel((k * DAY_MIN).toInt(), binned(k), DAY_MIN * k * 1.5, name)
    }
}
private fun days(n: Int) = "$n ${plN(n, "dzień", "dni", "dni")}"

/** Najwęższy widok trendów: 3 dni. */
private const val TREND_MIN_SPAN = 3 * DAY_MIN

/** Tętno z dziennych podsumowań: zakres dnia (od najniższego do najwyższego), średnia i cieńszą linią tętno spoczynkowe. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WatchTrend(s: AppState, today: LocalDate, days: Int, ranges: ChartRanges, fetchRow: @Composable () -> Unit) {
    var bars by rememberSaveable { mutableStateOf(true) }
    var srcSel by rememberSaveable { mutableStateOf("") }
    val from = today.minusDays(days - 1L)
    val by = s.hr.filter { it.date in from..today }.groupBy { it.source }
    val sources = by.entries.sortedByDescending { it.value.size }.map { it.key }
    val src = srcSel.takeIf { it in sources } ?: sources.firstOrNull()
    val l = by[src].orEmpty()
    val rest = l.mapNotNull { it.resting }
    val avg = if (l.isEmpty()) 0 else l.map { it.avg }.average().roundToInt()
    val per = if (days == 365) "z roku" else "z $days dni"
    val spec = if (l.isEmpty()) null else remember(l, days, today) {
        val x0 = dayX(from) - DAY_MIN / 2
        val pts = l.map { d ->
            ChartPt(dayX(d.date), d.min.toDouble(), d.avg.toDouble(), d.max.toDouble(), ChartTip("${BpChart.dayName(d.date)}, średnia dnia", "${d.avg}", "/min", listOf("od ${d.min} do ${d.max}" + (d.resting?.let { ", spoczynkowe $it" } ?: ""))))
        }
        val restPts = l.mapNotNull { d -> d.resting?.let { r -> r.toDouble().let { ChartPt(dayX(d.date), it, it, it, ChartTip(BpChart.dayName(d.date), "$r", "/min, spoczynkowe")) } } }
        ChartSpec(
            listOfNotNull(
                ZSeries("średnie", trendLevels(pts, x0, dayX(today) + DAY_MIN / 2) { h, b -> ChartTip("$h, średnia", "${b.mid.roundToInt()}", "/min", listOf("od ${b.lo.roundToInt()} do ${b.hi.roundToInt()}, ${days(b.n)}")) }),
                if (restPts.isEmpty()) null else ZSeries("spoczynkowe", trendLevels(restPts, x0, dayX(today) + DAY_MIN / 2) { h, b -> ChartTip(h, "${b.mid.roundToInt()}", "/min, spoczynkowe") }),
            ),
            x0, dayX(today) + DAY_MIN / 2, ::dayLabel, ::dayAxis,
            title = "Tętno $avg/min, średnio $per",
            description = "Tętno z zegarka ${HeartRate.sourceLabel(src!!)}, średnio $avg na minutę",
            style = ChartStyle.Range,
            sentence = "od ${l.minOf { it.min }} do ${l.maxOf { it.max }}/min" + if (rest.isEmpty()) "" else ", spoczynkowe średnio ${rest.average().roundToInt()}/min",
            minSpan = TREND_MIN_SPAN, pointDp = 6,
        )
    }
    val view = spec?.let { rememberChartView(it) }
    ChartHero(if (l.isEmpty()) "" else "$avg", "średnio $per, uderzeń na minutę", spec, view, "Brak danych w tym okresie. Dotknij „Pobierz”.", ranges, bars, { bars = it }, Modifier.fullBleed(16.dp))
    if (sources.size > 1) SegRow(sources.map { HeartRate.sourceLabel(it) }, sources.indexOf(src), { srcSel = sources[it] })
    if (l.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        LegendText(if (bars) "słupek: od najniższego do najwyższego" else "pas: od najniższego do najwyższego")
        LegendText("${if (bars) "kropka" else "gruba linia"}: ${view?.level?.ifEmpty { null } ?: "średnia dnia"}")
        if (rest.isNotEmpty()) LegendText("cienka linia: spoczynkowe")
    }
    fetchRow()
    if (rest.isNotEmpty()) Hint("${WatchRefs.RESTING_HR.text.replaceFirstChar { it.uppercase() }} (${WatchRefs.RESTING_HR.source}).")
}

/** Saturacja, HRV i oddech: średnia z ostatnich 7 dni i mały przebieg; dotknięcie otwiera wykres na całym ekranie. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VitalCards(s: AppState, today: LocalDate) {
    val groups = s.vitals.filter { it.date > today.minusDays(365) && it.date <= today }.groupBy { it.kind to it.source }
        .toSortedMap(compareBy<Pair<VitalKind, String>>({ it.first.ordinal }, { HeartRate.sourceLabel(it.second) }))
    if (groups.isEmpty()) return
    var open by rememberSaveable { mutableStateOf("") }
    val many = groups.keys.groupingBy { it.first }.eachCount()
    val columns = if (tightWidth) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        groups.entries.toList().chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (k, l) ->
                    val (kind, src) = k
                    val week = l.filter { it.date > today.minusDays(7) }.sortedBy { it.date }
                    val shown = week.ifEmpty { l.sortedBy { it.date }.takeLast(7) }
                    val name = when (kind) { VitalKind.Spo2 -> "Saturacja"; VitalKind.Hrv -> "Zmienność (HRV)"; VitalKind.Resp -> "Oddech" }
                    LekiCard(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Pokaż wykres") { open = "${kind.id}|$src" }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(name + if ((many[kind] ?: 0) > 1) " · ${HeartRate.sourceLabel(src)}" else "", style = TextStyle(fontSize = 13.sp, color = pal.ink2))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(lnum(Vitals.r1(shown.map { it.avg }.average())), Modifier.alignByBaseline(), style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink))
                                Text(kind.unit, Modifier.alignByBaseline(), style = TextStyle(fontSize = 13.sp, color = pal.ink2))
                            }
                            Sparkline(shown.map { it.avg }, false, Modifier.fillMaxWidth().height(34.dp))
                            Text(if (week.isEmpty()) "ostatnio ${shortDate(shown.last().date)}" else "średnio z 7 dni", style = TextStyle(fontSize = 12.5.sp, color = pal.ink3))
                        }
                    }
                }
                if (row.size < columns) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
    }
    groups.entries.firstOrNull { (k, _) -> open == "${k.first.id}|${k.second}" }?.let { (k, l) -> VitalChart(k.first, k.second, l, today) { open = "" } }
}

@Composable
internal fun VitalChart(kind: VitalKind, src: String, all: List<VitalDay>, today: LocalDate, onClose: () -> Unit) {
    val opts = HR_RANGES.drop(1)
    var days by rememberSaveable { mutableStateOf(opts.map { it.first }.firstOrNull { d -> all.any { it.date > today.minusDays(d.toLong()) } && d >= 30 } ?: 365) }
    var bars by rememberSaveable { mutableStateOf(false) }
    val from = today.minusDays(days - 1L)
    val ref = when (kind) { VitalKind.Spo2 -> WatchRefs.SPO2; VitalKind.Resp -> WatchRefs.RESP; VitalKind.Hrv -> null }
    val unit = if (kind.unit.startsWith("/")) kind.unit else " ${kind.unit}"
    val spec = remember(all, days, today) {
        val l = all.filter { it.date >= from }
        val x0 = dayX(from) - DAY_MIN / 2
        val pts = l.map { d ->
            ChartPt(dayX(d.date), d.min, d.avg, d.max, ChartTip("${BpChart.dayName(d.date)}, średnia dnia", lnum(d.avg), kind.unit, listOf("od ${lnum(d.min)} do ${lnum(d.max)}" + if (d.low > 0) ", ${d.low} poniżej 90%" else "")))
        }
        val avg = l.takeIf { it.isNotEmpty() }?.let { lnum(Vitals.r1(it.map { d -> d.avg }.average())) + unit }
        ChartSpec(
            listOf(ZSeries(kind.label, trendLevels(pts, x0, dayX(today) + DAY_MIN / 2) { h, b -> ChartTip("$h, średnia", lnum(Vitals.r1(b.mid)), kind.unit, listOf("od ${lnum(b.lo)} do ${lnum(b.hi)}, ${days(b.n)}")) })),
            x0, dayX(today) + DAY_MIN / 2, ::dayLabel, ::dayAxis,
            title = "${kind.label} ${avg ?: ""}".trim(), description = "${kind.label}, ${HeartRate.sourceLabel(src)}" + (avg?.let { ", średnio $it" } ?: ""), style = ChartStyle.Range,
            note = ref?.let { "Jaśniejsze pasmo: ${it.text} (${it.source})" } ?: "Bez jednej normy: porównuj z własnymi wcześniejszymi wartościami",
            band = ref?.let { it.lo to it.hi }, minSpan = TREND_MIN_SPAN, pointDp = 6,
        )
    }
    ChartFullScreen(spec, rememberChartView(spec), bars, { bars = it }, onClose, ChartRanges(opts.map { it.second }, opts.indexOfFirst { it.first == days }) { days = opts[it].first })
}

@Composable
private fun StatRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(k, style = TextStyle(fontSize = 13.sp, color = pal.ink2), modifier = Modifier.weight(1f))
        Text(v, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = pal.ink))
    }
}

/** Wczytuje surowe odczyty tętna z wybranej doby na żywo z Health Connect i pokazuje je w [WatchDayView]. Odczyty nie są zapisywane w danych osoby. */
@Composable
private fun WatchDay(s: AppState, today: LocalDate, refresh: Int, ranges: ChartRanges, fetchRow: @Composable () -> Unit) {
    val ctx = LocalContext.current
    var endStr by rememberSaveable { mutableStateOf(today.toString()) }
    val end = LocalDate.parse(endStr)
    var samples by remember { mutableStateOf<List<HrSample>?>(null) }
    var loadErr by remember { mutableStateOf("") }
    val from = end.atStartOfDay()
    val to = end.plusDays(1).atStartOfDay()
    // okres, którego odczyty są na ekranie: po „Pobierz” (refresh) ten sam okres wczytuje się jeszcze raz bez znikania wykresu
    var shownKey by remember { mutableStateOf("") }
    LaunchedEffect(endStr, refresh) {
        val key = endStr
        if (key != shownKey) samples = null
        loadErr = ""
        try {
            val client = HealthHr.client(ctx)
            if (HealthHr.READ_HR !in HealthHr.granted(client)) { loadErr = "Brak zgody na odczyt tętna: dotknij „Pobierz”."; samples = emptyList(); return@LaunchedEffect }
            samples = HealthHr.readSamples(client, from, to).filter { it.source !in s.watchIgnored }
            shownKey = key
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadErr = "Nie udało się odczytać odczytów z Health Connect (${e.javaClass.simpleName})."
            if (samples == null) samples = emptyList()
        }
    }
    WatchDayView(s, today, end, { endStr = it.toString() }, samples, loadErr, ranges, fetchRow)
}

/**
 * Doba z surowych odczytów [all] (null: jeszcze się wczytują): pas od najniższego do najwyższego i średnia (przedziały od 1 minuty, dobierane
 * do przybliżenia), przerwy bez odczytów, pomiary ciśnienia i dawki leków w pasku pod wykresem, statystyki oraz tętno z zegarka w chwili pomiaru
 * ciśnienia.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WatchDayView(s: AppState, today: LocalDate, end: LocalDate, onDay: (LocalDate) -> Unit, all: List<HrSample>?, loadErr: String, ranges: ChartRanges, fetchRow: @Composable () -> Unit) {
    var bars by rememberSaveable { mutableStateOf(false) }
    var srcSel by rememberSaveable { mutableStateOf("") }
    val from = end.atStartOfDay()
    val to = end.plusDays(1).atStartOfDay()
    val sources = all.orEmpty().groupingBy { it.source }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    val src = srcSel.takeIf { it in sources } ?: sources.firstOrNull()
    val mine = remember(all, src) { all.orEmpty().filter { it.source == src } }
    val st = remember(mine) { WatchTimeline.stats(mine) }
    fun xOf(t: LocalDateTime) = java.time.temporal.ChronoUnit.MINUTES.between(from, t).toDouble()
    fun hm(t: LocalDateTime) = "%02d:%02d".format(t.hour, t.minute)
    fun tLabel(x: Double): String = if (x >= DAY_MIN) "24:00" else hm(from.plusMinutes(x.toLong()))
    // poziomy szczegółowości od 1 minuty do 2 godzin; wykres wybiera je sam przy przybliżaniu
    val levels = remember(mine, from, to) {
        ChartMath.LEVEL_MINUTES.map { m ->
            ZLevel(m, WatchTimeline.buckets(mine, from, to, m).map { b ->
                val x = xOf(b.start)
                val time = if (m == 1) tLabel(x) else "${tLabel(x)}–${hm(b.start.plusMinutes(m.toLong()))}"
                ChartPt(x + m / 2.0, b.min.toDouble(), b.avg, b.max.toDouble(), if (b.min == b.max) ChartTip(time, "${b.min}", "/min") else ChartTip(time, "${b.avg.roundToInt()}", "/min, średnio", listOf("od ${b.min} do ${b.max}")))
            }, gapX = maxOf(m * 3.0, 30.0))
        }
    }
    val events = remember(s.bp, s.days, from, to) { WatchTimeline.events(s, from, to) }
    val markers = events.map { e -> ZMarker(xOf(e.at), e.label, if (e.kind == TimelineEvent.Kind.Bp) 0 else 1) }
    val gap = remember(mine) { WatchTimeline.longestGap(mine) }
    val dayText = plDate(end) + if (end == today) ", dziś" else ""
    val spec = if (st == null) null else remember(levels, events) {
        ChartSpec(
            listOf(ZSeries("tętno", levels)), 0.0, DAY_MIN, ::tLabel, { x, _, _ -> tLabel(x) },
            title = "Tętno ${st.avg}/min, ${plDate(end)}", description = "Tętno z zegarka ${HeartRate.sourceLabel(src!!)}, ${plDate(end)}, średnio ${st.avg} na minutę, z pomiarami ciśnienia i dawkami leków",
            style = ChartStyle.Range, sentence = dayText + (gap?.let { (a, b) -> ", z przerwą ${hm(a)}–${hm(b)} bez odczytu" } ?: ""),
            markers = markers, minSpan = 20.0, pointDp = 3,
        )
    }
    val view = spec?.let { rememberChartView(it) }
    ChartHero(
        st?.let { "${it.avg}" } ?: "", if (end == today) "średnio dziś, uderzeń na minutę" else "średnio tego dnia, uderzeń na minutę", spec, view,
        if (all == null) "Wczytuję odczyty z Health Connect…" else "$dayText: brak odczytów tętna.", ranges, bars, { bars = it }, Modifier.fullBleed(16.dp),
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LekiButton("‹", { onDay(end.minusDays(1)) }, Modifier.semantics { contentDescription = "Poprzedni dzień" }, small = true)
        Text(dayText, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        LekiButton("›", { onDay(end.plusDays(1)) }, Modifier.semantics { contentDescription = "Następny dzień" }, small = true, enabled = end < today)
    }
    if (loadErr.isNotEmpty()) Text(loadErr, style = TextStyle(fontSize = 13.sp, color = pal.warn))
    if (sources.size > 1) SegRow(sources.map { HeartRate.sourceLabel(it) }, sources.indexOf(src), { srcSel = sources[it] })
    if (st != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (markers.any { it.kind == 1 }) LegendDiamond("dawka leku", pal.accent)
        if (markers.any { it.kind == 0 }) LegendRing("pomiar ciśnienia", pal.accent)
        LegendText((if (bars) "słupek" else "pas") + ": od najniższego do najwyższego")
        LegendText("${if (bars) "kropka" else "linia"}: ${view?.level?.ifEmpty { null } ?: "średnia"}")
    }
    fetchRow()
    if (st != null) {
        LekiCard {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Statystyki (${st.n} ${plN(st.n, "odczyt", "odczyty", "odczytów")})", style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                StatRow("Najniżej / średnio / najwyżej", "${st.min} / ${st.avg} / ${st.max}/min")
                st.nightAvg?.let { StatRow("Noc (0:00–5:59), średnio", "$it/min") }
                st.dayAvg?.let { StatRow("Dzień (6:00–23:59), średnio", "$it/min") }
                st.lowest30?.let { v -> StatRow("Najniższe 30 min" + (st.lowest30At?.let { " (od ${"%02d:%02d".format(it.hour, it.minute)})" } ?: ""), "$v/min") }
                StatRow("Czas powyżej 100/min", "${st.above100Pct}%")
                StatRow("Czas poniżej 50/min", "${st.below50Pct}%")
                Text("Udział czasu liczony z odczytów zegarka (zwykle co kilka minut). Najniższe 30 minut przybliża tętno w czasie snu lub spoczynku.", style = TextStyle(fontSize = 11.5.sp, color = pal.ink3))
            }
        }
    }
    val bpw = WatchTimeline.bpWithWatch(s, mine, from, to)
    if (bpw.isNotEmpty()) LekiCard {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Pomiary ciśnienia i tętno z zegarka w tej chwili", style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            bpw.forEach { b ->
                Text(
                    "${tLabel(xOf(b.at))}  ${b.sys}/${b.dia}" + (b.cuffPulse?.let { " · ciśnieniomierz\u00a0$it/min" } ?: "") + (b.watchPulse?.let { " · zegarek\u00a0$it/min" } ?: " · zegarek: brak odczytu ±10 min"),
                    style = TextStyle(fontSize = 13.sp, fontFeatureSettings = TNUM, color = pal.ink2),
                )
            }
            Text("Duża różnica między tętnem z ciśnieniomierza a z zegarka bywa przy ruchu, luźnym pasku albo nieregularnym rytmie; warto ją pokazać lekarzowi.", style = TextStyle(fontSize = 11.5.sp, color = pal.ink3))
        }
    }
}

@Composable
private fun WatchSources(s: AppState, store: Store, onRemoved: (String, AppState) -> Unit, onOpenHc: () -> Unit) {
    val sources = s.watchSources()
    if (sources.isEmpty()) Hint("Brak pobranych danych.")
    sources.forEach { src ->
        val label = HeartRate.sourceLabel(src)
        val hrDays = s.hr.count { it.source == src }
        val vDays = s.vitals.filter { it.source == src }.map { it.date }.distinct().size
        LekiCard {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                Text(listOfNotNull(
                    "tętno: $hrDays ${plN(hrDays, "dzień", "dni", "dni")}".takeIf { hrDays > 0 },
                    "inne parametry: $vDays ${plN(vDays, "dzień", "dni", "dni")}".takeIf { vDays > 0 },
                ).joinToString(" · "), style = TextStyle(fontSize = 12.5.sp, color = pal.ink3))
                LinkButton("Usuń dane z tego źródła i nie pobieraj", {
                    val before = s
                    store.update { it.removeWatchSource(src) }
                    onRemoved(label, before)
                }, danger = true)
            }
        }
    }
    if (s.watchIgnored.isNotEmpty()) {
        Text("Pomijane przy pobieraniu", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink), modifier = Modifier.padding(top = 6.dp))
        s.watchIgnored.forEach { src ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(HeartRate.sourceLabel(src), style = TextStyle(fontSize = 13.sp, color = pal.ink2), modifier = Modifier.weight(1f))
                LinkButton("Pobieraj znowu", { store.update { it.unignoreWatchSource(src) } })
            }
        }
    }
    Hint("Dane zapisują w Health Connect aplikacje zegarków (np. OHealth, Garmin Connect). Usunięte tu źródło nie wróci przy pobieraniu; dane w samym Health Connect zostają, dopóki nie usuniesz ich tam.")
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LinkButton("Health Connect ›", onOpenHc)
        if (s.hr.isNotEmpty() || s.vitals.isNotEmpty()) LinkButton("Usuń wszystkie pobrane dane", {
            val before = s
            store.update { it.copy(hr = emptyList(), vitals = emptyList()) }
            onRemoved("wszystkie z zegarka", before)
        }, danger = true)
    }
}
