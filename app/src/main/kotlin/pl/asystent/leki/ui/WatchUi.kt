package pl.asystent.leki.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import pl.asystent.leki.core.ChartMath
import pl.asystent.leki.core.HeartRate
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

/** Pełny widok danych z zegarka: pobieranie z Health Connect, przegląd z możliwymi przyczynami, wykresy i źródła. */
@Composable
fun WatchScreen(s: AppState, store: Store, today: LocalDate, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val toast = LocalToast.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0) }
    var range by rememberSaveable { mutableStateOf(30) }
    // wygląd wykresów (krzywa albo słupki), wspólny dla wszystkich wykresów w tym widoku
    var bars by rememberSaveable { mutableStateOf(false) }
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

    FullScreenDialog("Dane z zegarka", onClose) {
        when (availability) {
            HealthHr.Availability.Unavailable -> Hint("Health Connect nie jest dostępny na tym telefonie, więc nie da się pobrać danych z zegarka.")
            HealthHr.Availability.NeedsInstall -> {
                Hint("Potrzebna jest aplikacja Health Connect (na Androidzie 14 i nowszym jest wbudowana).")
                LekiButton("Zainstaluj Health Connect", { if (!HealthHr.openInstall(ctx)) toast("Nie udało się otworzyć sklepu.") }, Modifier.fillMaxWidth(), tonal = true)
            }
            HealthHr.Availability.Available -> {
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
                SegRow(listOf("Przegląd", "Doba", "Trendy", "Źródła"), tab, { tab = it })
                when (tab) {
                    0 -> WatchOverview(s, today)
                    1 -> WatchDay(s, today, refresh, bars) { bars = it }
                    2 -> {
                        SegRow(listOf("7 dni", "30 dni", "90 dni", "Rok"), listOf(7, 30, 90, 365).indexOf(range).coerceAtLeast(0), { range = listOf(7, 30, 90, 365)[it] })
                        WatchTrends(s, today, range, bars) { bars = it }
                    }
                    else -> WatchSources(s, store, onRemoved = { label, before ->
                        undo("Usunięto dane: $label") { store.update { before } }
                    }, onOpenHc = { if (!HealthHr.openSettings(ctx)) toast("Nie udało się otworzyć Health Connect.") })
                }
            }
        }
    }
}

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
@Suppress("UNUSED_PARAMETER") private fun dayAxis(x: Double, step: Double): String = dayLabel(x + 1)
/**
 * Poziomy trendów: dni, tygodnie i okresy 30-dniowe liczone od początku zakresu ([ChartMath.bin]: najniższa, średnia z dziennych średnich,
 * najwyższa). Przy roku na ekranie mieszczą się tygodnie albo miesiące, po przybliżeniu pojedyncze dni.
 */
private fun trendLevels(pts: List<ZPoint>, origin: Double, fmt: (ChartMath.Bin) -> String): List<ZLevel> {
    val sorted = pts.sortedBy { it.x }
    fun binned(k: Int): List<ZPoint> = if (k == 1) sorted else
        ChartMath.bin(sorted.map { ChartMath.Value(it.x, it.lo, it.mid, it.hi) }, origin, k * DAY_MIN).map { b ->
            ZPoint(b.x, b.lo, b.mid, b.hi, "${dayLabel(b.start)}–${dayLabel(b.start + k * DAY_MIN - 1)}: ${fmt(b)}")
        }
    return listOf(1 to "średnia dnia", 7 to "średnia z tygodnia", 30 to "średnia z 30 dni").map { (k, name) ->
        ZLevel((k * DAY_MIN).toInt(), binned(k), DAY_MIN * k * 1.5, name)
    }
}

/** Najwęższy widok trendów: 3 dni. */
private const val TREND_MIN_SPAN = 3 * DAY_MIN

/**
 * Trendy z dziennych podsumowań: dla każdego zegarka i parametru wykres z zakresem dnia (min–max), średnią i (przy tętnie) tętnem spoczynkowym,
 * z przybliżaniem i odczytem wartości po dotknięciu. Linia urywa się w dniach bez danych.
 */
@Composable
private fun WatchTrends(s: AppState, today: LocalDate, days: Int, bars: Boolean, onBars: (Boolean) -> Unit) {
    val from = today.minusDays(days - 1L)
    val hr = s.hr.filter { it.date >= from && it.date <= today }.groupBy { it.source }
    val vit = s.vitals.filter { it.date >= from && it.date <= today }.groupBy { it.kind to it.source }
    if (hr.isEmpty() && vit.isEmpty()) { Hint("Brak danych w tym okresie. Dotknij „Pobierz”."); return }
    val x0 = dayX(from) - DAY_MIN / 2; val x1 = dayX(today) + DAY_MIN / 2
    hr.forEach { (src, l) ->
        val pts = l.map { d -> ZPoint(dayX(d.date), d.min.toDouble(), d.avg.toDouble(), d.max.toDouble(), "${dayLabel(dayX(d.date))}: średnio ${d.avg}, ${d.min}–${d.max}/min" + (d.resting?.let { ", spocz. $it" } ?: "")) }
        val rest = l.mapNotNull { d -> d.resting?.let { r -> ZPoint(dayX(d.date), r.toDouble(), r.toDouble(), r.toDouble(), "${dayLabel(dayX(d.date))}: spoczynkowe $r/min") } }
        TrendCard("Tętno · ${HeartRate.sourceLabel(src)}", if (rest.isNotEmpty()) "Pasmo: ${WatchRefs.RESTING_HR.text} (${WatchRefs.RESTING_HR.source}); dotyczy czerwonej linii (spoczynkowe)." else null) {
            val series = listOfNotNull(
                ZSeries("średnie", pal.accent, trendLevels(pts, x0) { b -> "średnio ${b.mid.roundToInt()}, ${b.lo.roundToInt()}–${b.hi.roundToInt()}/min (${b.n} ${plN(b.n, "dzień", "dni", "dni")})" }),
                if (rest.isEmpty()) null else ZSeries("spoczynkowe", pal.danger, trendLevels(rest, x0) { b -> "spoczynkowe średnio ${b.mid.roundToInt()}/min" }, width = 2.dp),
            )
            ZoomChart(series, x0, x1, ::dayLabel, ::dayAxis, "Tętno z zegarka ${HeartRate.sourceLabel(src)}, ostatnie $days dni: średnia, zakres dnia i tętno spoczynkowe",
                band = if (rest.isNotEmpty()) WatchRefs.RESTING_HR.lo to WatchRefs.RESTING_HR.hi else null,
                height = 220.dp, minSpan = TREND_MIN_SPAN, bars = bars, onBars = onBars)
        }
    }
    vit.toSortedMap(compareBy<Pair<VitalKind, String>>({ it.first.ordinal }, { HeartRate.sourceLabel(it.second) })).forEach { (k, l) ->
        val (kind, src) = k
        val ref = when (kind) { VitalKind.Spo2 -> WatchRefs.SPO2; VitalKind.Resp -> WatchRefs.RESP; VitalKind.Hrv -> null }
        val pts = l.map { d -> ZPoint(dayX(d.date), d.min, d.avg, d.max, "${dayLabel(dayX(d.date))}: średnio ${lnum(d.avg)}${kind.unit}, ${lnum(d.min)}–${lnum(d.max)}" + (if (d.low > 0) ", ${d.low} poniżej 90%" else "")) }
        TrendCard("${kind.label} · ${HeartRate.sourceLabel(src)}", ref?.let { "Pasmo: ${it.text} (${it.source})." } ?: "Bez jednej normy: porównuj z własnymi wcześniejszymi wartościami.") {
            val series = listOf(ZSeries(kind.label, pal.accent, trendLevels(pts, x0) { b -> "średnio ${lnum(Vitals.r1(b.mid))}${kind.unit}, ${lnum(b.lo)}–${lnum(b.hi)} (${b.n} ${plN(b.n, "dzień", "dni", "dni")})" }))
            ZoomChart(series, x0, x1, ::dayLabel, ::dayAxis, "${kind.label}, ${HeartRate.sourceLabel(src)}, ostatnie $days dni", band = ref?.let { it.lo to it.hi },
                height = 200.dp, minSpan = TREND_MIN_SPAN, bars = bars, onBars = onBars)
        }
    }
    Hint("Przybliżaj dwoma palcami, podwójnym dotknięciem albo przyciskiem +; przesuwaj palcem w poziomie albo suwakiem pod wykresem. Dotknięcie pokazuje wartości z dnia. Szczegóły z całej doby są w zakładce Doba.")
}

@Composable
private fun StatRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(k, style = TextStyle(fontSize = 13.sp, color = pal.ink2), modifier = Modifier.weight(1f))
        Text(v, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = pal.ink))
    }
}

@Composable
private fun TrendCard(title: String, sub: String?, content: @Composable () -> Unit) {
    LekiCard {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            sub?.let { Text(it, style = TextStyle(fontSize = 11.5.sp, color = pal.ink3)) }
            Column(Modifier.padding(top = 6.dp)) { content() }
        }
    }
}

/**
 * Doba (albo 3 lub 7 dni) z surowych odczytów tętna pobieranych na żywo z Health Connect: wykres z przedziałami 5–60 minut z przybliżaniem,
 * pomiary ciśnienia i przyjęte dawki leków na osi, statystyki (noc i dzień, najniższe 30 minut, udział czasu powyżej 100 i poniżej 50/min)
 * oraz tętno z zegarka w chwili pomiaru ciśnienia. Odczyty nie są zapisywane w danych osoby.
 */
@Composable
private fun WatchDay(s: AppState, today: LocalDate, refresh: Int, bars: Boolean, onBars: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    var span by rememberSaveable { mutableStateOf(1) }
    var endStr by rememberSaveable { mutableStateOf(today.toString()) }
    val end = LocalDate.parse(endStr)
    var srcSel by rememberSaveable { mutableStateOf("") }
    var samples by remember { mutableStateOf<List<pl.asystent.leki.core.HrSample>?>(null) }
    var loadErr by remember { mutableStateOf("") }
    val from = end.minusDays(span - 1L).atStartOfDay()
    val to = end.plusDays(1).atStartOfDay()
    // okres, którego odczyty są na ekranie: po „Pobierz” (refresh) ten sam okres wczytuje się jeszcze raz bez znikania wykresu
    var shownKey by remember { mutableStateOf("") }
    LaunchedEffect(span, endStr, refresh) {
        val key = "$span|$endStr"
        if (key != shownKey) samples = null
        loadErr = ""
        try {
            val client = HealthHr.client(ctx)
            if (HealthHr.READ_HR !in HealthHr.granted(client)) { loadErr = "Brak zgody na odczyt tętna: dotknij „Pobierz” u góry."; samples = emptyList(); return@LaunchedEffect }
            samples = HealthHr.readSamples(client, from, to).filter { it.source !in s.watchIgnored }
            shownKey = key
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadErr = "Nie udało się odczytać odczytów z Health Connect (${e.javaClass.simpleName})."
            if (samples == null) samples = emptyList()
        }
    }
    SegRow(listOf("1 dzień", "3 dni", "7 dni"), listOf(1, 3, 7).indexOf(span).coerceAtLeast(0), { span = listOf(1, 3, 7)[it] })
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LekiButton("‹", { endStr = end.minusDays(span.toLong()).toString() }, small = true)
        Text(
            if (span == 1) plDate(end) else "${shortDate(from.toLocalDate())} – ${shortDate(end)}",
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink), modifier = Modifier.weight(1f),
        )
        LekiButton("›", { endStr = minOf(today, end.plusDays(span.toLong())).toString() }, small = true, enabled = end < today)
    }
    if (loadErr.isNotEmpty()) Text(loadErr, style = TextStyle(fontSize = 13.sp, color = pal.warn))
    val all = samples
    if (all == null) { Hint("Wczytuję odczyty z Health Connect…"); return }
    val sources = all.groupingBy { it.source }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    if (sources.isEmpty()) { Hint("Brak odczytów tętna w tym okresie."); return }
    val src = srcSel.takeIf { it in sources } ?: sources.first()
    if (sources.size > 1) SegRow(sources.map { HeartRate.sourceLabel(it) }, sources.indexOf(src), { srcSel = sources[it] })
    val mine = remember(all, src) { all.filter { it.source == src } }
    fun xOf(t: LocalDateTime) = java.time.temporal.ChronoUnit.MINUTES.between(from, t).toDouble()
    fun hm(t: LocalDateTime) = "%02d:%02d".format(t.hour, t.minute)
    fun tLabel(x: Double): String { val t = from.plusMinutes(x.toLong()); return if (span == 1) hm(t) else "%02d.%02d %s".format(t.dayOfMonth, t.monthValue, hm(t)) }
    // podziałka: godziny, a o północy (i przy kroku od doby) data
    fun axis(x: Double, step: Double): String {
        val t = from.plusMinutes(x.toLong())
        return if (step >= 1440 || (t.hour == 0 && t.minute == 0)) "%02d.%02d".format(t.dayOfMonth, t.monthValue) else hm(t)
    }
    // poziomy szczegółowości od 1 minuty do 2 godzin; wykres wybiera je sam przy przybliżaniu
    val levels = remember(mine, from, to) {
        ChartMath.LEVEL_MINUTES.map { m ->
            ZLevel(m, WatchTimeline.buckets(mine, from, to, m).map { b ->
                val x = xOf(b.start)
                val time = if (m == 1) tLabel(x) else "${tLabel(x)}–${hm(b.start.plusMinutes(m.toLong()))}"
                val v = if (b.min == b.max) "${b.min}/min" else "średnio ${b.avg.roundToInt()}, ${b.min}–${b.max}/min"
                ZPoint(x + m / 2.0, b.min.toDouble(), b.avg, b.max.toDouble(), "$time: $v")
            }, gapX = maxOf(m * 3.0, 30.0))
        }
    }
    val events = remember(s.bp, s.days, from, to) { WatchTimeline.events(s, from, to) }
    val markers = events.map { e -> ZMarker(xOf(e.at), e.label, if (e.kind == TimelineEvent.Kind.Bp) 0 else 1) }
    val fit = remember(mine, markers) { (listOfNotNull(mine.minOfOrNull { it.time }, mine.maxOfOrNull { it.time }).map(::xOf) + markers.map { it.x }) }
    LekiCard {
        Column(Modifier.padding(12.dp)) {
            Text("Tętno · ${HeartRate.sourceLabel(src)}", style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            Text(
                "Nad wykresem: ◆ pomiary ciśnienia, ● przyjęte dawki (liczba w znaczniku: kilka zdarzeń blisko siebie). Dotknij znacznika albo linii, " +
                    "żeby zobaczyć szczegóły. Przybliżaj dwoma palcami albo podwójnym dotknięciem: im bliżej, tym drobniejsze przedziały (do 1 minuty). Krzywa pokazuje średnie, słupki cały zakres.",
                style = TextStyle(fontSize = 11.5.sp, color = pal.ink3),
            )
            ZoomChart(listOf(ZSeries("tętno", pal.accent, levels)), 0.0, xOf(to), ::tLabel, ::axis, "Tętno z zegarka ${HeartRate.sourceLabel(src)}, ${if (span == 1) plDate(end) else "$span dni"}, z pomiarami ciśnienia i dawkami leków",
                Modifier.padding(top = 6.dp), markers = markers, height = 280.dp, minSpan = 20.0, fitTo = fit, bars = bars, onBars = onBars)
        }
    }
    WatchTimeline.stats(mine)?.let { st ->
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
                    "${tLabel(xOf(b.at))}  ${b.sys}/${b.dia}" + (b.cuffPulse?.let { " · ciśnieniomierz $it/min" } ?: "") + (b.watchPulse?.let { " · zegarek $it/min" } ?: " · zegarek: brak odczytu ±10 min"),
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
