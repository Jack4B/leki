package pl.asystent.leki.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pl.asystent.leki.Store
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.HeartRate
import pl.asystent.leki.core.Vitals
import pl.asystent.leki.core.WatchAnalysis
import pl.asystent.leki.core.mergeHr
import pl.asystent.leki.core.mergeVitals
import pl.asystent.leki.core.plN
import pl.asystent.leki.core.shortDate
import pl.asystent.leki.health.HealthHr
import java.time.LocalDate

/**
 * Karta „Tętno z zegarka” na ekranie Ciśnienia: pobieranie z Health Connect na żądanie i podsumowanie ostatnich 7 dni dla każdego źródła
 * (aplikacji zegarka). Widoczna po włączeniu w Ustawieniach (Moduły aplikacji). Dane trafiają do aktywnej osoby.
 */
@Composable
fun HeartRateCard(s: AppState, store: Store, today: LocalDate, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val toast = LocalToast.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var analysisOpen by remember { mutableStateOf(false) }
    val availability = remember { HealthHr.availability(ctx) }

    fun fetch() {
        if (busy) return
        busy = true; error = ""
        scope.launch {
            try {
                val client = HealthHr.client(ctx)
                val granted = HealthHr.granted(client)
                if (HealthHr.READ_HR !in granted) { error = "Brak zgody na odczyt tętna. Dotknij „Pobierz” jeszcze raz albo nadaj ją w Health Connect."; return@launch }
                val maxDays = HealthHr.maxDays(granted)
                val from = HeartRate.fetchFrom(s.hr, today, maxDays)
                val days = HealthHr.read(client, from, granted)
                // saturacja, HRV i oddech: od dnia przed ostatnim zapisanym, jak tętno
                val floor = today.minusDays(maxDays - 1L)
                val vFrom = s.vitals.maxOfOrNull { it.date }?.let { maxOf(floor, minOf(today, it.minusDays(1))) } ?: floor
                val vitals = HealthHr.readVitals(client, vFrom, granted)
                if (days.isEmpty() && vitals.isEmpty()) {
                    toast("Brak danych w Health Connect od ${shortDate(minOf(from, vFrom))}. Sprawdź, czy aplikacja zegarka ma zgodę na zapis tętna.")
                } else {
                    val beforeHr = s.hr; val beforeVitals = s.vitals
                    store.update { it.mergeHr(days).mergeVitals(vitals) }
                    val sources = (days.map { it.source } + vitals.map { it.source }).map { HeartRate.sourceLabel(it) }.distinct().joinToString(", ")
                    val n = (days.map { it.date } + vitals.map { it.date }).distinct().size
                    val what = if (vitals.isEmpty()) "tętno" else "tętno i inne parametry"
                    undo("Pobrano $what z $n ${plN(n, "dnia", "dni", "dni")} ($sources)") { store.update { it.copy(hr = beforeHr, vitals = beforeVitals) } }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // bez treści wyjątku (może zawierać dane): tylko nazwa klasy
                error = "Nie udało się odczytać danych z Health Connect (${e.javaClass.simpleName}). Spróbuj ponownie."
            } finally {
                busy = false
            }
        }
    }

    val permission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (HealthHr.READ_HR in granted) fetch()
        else error = "Bez zgody na odczyt tętna nie da się pobrać danych. Zgodę nadasz też w Health Connect → Uprawnienia aplikacji."
    }

    fun start() {
        error = ""
        scope.launch {
            try {
                val client = HealthHr.client(ctx)
                if (HealthHr.READ_HR in HealthHr.granted(client)) fetch() else permission.launch(HealthHr.permissionsToRequest(client))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Health Connect nie odpowiada (${e.javaClass.simpleName})."
            }
        }
    }

    LekiCard(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Tętno z zegarka", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
            when (availability) {
                HealthHr.Availability.Unavailable -> Hint("Health Connect nie jest dostępny na tym telefonie, więc nie da się pobrać tętna z zegarka.")
                HealthHr.Availability.NeedsInstall -> {
                    Hint("Do pobrania tętna potrzebna jest aplikacja Health Connect (na Androidzie 14 i nowszym jest wbudowana).")
                    LekiButton("Zainstaluj Health Connect", { if (!HealthHr.openInstall(ctx)) toast("Nie udało się otworzyć sklepu.") }, Modifier.fillMaxWidth(), tonal = true)
                }
                HealthHr.Availability.Available -> {
                    val week = s.hr.filter { it.date > today.minusDays(7) }
                    if (s.hr.isEmpty() && s.vitals.isEmpty()) {
                        Hint("Pobiera dzienne podsumowania tętna (oraz saturacji, HRV i częstości oddechu, jeśli zegarek je zapisuje), które aplikacje zegarków (np. OHealth, Garmin Connect) zapisują w Health Connect. Wszystko zostaje na telefonie.")
                    } else {
                        if (week.isEmpty() && s.hr.isNotEmpty()) Hint("Brak tętna z ostatnich 7 dni. Ostatni dzień w danych: ${shortDate(s.hr.maxOf { it.date })}.")
                        HeartRate.summary(week).forEach { x ->
                            val trend = s.hr.filter { it.source == x.source }.takeLast(14).map { it.avg.toDouble() }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(HeartRate.sourceLabel(x.source), style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                                    Text(
                                        "7 dni: średnio ${x.avg}/min, najniżej ${x.min}, najwyżej ${x.max}" + (x.restingAvg?.let { ", spoczynkowe $it" } ?: ""),
                                        style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink2),
                                    )
                                }
                                if (trend.size >= 2) Sparkline(trend, out = false)
                            }
                        }
                        val vWeek = s.vitals.filter { it.date > today.minusDays(7) }
                        Vitals.summary(vWeek).forEach { x ->
                            Column {
                                Text("${x.kind.label} · ${HeartRate.sourceLabel(x.source)}", style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                                Text("Ostatnie 7 dni: " + Vitals.line(x).replaceFirst(Regex("""^\d+ (dzień|dni), """), ""), style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink2))
                            }
                        }
                        LinkButton((if (analysisOpen) "▾ " else "▸ ") + "Analiza i wykresy (porównanie z typowymi zakresami)", { analysisOpen = !analysisOpen })
                        if (analysisOpen) WatchAnalysisSection(s, today)
                        Hint("Dane z zegarka są orientacyjne (to nie urządzenie medyczne ani ocena bezdechu). Trafiają do raportu dla lekarza i tekstu dla AI razem z ciśnieniem. Informacji o bezdechu Health Connect nie udostępnia: zostaje w aplikacji zegarka.")
                    }
                    if (error.isNotEmpty()) Text(error, style = TextStyle(fontSize = 13.sp, color = pal.warn))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LekiButton(if (busy) "Pobieram…" else "Pobierz dane z zegarka", { start() }, Modifier.weight(1f), primary = s.hr.isEmpty(), tonal = s.hr.isNotEmpty(), enabled = !busy, icon = Ph.Heartbeat)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LinkButton("Health Connect ›", { if (!HealthHr.openSettings(ctx)) toast("Nie udało się otworzyć Health Connect.") })
                        if (s.hr.isNotEmpty() || s.vitals.isNotEmpty()) LinkButton("Usuń pobrane dane", {
                            val beforeHr = s.hr; val beforeVitals = s.vitals
                            store.update { it.copy(hr = emptyList(), vitals = emptyList()) }
                            undo("Usunięto pobrane dane z zegarka") { store.update { it.copy(hr = beforeHr, vitals = beforeVitals) } }
                        }, danger = true)
                    }
                }
            }
        }
    }
}

/**
 * Opis danych z zegarka względem typowych zakresów dla dorosłych (ze źródłami) i własnej średniej z 4 tygodni oraz wykresy z 30 dni
 * z pasmem typowego zakresu ([WatchAnalysis]). Tylko opis liczb, bez rozpoznań.
 */
@Composable
private fun WatchAnalysisSection(s: AppState, today: LocalDate) {
    val findings = remember(s.hr, s.vitals, today) { WatchAnalysis.findings(s, today) }
    val series = remember(s.hr, s.vitals, today) { WatchAnalysis.series(s, today.minusDays(29), today) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (findings.isEmpty()) Hint("Brak danych z ostatnich ${WatchAnalysis.WINDOW} dni do opisu.")
        findings.forEach { f ->
            Column {
                Text(f.title, style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = if (f.note) pal.warn else pal.ink))
                Text(f.text, style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, fontFeatureSettings = TNUM, color = pal.ink2))
            }
        }
        series.forEach { sr ->
            sr.chart()?.let { g ->
                Column {
                    Text("${sr.title} · ${HeartRate.sourceLabel(sr.source)}", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                    LabChartView(g, "Wykres: ${sr.title}, ${HeartRate.sourceLabel(sr.source)}, ostatnie 30 dni" + (sr.ref?.let { ", z pasmem typowego zakresu" } ?: ""), Modifier.padding(top = 4.dp))
                }
            }
        }
        if (series.isNotEmpty()) Hint("Wykresy z 30 dni. Jasne pasmo to typowy zakres dla dorosłych (tętno spoczynkowe 60–100/min, saturacja 95–100%, oddech 12–20/min); punkty poza nim są wyróżnione. Średnie tętno dobowe i HRV nie mają jednej normy.")
        Hint(WatchAnalysis.NOTE)
    }
}
