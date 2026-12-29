package pl.asystent.leki

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test
import pl.asystent.leki.core.Analysis
import pl.asystent.leki.core.Accent
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Bp
import pl.asystent.leki.core.Ecg
import pl.asystent.leki.core.EcgAnalysis
import pl.asystent.leki.core.Backup
import pl.asystent.leki.core.LabScan
import pl.asystent.leki.core.ThemeMode
import pl.asystent.leki.core.labsOf
import androidx.compose.material3.Text
import pl.asystent.leki.ui.BpScreen
import pl.asystent.leki.ui.TimePick
import pl.asystent.leki.ui.EcgEditor
import pl.asystent.leki.ui.EcgFindings
import pl.asystent.leki.ui.EcgZoomView
import pl.asystent.leki.ui.LocalOverlayHost
import pl.asystent.leki.ui.OverlayHost
import pl.asystent.leki.ui.OverlayLayer
import pl.asystent.leki.ui.EcgWaveView
import pl.asystent.leki.ui.HistoryState
import pl.asystent.leki.ui.LabsScreen
import pl.asystent.leki.ui.LekiTheme
import pl.asystent.leki.ui.LocalToast
import pl.asystent.leki.ui.MedsScreen
import pl.asystent.leki.ui.Nav
import pl.asystent.leki.ui.PickBody
import pl.asystent.leki.ui.ReportScreen
import pl.asystent.leki.ui.ReviewBody
import pl.asystent.leki.ui.ReviewFooter
import pl.asystent.leki.ui.ReviewState
import pl.asystent.leki.ui.SettingsScreen
import pl.asystent.leki.ui.pal
import java.io.File
import pl.asystent.leki.core.markSlot
import pl.asystent.leki.core.openDoses
import pl.asystent.leki.core.scheduleFor
import dev.chrisbanes.haze.hazeSource
import pl.asystent.leki.ui.NoticeData
import pl.asystent.leki.ui.NoticePill
import pl.asystent.leki.ui.DialogButton
import pl.asystent.leki.core.todoItems
import java.time.LocalDate
import java.time.LocalTime

/**
 * Zrzuty ekranów widoków na danych wzorcowych (render na JVM, bez telefonu): szerokość telefonu (393 dp), przewijane ekrany
 * w kilku "plasterkach" po ok. 667 dp. Pliki PNG trafiają do wydania "zrzuty-ekranow" w GitHubie.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
abstract class ScreenCases(private val audit: AuditDevice?) {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = audit?.let { it.wDp * 3 / 2 } ?: 590, screenHeight = if (audit != null) 3600 else 1000, fontScale = audit?.fontScale ?: 1f,
            xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false,
        ),
        theme = "android:Theme.Material.Light.NoActionBar",
        // wysokie zrzuty z kontroli układu bez pomniejszania, żeby dało się je obejrzeć (recordPaparazziDebug --tests '*LayoutCommonTest*')
        useDeviceResolution = audit != null,
    )

    private val state: AppState = Backup.parseState(javaClass.getResourceAsStream("/state.json")!!.readBytes().toString(Charsets.UTF_8))
    private val store = Store(File(System.getProperty("java.io.tmpdir"), "leki-screens-" + System.nanoTime()))
    private val nav = Nav({}, {})
    /** Dzisiejszy dzień z odhaczoną pierwszą porą (oś dnia ma wtedy porę zamkniętą, bieżącą i przyszłe). */
    private val dayState: AppState = LocalDate.now().let { d -> state.sortedSlots().firstOrNull { sl -> state.scheduleFor(d).any { it.slot.id == sl.id } }?.let { state.markSlot(d, it.id, d, d.atTime(8, 5)) } ?: state }

    private val registryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I : Any?, O : Any?> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {}
        }
    }

    /** Ustawienia telefonu. Przy kontroli układu zwykły pionowy telefon dostaje rozmiar [audit] i dużą wysokość, żeby lista narysowała się cała. */
    private fun config(d: DeviceConfig) {
        val a = audit
        paparazzi.unsafeUpdateConfig(if (a == null || d.screenWidth !in 589..590) d else d.copy(screenWidth = a.wDp * 3 / 2, screenHeight = maxOf(d.screenHeight, 3600), fontScale = a.fontScale))
    }

    /** Zrzut i kontrola układu ([LayoutAudit]). Ciemne odmiany i inne rozmiary mają ten sam układ, więc przy samej kontroli są pomijane. */
    private fun snap(name: String, content: @Composable () -> Unit) {
        val again = audit != null
        org.junit.Assume.assumeFalse(again && listOf("ciemn", "wask", "poziomo", "kolor-", "przejscie").any { it in name })
        LayoutAudit.reset()
        paparazzi.snapshot(name) { LayoutAudit.Probe(content) }
        System.getProperty("audit.out")?.let { f -> LayoutAudit.found.forEach { File(f).appendText("${audit?.wDp ?: "-"}/${audit?.fontScale ?: "-"} $name $it\n") } }
            ?: org.junit.Assert.assertTrue("$name:\n" + LayoutAudit.found.joinToString("\n"), !again || LayoutAudit.found.isEmpty()) // same zrzuty mają stałą wysokość, więc treść pod krawędzią wyglądałaby na uciętą
    }

    private fun shot(name: String, mode: ThemeMode = ThemeMode.Light, content: @Composable () -> Unit) {
        snap(name) {
            CompositionLocalProvider(LocalToast provides {}, LocalActivityResultRegistryOwner provides registryOwner) {
                LekiTheme(mode) { Box(Modifier.fillMaxSize().background(pal.bg)) { content() } }
            }
        }
    }

    /** Próba wytrzymałości: wąski telefon (320 dp) i powiększona czcionka systemowa (130%); etykiety i przyciski mają się mieścić, bez łamania słów w środku. */
    private fun narrow(name: String, mode: ThemeMode = ThemeMode.Light, content: @Composable () -> Unit) = shot(name, mode) {
        val d = androidx.compose.ui.platform.LocalDensity.current
        val cfg = android.content.res.Configuration(androidx.compose.ui.platform.LocalConfiguration.current).apply { screenWidthDp = 320 }
        CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale = 1.3f), androidx.compose.ui.platform.LocalConfiguration provides cfg) {
            Box(Modifier.androidx_width(320.dp)) { content() }
        }
    }
    private fun Modifier.androidx_width(w: androidx.compose.ui.unit.Dp) = this.then(Modifier.width(w))

    @Test fun waskiCisnienie() = narrow("waski-cisnienie") { BpScreen(bpState, store, listState = LazyListState(0, 0)) }
    @Test fun waskiCisnienieMiesiace() = narrow("waski-cisnienie-miesiace") { BpScreen(yearState, store, listState = LazyListState(4, 0), initialRange = 365, hist = remember { HistoryState(view = 2) }) }
    @Test fun waskiLeki() = narrow("waski-leki") { MedsScreen(state, store, nav, onGoData = {}, listState = LazyListState(0, 0)) }
    @Test fun waskiBadania() = narrow("waski-badania") { LabsScreen(state, store, onImport = {}, listState = LazyListState(0, 0)) }
    @Test fun waskiRaport() = narrow("waski-raport") { ReportScreen(state, store, listState = LazyListState(0, 0), initialMode = 0) }
    @Test fun waskiUstawienia() = narrow("waski-ustawienia") { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = LazyListState(0, 0)) }
    @Test fun waskiBadaniaMapa() = narrow("waski-badania-mapa") { LabsScreen(state, store, onImport = {}, listState = LazyListState(0, 0), initialMode = 1, ui = remember { pl.asystent.leki.ui.LabsUi(table = true) }) }
    @Test fun waskiBadaniaPorownanie() = narrow("waski-badania-porownanie") { LabsScreen(state, store, onImport = {}, listState = LazyListState(0, 0), ui = remember { pl.asystent.leki.ui.LabsUi(compare = true) }) }
    @Test fun waskiEkg() = narrow("waski-ekg") { LabsScreen(ecgState, store, onImport = {}, listState = LazyListState(0, 0), initialMode = 2) }
    @Test fun waskiBlokada() = narrow("waski-blokada") { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = LazyListState(0, 0), initialPage = "Security") }

    /** Ekran na liście: kolejne "plasterki" przewinięcia (w pikselach). */
    private fun slices(name: String, n: Int, mode: ThemeMode = ThemeMode.Light, content: @Composable (LazyListState) -> Unit) {
        for (k in 0 until if (audit == null) n else 1) shot("$name-${k + 1}", mode) { content(remember { LazyListState(0, k * 950) }) }
    }

    @Test fun leki() = slices("leki", 3) { MedsScreen(state, store, nav, onGoData = {}, listState = it) }
    @Test fun lekiCiemny() = slices("leki-ciemny", 1, ThemeMode.Dark) { MedsScreen(state, store, nav, onGoData = {}, listState = it) }
    @Test fun lekiPuste() = slices("leki-puste", 1) { MedsScreen(AppState(), store, nav, onGoData = {}, listState = it) }
    @Test fun cisnienieCiemny() = slices("cisnienie-ciemny", 2, ThemeMode.Dark) { BpScreen(state, store, listState = it) }
    @Test fun cisnienieRokCiemny() = slices("cisnienie-rok-ciemny", 1, ThemeMode.Dark) { BpScreen(yearState, store, listState = it, initialRange = 365) }
    @Test fun badaniaMapaCiemny() = slices("badania-mapa-ciemny", 1, ThemeMode.Dark) { LabsScreen(state, store, onImport = {}, listState = it, initialMode = 1, ui = remember { pl.asystent.leki.ui.LabsUi(table = true) }) }
    @Test fun badaniaCiemny() = slices("badania-ciemny", 1, ThemeMode.Dark) { LabsScreen(state, store, onImport = {}, listState = it) }
    @Test fun ekgCiemny() = slices("badania-ekg-ciemny", 1, ThemeMode.Dark) { LabsScreen(ecgState, store, onImport = {}, listState = it, initialMode = 2) }
    @Test fun cisnienie() = slices("cisnienie", 3) { BpScreen(state, store, listState = it) }
    /** Zmyślone pomiary z całego roku, liczone od dzisiaj: sprawdza przewijany wykres z zakresem min–max i podpisami miesięcy. */
    private val yearState: AppState = run {
        val today = LocalDate.now()
        state.copy(bp = (0 until 365).flatMap { i ->
            val d = today.minusDays((364 - i).toLong())
            listOf(
                Bp("m$i", d, LocalTime.of(8, 0), 122 + (i * 7) % 28, 78 + (i * 3) % 14, 64, "rano"),
                Bp("e$i", d, LocalTime.of(20, 30), 126 + (i * 5) % 26, 80 + (i * 2) % 12, 70, "wieczór"),
            )
        })
    }
    /** Zmyślone pomiary z 14 dni z dawkami „Leku A” (godziny zapisane), żeby na wykresie ciśnienia były romby i dymek z dawką. */
    private val bpState: AppState = run {
        val today = LocalDate.now(); val med = state.meds.first().copy(name = "Lek A", bpRelated = true)
        val key = state.scheduleFor(today).firstOrNull { it.med.id == med.id }?.let { "${med.id}|${it.slot.id}" }
        val days = (0L..13L).map { today.minusDays(it) }
        state.copy(
            meds = listOf(med) + state.meds.drop(1),
            days = days.associateWith { d -> state.day(d).copy(taken = setOfNotNull(key), times = if (key == null) emptyMap() else mapOf(key to LocalTime.of(7, 25))) },
            bp = days.flatMapIndexed { i, d -> listOf(
                Bp("m$i", d, LocalTime.of(8, 0), 126 + (i * 5) % 11, 79 + (i * 3) % 7, 66, "rano"),
                Bp("e$i", d, LocalTime.of(19, 40), 132 + (i * 7) % 12, 82 + (i * 2) % 6, 71, "wieczór"),
            ) },
        )
    }
    /** Zmyślone tętno z zegarka: rok podsumowań, tydzień innych parametrów i doba odczytów z przerwą od 13:00 do 14:15. */
    private val watchState: AppState = LocalDate.now().let { t -> bpState.copy(
        hr = (0L until 365L).map { i -> pl.asystent.leki.core.HrDay(t.minusDays(i), "com.heytap.health.international", 48 + (i * 3 % 9).toInt(), 66 + (i * 5 % 11).toInt(), 112 + (i * 7 % 31).toInt(), 400, 56 + (i * 2 % 6).toInt()) },
        vitals = (0L until 60L).flatMap { i -> listOf(
            pl.asystent.leki.core.VitalDay(pl.asystent.leki.core.VitalKind.Spo2, t.minusDays(i), "com.heytap.health.international", 91.0 + i % 3, 95.0 + i % 4, 99.0, 40),
            pl.asystent.leki.core.VitalDay(pl.asystent.leki.core.VitalKind.Hrv, t.minusDays(i), "com.heytap.health.international", 25.0 + i % 5, 40.0 + i * 3 % 9, 70.0, 40),
            pl.asystent.leki.core.VitalDay(pl.asystent.leki.core.VitalKind.Resp, t.minusDays(i), "com.heytap.health.international", 12.0, 15.0 + i % 3, 19.0, 40),
        ) },
    ) }
    private val daySamples = (0 until 1440 step 4).filter { it !in 780..855 }.map { m ->
        val base = if (m < 390) 56 else if (m in 1040..1080) 108 else 74
        pl.asystent.leki.core.HrSample(LocalDate.now().atStartOfDay().plusMinutes(m.toLong()), base + (m * 7 / 4) % 17 - 8, "com.heytap.health.international")
    }
    private val watchRanges = pl.asystent.leki.ui.ChartRanges(listOf("Doba", "7 dni", "30 dni", "90 dni", "Rok"), 0) {}
    @Composable private fun Watch(days: Int) = pl.asystent.leki.ui.FullScreenBody("Dane z zegarka", {}, null, hero = true) {
        val r = pl.asystent.leki.ui.ChartRanges(watchRanges.labels, listOf(1, 7, 30, 90, 365).indexOf(days)) {}
        if (days == 1) pl.asystent.leki.ui.WatchDayView(watchState, LocalDate.now(), LocalDate.now(), {}, daySamples, "", r) {} else pl.asystent.leki.ui.WatchTrend(watchState, LocalDate.now(), days, r) {}
        pl.asystent.leki.ui.VitalCards(watchState, LocalDate.now())
    }
    @Test fun zegarekKarty() = shot("zegarek-karty") { Column(Modifier.padding(16.dp)) { pl.asystent.leki.ui.VitalCards(watchState, LocalDate.now()) } }
    @Test fun zegarekSaturacja() = shot("zegarek-saturacja") { pl.asystent.leki.ui.VitalChart(pl.asystent.leki.core.VitalKind.Spo2, "com.heytap.health.international", watchState.vitals.filter { it.kind == pl.asystent.leki.core.VitalKind.Spo2 }, LocalDate.now()) {} }
    @Test fun zegarekDoba() = shot("zegarek-doba") { Watch(1) }
    @Test fun zegarekDobaCiemny() = shot("zegarek-doba-ciemny", ThemeMode.Dark) { Watch(1) }
    @Test fun zegarekMiesiac() = shot("zegarek-miesiac") { Watch(30) }
    @Test fun waskiZegarek() = narrow("waski-zegarek") { Watch(1) }

    /** Wykres na pełnym ekranie (telefon poziomo i pionowo). */
    private fun full(name: String, wDp: Int, hDp: Int, mode: ThemeMode = ThemeMode.Light, days: Int = 30, bars: Boolean = false, at: Double? = null) {
        config(
            DeviceConfig.PIXEL_5.copy(
                screenWidth = wDp * 3 / 2, screenHeight = hDp * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false,
                orientation = if (wDp > hDp) com.android.resources.ScreenOrientation.LANDSCAPE else com.android.resources.ScreenOrientation.PORTRAIT,
            ),
        )
        snap(name) {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                LekiTheme(mode) {
                    val t = LocalDate.now(); val l = yearState.bp.filter { it.date > t.minusDays(days.toLong()) }
                    val spec = pl.asystent.leki.ui.bpSpec(yearState, l, days, pl.asystent.leki.core.bpStats(l), t)
                    val view = pl.asystent.leki.ui.rememberChartView(spec); view.at = at?.let { spec.xMin + (spec.xMax - spec.xMin) * it }
                    pl.asystent.leki.ui.ChartFullBody(spec, view, bars, {}, {}, pl.asystent.leki.ui.ChartRanges(listOf("7 dni", "30 dni", "90 dni", "Rok"), listOf(7, 30, 90, 365).indexOf(days)) {})
                }
            }
        }
    }
    @Test fun wykresPoziomo() = full("wykres-poziomo", 844, 390, at = 0.6)
    @Test fun wykresPoziomoCiemny() = full("wykres-poziomo-ciemny", 844, 390, ThemeMode.Dark, days = 90, bars = true, at = 0.3)
    @Test fun wykresPionowo() = full("wykres-pionowo", 393, 760, days = 7)

    @Test fun cisnienieWykres() = slices("cisnienie-wykres", 1) { BpScreen(bpState, store, listState = it) }
    @Test fun cisnienieWykresCiemny() = slices("cisnienie-wykres-ciemny", 1, ThemeMode.Dark) { BpScreen(bpState, store, listState = it) }
    @Test fun cisnienieKwartal() = slices("cisnienie-kwartal", 1) { BpScreen(yearState, store, listState = it, initialRange = 90) }
    @Test fun szkieletCisnienie() = shell("szkielet-cisnienie", 393, 760, tab = 1, st = bpState)
    @Test fun szkieletCisnieniePoziomo() = shell("szkielet-cisnienie-poziomo", 915, 412, tab = 1, st = bpState)
    @Test fun cisnienieRok() = slices("cisnienie-rok", 2) { BpScreen(yearState, store, listState = it, initialRange = 365) }
    /** Długa historia pomiarów pogrupowana w tygodnie i w miesiące (karty ze zwiniętym podsumowaniem). */
    @Test fun cisnienieTygodnie() = slices("cisnienie-tygodnie", 1) { BpScreen(yearState, store, listState = LazyListState(4, 0), initialRange = 365, hist = remember { HistoryState(view = 1) }) }
    @Test fun cisnienieMiesiace() = slices("cisnienie-miesiace", 1) { BpScreen(yearState, store, listState = LazyListState(4, 0), initialRange = 365, hist = remember { HistoryState(view = 2) }) }

    private val analysisState: AppState = state.copy(analyses = listOf(Analysis("a1", LocalDate.of(2026, 1, 15), "Analiza AI", "# Analiza\n\n## Podsumowanie\nPrzykładowy wniosek.\n\n## Szczegóły\nDługi opis.\n\n## Pytania do lekarza\n1. Przykładowe pytanie?", listOf("Szczegóły"))))
    @Test fun raportAnaliza() = slices("raport-analiza", 1) { ReportScreen(analysisState, store, listState = it, initialMode = 0) }

    /** Zmyślone badania opisowe i obrazowe (jedno ze zdjęciem, jedno tylko z opisem) do sprawdzenia zakładki Badania → Opisowe. */
    private val studyState: AppState = state.copy(studies = listOf(
        pl.asystent.leki.core.Study("s1", LocalDate.of(2026, 1, 10), pl.asystent.leki.core.StudyKind.Usg, "USG jamy brzusznej", "Przychodnia Przykładowa", "Wątroba niepowiększona, bez zmian ogniskowych.", "Bez istotnych odchyleń.", listOf(pl.asystent.leki.core.StudyImage("i1", "/9j/QUJD", "Przekrój"))),
        pl.asystent.leki.core.Study("s2", LocalDate.of(2025, 11, 2), pl.asystent.leki.core.StudyKind.Tk, "Tomografia głowy", "", "Opis przykładowy tomografii.", ""),
    ))
    @Test fun badaniaOpisowe() = slices("badania-opisowe", 1) { LabsScreen(studyState, store, onImport = {}, listState = it, initialMode = 3) }
    @Test fun raportOpisowe() = pane("raport-opisowe") {
        ReportScreen(studyState.copy(settings = studyState.settings.copy(rp = studyState.settings.rp.copy(studies = true, ecg = false, studyIds = listOf("s1", "s2")))), store, listState = LazyListState(2, 0), initialMode = 0)
    }
    @Test fun badaniaOpisowePuste() = slices("badania-opisowe-puste", 1) { LabsScreen(AppState(), store, onImport = {}, listState = it, initialMode = 3) }
    @Test fun waskiBadaniaOpisowe() = narrow("waski-badania-opisowe") { LabsScreen(studyState, store, onImport = {}, listState = LazyListState(0, 0), initialMode = 3) }

    /**
     * Cała aplikacja z nawigacją (etap 1): pionowo pasek dolny, poziomo (915×412 dp, jak duży telefon obrócony) pasek boczny,
     * a poziomo z czcionką 130% niski pasek dolny, bo zakładki z etykietami nie mieszczą się w wysokości paska bocznego.
     */
    private fun shell(name: String, wDp: Int, hDp: Int, fontScale: Float = 1f, st: AppState = dayState, tab: Int? = null) {
        config(
            DeviceConfig.PIXEL_5.copy(
                screenWidth = wDp * 3 / 2, screenHeight = hDp * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false, fontScale = fontScale,
                orientation = if (wDp > hDp) com.android.resources.ScreenOrientation.LANDSCAPE else com.android.resources.ScreenOrientation.PORTRAIT,
            ),
        )
        store.replace(st)
        snap(name) { CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) { App(store, requestedTab = tab) } }
    }
    /** Warstwa nad ekranem Leki (arkusz, edytor) otwarta w części [open] (1: po animacji wejścia). */
    private fun layer(name: String, mode: ThemeMode = ThemeMode.Light, wDp: Int = 393, hDp: Int = 760, fontScale: Float = 1f, open: Float = 1f, content: @Composable () -> Unit) {
        config(DeviceConfig.PIXEL_5.copy(screenWidth = wDp * 3 / 2, screenHeight = hDp * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false, fontScale = fontScale))
        snap(name) {
            val host = remember { pl.asystent.leki.ui.OverlayHost() }
            val haze = dev.chrisbanes.haze.rememberHazeState()
            CompositionLocalProvider(
                LocalToast provides {}, LocalActivityResultRegistryOwner provides registryOwner, pl.asystent.leki.ui.LocalOverlayHost provides host, pl.asystent.leki.ui.LocalScreenHaze provides haze,
                pl.asystent.leki.ui.LocalStillOpen provides open,
            ) {
                LekiTheme(mode) {
                    Box(Modifier.fillMaxSize().background(pal.bg)) {
                        Box(Modifier.fillMaxSize().hazeSource(haze)) { MedsScreen(dayState, store, nav, onGoData = {}, listState = remember { LazyListState(0, 0) }) }
                        content()
                        pl.asystent.leki.ui.OverlayLayer(host)
                    }
                }
            }
        }
    }
    private val stocked = LocalDate.now().let { d -> state.copy(meds = state.meds.mapIndexed { i, m -> if (i == 0) m.copy(stock = 12.0, stockDate = d, expires = d.plusMonths(14), rxUntil = d.plusDays(18)) else m }) }
    @Composable private fun skip() = pl.asystent.leki.ui.SkipDialog(state.scheduleFor(LocalDate.now()).first(), LocalDate.now(), null, { _, _ -> }, {}, {}, {})
    @Composable private fun editor(origin: androidx.compose.ui.geometry.Rect? = null, id: String? = stocked.meds.first().id) = pl.asystent.leki.ui.MedEditor(stocked, store, id, null, {}, {}, origin = origin)
    @Test fun arkuszPominiecia() = layer("arkusz-pominiecia") { skip() }
    @Test fun arkuszPominieciaCiemny() = layer("arkusz-pominiecia-ciemny", ThemeMode.Dark) { skip() }
    @Test fun arkuszPominieciaWaski() = layer("arkusz-pominiecia-waski", wDp = 320, hDp = 640, fontScale = 1.3f) { skip() }
    @Test fun edytorLeku() = layer("edytor-leku") { editor() }
    @Test fun edytorLekuCiemny() = layer("edytor-leku-ciemny", ThemeMode.Dark) { editor() }
    @Test fun edytorLekuWaski() = layer("edytor-leku-waski", wDp = 320, hDp = 640, fontScale = 1.3f) { editor() }
    /** Cały edytor na wysokim ekranie: część „Zapas i terminy” z wyborem, co zrobić, gdy zapas się skończy. */
    @Test fun edytorZapas() = layer("edytor-zapas", hDp = 1500) { editor() }
    @Test fun edytorNowegoLeku() = layer("edytor-nowego-leku") { editor(id = null) }
    @Test fun edytorPrzejscie() = layer("edytor-przejscie", open = 0.45f) { editor(androidx.compose.ui.geometry.Rect(24f, 500f, 565f, 640f)) }
    /** Zmyślone parametry (A1…): 60 kropek na osi, część poza normą i bez zakresu; sprawdza zagęszczanie. */
    private val manyLabs: AppState = run {
        val d = LocalDate.now().minusDays(3)
        val m = (0 until 60).map { i -> pl.asystent.leki.core.Marker("m$i", "Parametr ${i + 1}", "j", if (i % 17 == 0) null else 10.0, if (i % 17 == 0) null else 20.0, "Grupa ${i % 4 + 1}") }
        state.copy(markers = m, labs = m.flatMapIndexed { i, x -> (0..3).map { k -> pl.asystent.leki.core.Lab("l$i$k", d.minusMonths(3L * (3 - k)), x.id, 14.0 + (i * 7 % 11) - 5 + if (i % 13 == 5) 8.0 - k else 0.0) } })
    }
    /** Zmyślona osoba z włączonymi przypomnieniami i starą kopią. */
    private val dueState: AppState = dayState.copy(settings = dayState.settings.copy(remindOn = true, cyklOn = true), lastBackup = LocalDate.now().minusDays(34))
    @Test fun szkieletBadania() = shell("szkielet-badania", 393, 852, tab = 2)
    @Test fun szkieletBadaniaCiemny() = shell("szkielet-badania-ciemny", 393, 852, tab = 2, st = dayState.copy(settings = dayState.settings.copy(theme = ThemeMode.Dark)))
    @Test fun szkieletBadaniaPoziomo() = shell("szkielet-badania-poziomo", 915, 412, tab = 2)
    @Test fun szkieletBadaniaDuzo() = shell("szkielet-badania-duzo", 393, 852, tab = 2, st = manyLabs)
    @Test fun szkieletBadaniaWaski() = shell("szkielet-badania-waski", 320, 640, 1.3f, tab = 2)
    @Test fun badaniaParametr() = slices("badania-parametr", 1) { LabsScreen(manyLabs, store, onImport = {}, listState = it, initialOpen = "m5") }
    @Test fun badaniaParametrCiemny() = slices("badania-parametr-ciemny", 1, ThemeMode.Dark) { LabsScreen(manyLabs, store, onImport = {}, listState = it, initialOpen = "m1") }
    /** Zmyślone parametry do wykresu: A = trzy lata i zmiana normy, B = jeden wynik, C = norma „do 5” i skok, D = bez normy, E = bez wyników. */
    private val chartLabs: AppState = run {
        val d = LocalDate.now().minusDays(4)
        fun mk(id: String, name: String, unit: String, lo: Double?, hi: Double?) = pl.asystent.leki.core.Marker(id, name, unit, lo, hi, "Grupa")
        fun lab(id: String, m: Int, v: Double, lo: Double? = null, hi: Double? = null) = pl.asystent.leki.core.Lab("$id$m", d.minusMonths(m.toLong()), id, v, lo = lo, hi = hi)
        state.copy(
            markers = listOf(mk("a", "Parametr A", "g/l", 34.0, 48.0), mk("b", "Parametr B o długiej nazwie całkowity", "ml/min/1,73 m²", 60.0, null), mk("c", "Parametr C", "mg/l", null, 5.0), mk("d", "Parametr D", "", null, null), mk("e", "Parametr E", "j", 1.0, 2.0)),
            labs = listOf(33.0 to 28, 34.0 to 23, 38.0 to 19, 41.0 to 16).map { (v, m) -> lab("a", m, v, 35.0, 52.0) } + listOf(39.0 to 12, 37.0 to 9, 43.0 to 5, 42.0 to 0).map { (v, m) -> lab("a", m, v) } +
                lab("b", 0, 88.0) + listOf(0.8 to 7, 1.25 to 6, 64.0 to 5, 12.5 to 4, 3.1 to 0).map { (v, m) -> lab("c", m, v) } + listOf(0.021 to 3, 0.034 to 2, 0.03 to 0).map { (v, m) -> lab("d", m, v) },
        )
    }
    private fun labUi(win: Int = 2, ghost: Boolean = false) = pl.asystent.leki.ui.LabsUi(dwin = win, ghost = ghost)
    @Test fun parametrWykres() = slices("parametr-wykres", 1) { LabsScreen(chartLabs, store, onImport = {}, listState = it, initialOpen = "a") }
    @Test fun parametrWykresCiemny() = slices("parametr-wykres-ciemny", 1, ThemeMode.Dark) { LabsScreen(chartLabs, store, onImport = {}, listState = it, initialOpen = "a") }
    @Test fun parametrRokTemu() = slices("parametr-rok-temu", 1) { LabsScreen(chartLabs, store, onImport = {}, listState = it, initialOpen = "a", ui = remember { labUi(0, true) }) }
    @Test fun parametrJedenWynik() = slices("parametr-jeden-wynik", 1) { LabsScreen(chartLabs, store, onImport = {}, listState = it, initialOpen = "b") }
    @Test fun parametrPozaNorma() = slices("parametr-poza-norma", 1) { LabsScreen(chartLabs, store, onImport = {}, listState = it, initialOpen = "c") }
    @Test fun parametrBezNormy() = slices("parametr-bez-normy", 1, ThemeMode.Dark) { LabsScreen(chartLabs, store, onImport = {}, listState = it, initialOpen = "d") }
    @Test fun parametrPusty() = slices("parametr-pusty", 1) { LabsScreen(chartLabs, store, onImport = {}, listState = it, initialOpen = "e") }
    @Test fun waskiParametr() = narrow("waski-parametr") { LabsScreen(chartLabs, store, onImport = {}, listState = LazyListState(0, 0), initialOpen = "a", ui = remember { labUi(0, true) }) }
    private fun wideLab(name: String, mode: ThemeMode = ThemeMode.Light, wDp: Int = 844, hDp: Int = 390, content: @Composable () -> Unit) {
        config(DeviceConfig.PIXEL_5.copy(screenWidth = wDp * 3 / 2, screenHeight = hDp * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false, orientation = com.android.resources.ScreenOrientation.LANDSCAPE))
        shot(name, mode) { content() }
    }
    @Test fun parametrPoziomo() = wideLab("parametr-poziomo") { LabsScreen(chartLabs, store, onImport = {}, listState = LazyListState(0, 0), initialOpen = "a") }
    @Test fun parametrPelnyEkran() = wideLab("parametr-pelny-ekran") {
        val m = chartLabs.markers[0]; val l = chartLabs.labsOf("a")
        val spec = pl.asystent.leki.ui.labSpec(pl.asystent.leki.core.labTimeline(l, m, pl.asystent.leki.core.labGhost(l, l.first().date, l.last().date))!!, m, l.last())
        val view = pl.asystent.leki.ui.rememberChartView(spec); view.at = spec.series[0].levels[0].points[5].x
        pl.asystent.leki.ui.ChartFullBody(spec, view, false, null, {}, pl.asystent.leki.ui.ChartRanges(listOf("Rok", "3 lata", "Całość"), 2) {})
    }
    @Test fun badaniaFiltry() = slices("badania-filtry", 1) { LabsScreen(state, store, onImport = {}, listState = it, ui = remember { pl.asystent.leki.ui.LabsUi(tools = true) }) }
    @Test fun badaniaDaty() = slices("badania-daty", 1) { LabsScreen(state, store, onImport = {}, listState = it, initialMode = 1) }
    @Test fun szkieletUstawienia() = shell("szkielet-ustawienia", 393, 852, tab = 4, st = dueState)
    @Test fun szkieletUstawieniaCiemny() = shell("szkielet-ustawienia-ciemny", 393, 852, tab = 4, st = dueState.copy(settings = dueState.settings.copy(theme = ThemeMode.Dark)))
    @Test fun szkieletUstawieniaPoziomo() = shell("szkielet-ustawienia-poziomo", 915, 412, tab = 4, st = dueState)
    @Test fun szkieletUstawieniaWaski() = shell("szkielet-ustawienia-waski", 320, 640, 1.3f, tab = 4, st = dueState)

    @Test fun szkieletPionowo() = shell("szkielet-pionowo", 393, 760)
    @Test fun szkieletRaport() = shell("szkielet-raport", 393, 760, st = bpState, tab = 3)
    @Test fun szkieletCiemny() = shell("szkielet-ciemny", 393, 760, st = dayState.copy(settings = dayState.settings.copy(theme = ThemeMode.Dark)))
    /** Najtrudniejszy przypadek paska: wąski telefon, czcionka 130% i pięć zakładek (włączony Cykl). */
    @Test fun szkieletWaski() = shell("szkielet-waski", 320, 640, 1.3f, dayState.copy(settings = dayState.settings.copy(cyklOn = true)))
    @Test fun szkieletPoziomo() = shell("szkielet-poziomo", 915, 412)
    @Test fun szkieletPoziomoDuzaCzcionka() = shell("szkielet-poziomo-duza-czcionka", 915, 412, 1.3f)

    /** Komunikaty nad treścią ekranu: z samym „Cofnij”, z dwiema czynnościami, długi, ostrzeżenie i bez przycisku. */
    @Composable private fun Notices() = Box {
        MedsScreen(dayState, store, nav, onGoData = {}, listState = LazyListState(1, 0))
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 24.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            listOf(
                NoticeData("Odhaczono: Kolacja", "Cofnij") to 0.7f,
                NoticeData("Wzięte 20:35", "Cofnij", alt = "O czasie, 08:00" to {}) to 0.95f,
                NoticeData("Zapas się skończył: Lek A", "Cofnij", alt = "Zakończ lek" to {}) to 0.4f,
                NoticeData("Wczytano kopię. Poprzednie dane można jeszcze przywrócić.", "Cofnij") to 0.2f,
                NoticeData("Nie udało się zapisać danych. Sprawdź wolne miejsce w telefonie i zrób kopię w Ustawieniach.", "Zamknij", warn = true) to 1f,
                NoticeData("Wczytano kopię zapasową") to 1f,
            ).forEach { (n, left) -> NoticePill(n, { left }, null, {}, {}) }
        }
    }
    @Test fun komunikatCiemny() = shot("komunikat-ciemny", ThemeMode.Dark) { Notices() }
    @Test fun komunikatJasny() = shot("komunikat-jasny") { Notices() }
    @Test fun waskiKomunikat() = narrow("waski-komunikat") { Notices() }

    /** Pora sprzed kilku godzin bez odhaczenia; jeden lek ma pusty zapas, drugi jest „do wyczerpania”. Dane zmyślone. */
    private val lateState: AppState = LocalDate.now().let { d ->
        val first = LocalTime.of((LocalTime.now().hour - 4).coerceAtLeast(0), 0); val last = LocalTime.of(23, 45)
        fun med(id: String, name: String, unit: String, left: Double?, stop: Boolean = false) = pl.asystent.leki.core.Med(id, name, unit = unit, stopEmpty = stop, stock = left, stockDate = left?.let { d },
            phases = listOf(pl.asystent.leki.core.Phase(d.minusDays(30), mapOf("a" to 1.0, "b" to 1.0), pl.asystent.leki.core.Defaults.allDow)))
        AppState(created = d.minusDays(30), lastBackup = d, slots = listOf(pl.asystent.leki.core.Slot("a", "Śniadanie", first), pl.asystent.leki.core.Slot("b", "Kolacja", last)),
            meds = listOf(med("a", "Lek A", "kaps.", 0.0), med("b", "Lek B", "tabl.", 6.0, stop = true), med("c", "Lek C", "tabl.", null)))
    }
    @Test fun lekiSpoznione() = shot("leki-spoznione") { MedsScreen(lateState, store, nav, onGoData = {}, listState = LazyListState(1, 0)) }
    @Test fun lekiSpoznioneCiemny() = shot("leki-spoznione-ciemny", ThemeMode.Dark) { MedsScreen(lateState, store, nav, onGoData = {}, listState = LazyListState(1, 0)) }
    @Test fun waskiLekiSpoznione() = narrow("waski-leki-spoznione") { MedsScreen(lateState, store, nav, onGoData = {}, listState = LazyListState(1, 0)) }
    @Test fun lekiDoZalatwienia() = shot("leki-do-zalatwienia") { Column(Modifier.padding(16.dp)) { pl.asystent.leki.ui.TodoCard(lateState.todoItems(LocalDate.now(), LocalTime.now().hour * 60 + 59)) { _, _ -> } } }

    /** Okna w stylu aplikacji (sama treść: podgląd nie rysuje osobnych okien). */
    @Composable private fun Dialogs() = Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
        pl.asystent.leki.ui.DialogBody("Usunąć lek?", { DialogButton("Anuluj", {}); DialogButton("Usuń", {}, primary = true, danger = true) }) { pl.asystent.leki.ui.BodyText("Lek A zniknie razem z historią odhaczeń.") }
        pl.asystent.leki.ui.DialogBody("Lek A", { DialogButton("Anuluj", {}); DialogButton("Zapisz", {}, primary = true) }) { TimePick(androidx.compose.material3.rememberTimePickerState(8, 0, true), listOf("O czasie" to LocalTime.of(8, 0), "Teraz" to LocalTime.of(20, 35))) {} }
    }
    @Test fun okna() = shot("okna") { Dialogs() }
    @Test fun oknaCiemny() = shot("okna-ciemny", ThemeMode.Dark) { Dialogs() }
    @Test fun waskiOkna() = narrow("waski-okna") { Dialogs() }

    /** Zmyślony zapis EKG (syntetyczny, ok. 72/min, jedno przedwczesne uderzenie i krótki artefakt) do sprawdzenia widoku. */
    private val ecgState: AppState = run {
        val fs = 125; val n = fs * 30
        val beats = ArrayList<Double>(); var t = 0.5; var k = 0
        while (t < 29.5) { beats.add(t); t += if (k == 12) 0.5 else if (k == 13) 1.1 else 0.83; k++ }
        fun g(x: Double, c: Double, a: Double, sg: Double) = a * Math.exp(-((x - c) * (x - c)) / (2 * sg * sg))
        val mv = DoubleArray(n) { i ->
            val x = i / fs.toDouble()
            var v = 0.15 * Math.sin(2 * Math.PI * 0.3 * x)
            for (b in beats) if (Math.abs(x - b) < 0.6) v += g(x, b - 0.16, 0.15, 0.025) + g(x, b - 0.025, -0.15, 0.010) + g(x, b, 1.2, 0.012) + g(x, b + 0.027, -0.25, 0.010) + g(x, b + 0.28, 0.3, 0.045)
            if (x in 20.0..20.25) v -= 2.6 * Math.sin((x - 20.0) / 0.25 * Math.PI)
            v
        }
        state.copy(ecgs = listOf(Ecg("e1", LocalDate.of(2026, 10, 13), LocalTime.of(19, 8), watchHr = 73, watchNote = "Rytm zatokowy", fs = fs, cmv = EcgAnalysis.toRecord(mv, fs.toDouble(), fs))))
    }
    @Test fun badaniaMapa() = slices("badania-mapa", 1) { LabsScreen(state, store, onImport = {}, listState = it, initialMode = 1, ui = remember { pl.asystent.leki.ui.LabsUi(table = true) }) }
    @Test fun badaniaPorownanie() = slices("badania-porownanie", 1) { LabsScreen(state, store, onImport = {}, listState = it, ui = remember { pl.asystent.leki.ui.LabsUi(compare = true) }) }
    @Test fun badaniaEkg() = slices("badania-ekg", 1) { LabsScreen(ecgState, store, onImport = {}, listState = it, initialMode = 2) }
    @Test fun ekgPowiekszenie() = shot("ekg-powiekszenie") {
        val e = ecgState.ecgs.single()
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) { EcgZoomView(e, EcgAnalysis.analyze(e)) }
    }
    @Test fun ekgPowiekszenieZdarzenie() = shot("ekg-powiekszenie-zdarzenie") {
        val e = ecgState.ecgs.single()
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) { EcgZoomView(e, EcgAnalysis.analyze(e), startEvent = 0) }
    }
    @Test fun ustawieniaBlokada() = slices("ustawienia-blokada", 1) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "Security") }
    @Test fun ekgTrend() = shot("ekg-trend") {
        val d = LocalDate.of(2026, 10, 1)
        val pts = listOf(70.0 to 0, 74.0 to 0, 68.0 to 1, 81.0 to 0, 72.0 to 0).mapIndexed { i, (hr, att) -> pl.asystent.leki.core.EcgTrendPoint("e$i", d.plusDays(i * 3L), LocalTime.of(8, 0), hr, att) }
        Column(Modifier.padding(16.dp)) { pl.asystent.leki.ui.EcgTrendChart(pts) }
    }
    @Test fun oAplikacji() = slices("o-aplikacji", 1) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "About") }

    @Test fun ekgSzczegoly() = shot("ekg-szczegoly") {
        val e = ecgState.ecgs.single(); val r = EcgAnalysis.analyze(e)
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            EcgWaveView(e, r); EcgFindings(r)
        }
    }

    /** Pełnoekranowy edytor rysowany w głównym oknie (warstwa nakładek): stopka z przyciskami ma być widoczna. */
    @Test fun ekgEdytor() = shot("ekg-edytor") {
        val host = remember { OverlayHost() }
        CompositionLocalProvider(LocalOverlayHost provides host) {
            EcgEditor(ecgState.ecgs.single(), true, store) {}
            OverlayLayer(host)
        }
    }

    @Test fun badania() = slices("badania", 1) { LabsScreen(state, store, onImport = {}, listState = it) }
    @Test fun badaniaPuste() = slices("badania-puste", 1) { LabsScreen(AppState(), store, onImport = {}, listState = it) }
    // puste ekrany (bez żadnych danych) do README
    @Test fun cisnieniePuste() = slices("cisnienie-puste", 1) { BpScreen(AppState(), store, listState = it) }
    @Test fun raportPuste() = slices("raport-puste", 1) { ReportScreen(AppState(), store, listState = it, initialMode = 0) }
    @Test fun ustawieniaPuste() = slices("ustawienia-puste", 1) { SettingsScreen(AppState(), store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it) }
    @Test fun ustawieniaModulyPuste() = slices("ustawienia-moduly-puste", 1) { SettingsScreen(AppState(), store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "Modules") }
    @Test fun raportLekarz() = slices("raport-lekarz", 2) { ReportScreen(bpState, store, listState = it, initialMode = 0) }
    private fun AppState.rp(summary: Boolean, compact: Boolean, bw: Boolean = false) = copy(settings = settings.copy(printBw = bw, rp = settings.rp.copy(summary = summary, compact = compact)))
    @Test fun raportCiemny() = slices("raport-ciemny", 1, ThemeMode.Dark) { ReportScreen(bpState, store, listState = it, initialMode = 0) }
    @Test fun raportPelny() = slices("raport-pelny", 1) { ReportScreen(bpState.rp(true, false), store, listState = it, initialMode = 0) }
    @Test fun raportBezSkrotu() = slices("raport-bez-skrotu", 1) { ReportScreen(bpState.rp(false, true, bw = true), store, listState = it, initialMode = 0) }
    @Test fun szkieletRaportPoziomo() = shell("szkielet-raport-poziomo", 844, 390, st = bpState, tab = 3)
    @Test fun raportAi() = slices("raport-ai", 2) { ReportScreen(state, store, listState = it, initialMode = 1) }
    @Test fun ustawienia() = slices("ustawienia", 1) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it) }
    @Test fun ustawieniaLeki() = slices("ustawienia-leki", 1) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "Meds") }
    @Test fun ustawieniaOgolne() = slices("ustawienia-ogolne", 2) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "General") }
    // Ustawienia → Wygląd (0.36): cały ekran naraz, żeby podgląd i suwaki były na jednym zrzucie
    private fun look(name: String, c: pl.asystent.leki.core.Settings.() -> pl.asystent.leki.core.Settings, wDp: Int = 393, hDp: Int = 860, fontScale: Float = 1f) {
        val st = state.copy(settings = state.settings.c())
        config(DeviceConfig.PIXEL_5.copy(screenWidth = wDp * 3 / 2, screenHeight = hDp * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false, fontScale = fontScale))
        snap(name) {
            CompositionLocalProvider(LocalToast provides {}, LocalActivityResultRegistryOwner provides registryOwner) {
                LekiTheme(st.settings) { Box(Modifier.fillMaxSize().background(pal.bg)) { SettingsScreen(st, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = LazyListState(0, 0), initialPage = "Look") } }
            }
        }
    }
    @Test fun wyglad() = look("wyglad", { copy(theme = ThemeMode.Light) })
    @Test fun wygladCiemny() = look("wyglad-ciemny", { copy(theme = ThemeMode.Dark, accent = Accent.Plum, glassClear = 45, glassBlur = 16) })
    @Test fun wygladMocneSzklo() = look("wyglad-mocne-szklo", { copy(theme = ThemeMode.Light, accent = Accent.Sea, glassClear = 65) })
    @Test fun wygladBezSzkla() = look("wyglad-bez-szkla", { copy(theme = ThemeMode.Light, accent = Accent.Graphite, glassClear = 0) })
    @Test fun wygladWaski() = look("wyglad-waski", { copy(theme = ThemeMode.Light, accent = Accent.Berry) }, 320, 900, 1.3f)
    private fun styled(name: String, tab: Int, c: pl.asystent.leki.core.Settings.() -> pl.asystent.leki.core.Settings) = shell(name, 393, 760, st = dayState.copy(settings = dayState.settings.c()), tab = tab)
    @Test fun kolorMorskiLeki() = styled("kolor-morski-leki", 0) { copy(theme = ThemeMode.Light, accent = Accent.Sea, glassClear = 65) }
    @Test fun kolorSliwkaLekiCiemny() = styled("kolor-sliwka-leki-ciemny", 0) { copy(theme = ThemeMode.Dark, accent = Accent.Plum, glassClear = 45) }
    @Test fun kolorJagodaCisnienie() = styled("kolor-jagoda-cisnienie", 1) { copy(theme = ThemeMode.Light, accent = Accent.Berry) }
    @Test fun kolorGrafitBadaniaCiemny() = styled("kolor-grafit-badania-ciemny", 2) { copy(theme = ThemeMode.Dark, accent = Accent.Graphite) }
    @Test fun kolorBezSzklaCiemny() = styled("kolor-bez-szkla-ciemny", 0) { copy(theme = ThemeMode.Dark, glassClear = 0) }
    @Test fun ustawieniaCykl() = slices("ustawienia-cykl", 1) {
        val demo = pl.asystent.leki.core.CyklData("""{"entries":[{"type":"period_start","date":"2024-01-08"},{"type":"period_start","date":"2024-02-05"},{"type":"period_end","date":"2024-02-09"}],"cycles":{},"settings":{}}""")
        SettingsScreen(state.copy(settings = state.settings.copy(cyklOn = true), cykl = demo), store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "Cykl")
    }
    @Test fun ustawieniaModuly() = slices("ustawienia-moduly", 1) { SettingsScreen(state.copy(settings = state.settings.copy(bpOn = false)), store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "Modules") }
    @Test fun ustawieniaCyklUkryty() = slices("ustawienia-cykl-ukryty", 1) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "Cykl") }
    private fun twoPeople(): Store = Store(File(System.getProperty("java.io.tmpdir"), "leki-people-" + System.nanoTime())).also { st ->
        st.updateAll { it.copy(settings = it.settings.copy(cyklOn = false)) }
        st.update { it.copy(patient = "Jan", meds = state.meds) }
        st.addProfile("Anna")
    }
    @Test fun ustawieniaOsoby() = slices("ustawienia-osoby", 1) {
        val st = remember { twoPeople() }
        val cur = st.state.collectAsState().value
        SettingsScreen(cur, st, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "People")
    }
    @Test fun naglowekOsoby() = shot("naglowek-osoby") {
        val st = remember { twoPeople() }
        val profs = st.profiles.collectAsState().value
        val actId = st.activeId.collectAsState().value
        Column(Modifier.padding(16.dp)) { Text("Asystent leków"); pl.asystent.leki.ui.PersonSwitcher(st, profs, actId, onManage = {}) }
    }
    @Test fun ustawieniaDane() = slices("ustawienia-dane", 2) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "Data") }

    @Test fun skanWybor() = shot("skan-wybor") { Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) { PickBody({}, {}, {}) } }

    private fun review(): ReviewState {
        val lines = listOf(
            "Data pobrania: 20.10.2026 07:45",
            "Potas  4,2  mmol/l  3,5 - 5,1", "Sód  138  mmol/l  136 - 145", "Kreatynina  92  umol/l  60 - 104", "Glukoza  5,2  mmol/l  3,9 - 5,5",
            "TSH  2,15  µIU/ml  0,27 - 4,20", "CRP  <0,5  mg/l  do 5,0", "Hemoglobina  148  g/dl  135 - 175",
        )
        val parsed = LabScan.parseRows(lines)
        val s = state.copy(labs = state.labs + pl.asystent.leki.core.Lab("x", LocalDate.of(2026, 10, 20), "sod", 140.0))
        return ReviewState(s, LabScan.parseDate(lines, LocalDate.of(2026, 10, 21)), LabScan.candidates(parsed, s), lines.joinToString("\n"), 1)
    }

    @Test fun skanPrzeglad() {
        for (k in 0 until 2) shot("skan-przeglad-${k + 1}") {
            val rv = remember { review() }
            val s = state.copy(labs = state.labs + pl.asystent.leki.core.Lab("x", LocalDate.of(2026, 10, 20), "sod", 140.0))
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState(k * 950)).padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) { ReviewBody(s, rv) }
                Box(Modifier.background(pal.surface).padding(16.dp)) { ReviewFooter(rv, {}, {}) }
            }
        }
    }

    /** Syntetyczne pomiary z Brauna (źródło, nieregularny rytm bit 0, powiązanie z dawką leku ±60 min) w nowej palecie Kobalt. */
    private val braunState: AppState = run {
        val d = LocalDate.now()
        val med = pl.asystent.leki.core.Med(
            id = "bp-med", name = "Lek A",
            phases = listOf(pl.asystent.leki.core.Phase(d.minusDays(5), mapOf("morning" to 1.0), pl.asystent.leki.core.Defaults.allDow)),
            bpRelated = true,
        )
        state.copy(
            settings = state.settings.copy(bpBleOn = true),
            meds = listOf(med) + state.meds,
            days = state.days + (d to pl.asystent.leki.core.DayRec(taken = setOf("bp-med|morning"), times = mapOf("bp-med|morning" to LocalTime.of(7, 45)))),
            bp = listOf(
                Bp("br1", d, LocalTime.of(8, 10), 150, 95, 70, "rano", source = "braun", deviceUser = 0, statusRaw = 0x0001),
                Bp("br2", d, LocalTime.of(8, 12), 138, 88, 71, "rano", source = "braun", deviceUser = 0, statusRaw = 0x0000),
            ) + state.bp,
        )
    }

    @Test fun cisnienieBraun() = slices("cisnienie-braun", 1) { BpScreen(braunState, store, listState = it) }
    @Test fun cisnienieBraunCiemny() = slices("cisnienie-braun-ciemny", 1, ThemeMode.Dark) { BpScreen(braunState, store, listState = it) }
    @Test fun waskiCisnienieBraun() = narrow("waski-cisnienie-braun") { BpScreen(braunState, store, listState = LazyListState(0, 0)) }

    // ---------- Cykl (wymyślony dziennik) ----------

    /** Zmyślony dziennik: okresy o podanych odstępach, ostatni zaczyna się w dniu [last]; do tego obfitość, ból, test LH i wpisy intymne w stałych dniach. */
    private fun cycleDb(last: LocalDate, gaps: List<Int> = listOf(28, 27, 29, 31, 28, 26, 28, 30, 27, 29, 28, 28, 27), lh: Boolean = true): pl.asystent.leki.core.CyDb {
        val starts = gaps.asReversed().runningFold(last) { d, g -> d.minusDays(g.toLong()) }.reversed()
        val e = ArrayList<pl.asystent.leki.core.CyEntry>()
        fun add(t: String, d: LocalDate, v: Int? = null, r: String? = null) { e += pl.asystent.leki.core.CyEntry(t, d, value = v?.let { kotlinx.serialization.json.JsonPrimitive(it) }, result = r) }
        starts.forEachIndexed { i, d ->
            add("period_start", d); add("period_end", d.plusDays(3L + i % 3 / 2)); add("flow", d, 2 + i % 3); add("pain", d, 3 + i % 4)
            for (x in listOf(8L, 13L, 20L)) if (d.plusDays(x) <= last.plusDays(8) && (i + x.toInt()) % 3 != 0) { add("sex", d.plusDays(x)); if (x != 20L) add("protected", d.plusDays(x)) }
            if (i % 4 == 1 && i < starts.lastIndex) add("him", d.plusDays(17))
        }
        if (lh) add("lh", last.plusDays(11), r = "pos")
        return pl.asystent.leki.core.CyDb(e)
    }
    private val cyDay: LocalDate = LocalDate.of(2030, 3, 12)
    private fun cykl(name: String, tab: Int = 0, sheet: String = "", mode: ThemeMode = ThemeMode.Light, day: LocalDate = cyDay, db: pl.asystent.leki.core.CyDb? = cycleDb(LocalDate.of(2030, 3, 1)), w: Int = 393, h: Int = 1080, fontScale: Float = 1f, scroll: Int = 0) {
        config(DeviceConfig.PIXEL_5.copy(
            screenWidth = w * 3 / 2, screenHeight = h * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false, fontScale = fontScale,
            orientation = if (w > h) com.android.resources.ScreenOrientation.LANDSCAPE else com.android.resources.ScreenOrientation.PORTRAIT,
        ))
        store.replace(AppState(cykl = pl.asystent.leki.core.CyklData(db?.encode().orEmpty())))
        snap(name) {
            val host = remember { pl.asystent.leki.ui.OverlayHost() }; val haze = dev.chrisbanes.haze.rememberHazeState()
            CompositionLocalProvider(
                LocalToast provides {}, LocalActivityResultRegistryOwner provides registryOwner, pl.asystent.leki.ui.LocalOverlayHost provides host, pl.asystent.leki.ui.LocalScreenHaze provides haze,
                pl.asystent.leki.ui.LocalStillOpen provides 1f,
            ) {
                LekiTheme(mode) {
                    Box(Modifier.fillMaxSize().background(pal.bg)) {
                        Box(Modifier.fillMaxSize().hazeSource(haze)) { pl.asystent.leki.ui.CyklScreen(store, day = day, startTab = tab, startSheet = sheet, listState = remember { LazyListState(0, scroll) }) }
                        pl.asystent.leki.ui.OverlayLayer(host)
                    }
                }
            }
        }
    }
    @Test fun cyklDzis() = cykl("cykl-dzis")
    @Test fun cyklDzisCiemny() = cykl("cykl-dzis-ciemny", mode = ThemeMode.Dark)
    @Test fun cyklDzisWaski() = cykl("cykl-dzis-waski", w = 320, h = 1300, fontScale = 1.3f)
    @Test fun cyklSpozniony() = cykl("cykl-spozniony", day = LocalDate.of(2030, 4, 9))
    @Test fun cyklNieregularny() = cykl("cykl-nieregularny", db = cycleDb(LocalDate.of(2030, 3, 1), listOf(24, 38, 27, 45, 22, 33, 51, 29), lh = false))
    @Test fun cyklPusty() = cykl("cykl-pusty", db = null, h = 760)
    @Test fun cyklKalendarz() = cykl("cykl-kalendarz", 1)
    @Test fun cyklKalendarzCiemny() = cykl("cykl-kalendarz-ciemny", 1, mode = ThemeMode.Dark)
    @Test fun cyklKalendarzWaski() = cykl("cykl-kalendarz-waski", 1, w = 320, h = 1100, fontScale = 1.3f)
    @Test fun cyklDzien() = cykl("cykl-dzien", 1, "dzien:2030-03-12", h = 1000)
    @Test fun cyklDzienCiemny() = cykl("cykl-dzien-ciemny", 1, "dzien:2030-03-01", ThemeMode.Dark, h = 1000)
    @Test fun cyklWykresy() { for (k in 0..2) cykl("cykl-wykresy-${k + 1}", 2, h = 1000, scroll = k * 1300) }
    @Test fun cyklWykresyCiemny() { for (k in 0..1) cykl("cykl-wykresy-ciemny-${k + 1}", 2, mode = ThemeMode.Dark, h = 1000, scroll = k * 1300) }
    @Test fun cyklWykresyWaski() = cykl("cykl-wykresy-waski", 2, w = 320, h = 3200, fontScale = 1.3f)
    @Test fun cyklDane() = cykl("cykl-dane", 3, h = 900)
    @Test fun cyklDaneCiemny() = cykl("cykl-dane-ciemny", 3, mode = ThemeMode.Dark, h = 900)
    @Test fun cyklTryb() = cykl("cykl-tryb", 3, "tryb", h = 760)
    @Test fun cyklWiek() = cykl("cykl-wiek", 3, "wiek", h = 760)
    @Test fun cyklRaport() = cykl("cykl-raport", 3, "raport", h = 900)
    @Test fun cyklKopia() = cykl("cykl-kopia", 3, "kopia", h = 760)
    @Test fun cyklPoziomo() = cykl("cykl-poziomo", w = 915, h = 412)
    @Test fun cyklKalendarzPoziomo() = cykl("cykl-kalendarz-poziomo", 1, w = 915, h = 412)
    @Test fun cyklWykresyPoziomo() = cykl("cykl-wykresy-poziomo", 2, w = 915, h = 412)

    /** Cała aplikacja z pięcioma zakładkami i dwiema osobami: szerokość i czcionka jak na telefonie ze zgłoszenia (napis „Ciśnienie” w zaznaczeniu, przyciski nagłówka). */
    private fun five(mode: ThemeMode = ThemeMode.Light, dayOfCycle: Long = 12): AppState = bpState.copy(
        patient = "Jan Testowy", cykl = pl.asystent.leki.core.CyklData(cycleDb(LocalDate.now().minusDays(dayOfCycle - 1)).encode()), settings = bpState.settings.copy(cyklOn = true, theme = mode),
    )
    @Test fun szkieletPiecZakladek() = shell("szkielet-piec-zakladek", 360, 760, 1.15f, five(ThemeMode.Dark), tab = 1)
    @Test fun szkieletCykl() = shell("szkielet-cykl", 393, 852, st = five(), tab = 5)
    @Test fun szkieletCyklCiemny() = shell("szkielet-cykl-ciemny", 360, 760, 1.15f, five(ThemeMode.Dark), tab = 5)
    @Test fun szkieletCyklPoziomo() = shell("szkielet-cykl-poziomo", 915, 412, st = five(), tab = 5)

    // ---------- widżety ekranu głównego (etap 4): ten sam widok Glance, który trafia na telefon, w rozmiarach typowych dla ekranów głównych ----------

    private val wDay = LocalDate.of(2030, 3, 12)
    private val wState = AppState(
        created = wDay.minusDays(9), settings = pl.asystent.leki.core.Settings(lateMin = 60),
        slots = listOf("rano" to 8, "poludnie" to 13, "wieczor" to 20, "noc" to 22).zip(listOf("Rano", "Południe", "Wieczór", "Na noc")) { (id, h), n -> pl.asystent.leki.core.Slot(id, n, java.time.LocalTime.of(h, 0)) },
        meds = listOf("A" to listOf("rano", "wieczor"), "B" to listOf("rano"), "C" to listOf("poludnie"), "D" to listOf("wieczor"), "E" to listOf("wieczor"), "F" to listOf("noc")).map { (n, sl) ->
            pl.asystent.leki.core.Med(n, "Lek $n", phases = listOf(pl.asystent.leki.core.Phase(wDay.minusDays(9), sl.associateWith { 1.0 }, (0..6).toList())))
        },
        bp = listOf(131 to 84, 127 to 82, 129 to 80, 124 to 81, 126 to 79, 121 to 77, 122 to 78).mapIndexed { i, (a, b) -> pl.asystent.leki.core.Bp("$i", wDay.minusDays(7L - i), java.time.LocalTime.of(20, 10), a, b, null) },
    )
    private class W(val w: Int, val h: Int, val label: String, val content: @Composable () -> Unit)
    private val wIntents = pl.asystent.leki.widget.WidgetIntents(android.content.Intent(), { android.content.Intent() }, { android.content.Intent() })

    /** Pora odhaczona o [at]; [ticked] = z widżetu przed chwilą. */
    private fun doses(w: Int, h: Int, at: String, done: List<String> = listOf("rano"), ticked: String? = null, opt: pl.asystent.leki.core.WidgetOptions = pl.asystent.leki.core.WidgetOptions(), st: AppState = wState): W {
        val now = wDay.atTime(java.time.LocalTime.parse(at))
        var s = st; val ticks = ArrayList<pl.asystent.leki.core.WidgetTick>()
        done.forEach { id -> if (id == ticked) ticks.add(pl.asystent.leki.core.WidgetTick(wDay, id, s.openDoses(wDay, id).map { it.key }, now.minusMinutes(1))); s = s.markSlot(wDay, id, wDay, now) }
        val d = pl.asystent.leki.core.Widgets.doses(s, now, opt, ticks, "Osoba A")
        return W(w, h, "$w × $h, $at") { pl.asystent.leki.widget.DosesContent(d, pl.asystent.leki.widget.WidgetColors.of(androidx.glance.LocalContext.current, s.settings), wIntents) }
    }
    private fun dosesOf(w: Int, h: Int, d: pl.asystent.leki.core.DosesWidget) = W(w, h, "$w × $h, ${d.mood}") { pl.asystent.leki.widget.DosesContent(d, pl.asystent.leki.widget.WidgetColors.of(androidx.glance.LocalContext.current, null), wIntents) }
    private fun bpW(w: Int, h: Int, show: Boolean, st: AppState = wState) = W(w, h, "$w × $h") {
        pl.asystent.leki.widget.BpContent(pl.asystent.leki.core.Widgets.bp(st, wDay, show), pl.asystent.leki.widget.WidgetColors.of(androidx.glance.LocalContext.current, null), android.content.Intent(), android.content.Intent())
    }

    @OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
    private fun widgets(name: String, dark: Boolean = false, fontScale: Float = 1f, hDp: Int = 1000, list: () -> List<W>) {
        config(DeviceConfig.PIXEL_5.copy(
            screenWidth = 590, screenHeight = hDp * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false, fontScale = fontScale,
            nightMode = if (dark) com.android.resources.NightMode.NIGHT else com.android.resources.NightMode.NOTNIGHT,
        ))
        val ready = list().map { x -> x to kotlinx.coroutines.runBlocking { androidx.glance.appwidget.GlanceRemoteViews().compose(paparazzi.context, androidx.compose.ui.unit.DpSize(x.w.dp, x.h.dp), content = x.content).remoteViews } }
        snap(name) {
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(if (dark) 0xFF22304A else 0xFFC9D5E6)).padding(10.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
            ) {
                ready.forEach { (x, rv) -> Box(Modifier.size(x.w.dp, x.h.dp)) { androidx.compose.ui.viewinterop.AndroidView({ c -> android.widget.FrameLayout(c).also { it.addView(rv.apply(c, it)) } }, Modifier.fillMaxSize()) } }
            }
        }
    }

    private fun widgetSizes() = listOf(doses(358, 76, "13:05"), doses(172, 176, "13:05"), bpW(172, 176, false), doses(358, 176, "13:05"), doses(358, 372, "13:05", ticked = "rano"))
    @Test fun widzetDawki() = widgets("widzet-dawki") { widgetSizes() }
    @Test fun widzetDawkiCiemny() = widgets("widzet-dawki-ciemny", dark = true) { widgetSizes() }
    @Test fun widzetStany() = widgets("widzet-stany", hDp = 1250) { listOf(
        doses(358, 176, "14:20"), doses(358, 176, "13:06", listOf("rano", "poludnie"), "poludnie"), doses(358, 176, "19:10", listOf("rano", "poludnie"), "poludnie"),
        doses(358, 176, "22:30", listOf("rano", "poludnie", "wieczor", "noc")), dosesOf(358, 76, pl.asystent.leki.core.Widgets.locked), doses(358, 76, "14:20"), dosesOf(172, 176, pl.asystent.leki.core.Widgets.locked), doses(172, 176, "14:20"),
    ) }
    @Test fun widzetStanyMale() = widgets("widzet-stany-male") { listOf(
        doses(172, 176, "13:06", listOf("rano", "poludnie"), "poludnie"), doses(172, 176, "15:00", listOf("rano", "poludnie")), doses(172, 176, "22:30", listOf("rano", "poludnie", "wieczor", "noc")), doses(140, 140, "13:05"),
        doses(358, 110, "13:05"), doses(172, 76, "13:05"), doses(172, 76, "13:06", listOf("rano", "poludnie"), "poludnie"), doses(358, 76, "13:06", listOf("rano", "poludnie"), "poludnie"),
        doses(358, 76, "22:30", listOf("rano", "poludnie", "wieczor", "noc")), doses(358, 176, "10:00", emptyList(), st = wState.copy(meds = emptyList())),
    ) }
    @Test fun widzetNazwy() = pl.asystent.leki.core.WidgetOptions(names = true, person = true).let { o -> widgets("widzet-nazwy", hDp = 1100) { listOf(doses(358, 372, "13:05", ticked = "rano", opt = o), doses(358, 176, "20:05", listOf("rano", "poludnie"), opt = o), doses(358, 280, "13:05", opt = o), doses(172, 176, "13:05", opt = o)) } }
    @Test fun widzetDuzaCzcionka() = widgets("widzet-duza-czcionka", fontScale = 1.3f, hDp = 1300) { widgetSizes() + listOf(doses(358, 176, "14:20"), bpW(358, 76, true), bpW(172, 176, true)) }
    @Test fun widzetCisnienie() = widgets("widzet-cisnienie", hDp = 560) { listOf(bpW(358, 76, false), bpW(358, 76, true), bpW(172, 176, false), bpW(172, 176, true), bpW(172, 60, false), bpW(172, 60, true)) }
    @Test fun widzetCisnienieCiemny() = widgets("widzet-cisnienie-ciemny", dark = true, hDp = 560) { listOf(bpW(358, 76, false), bpW(358, 76, true), bpW(172, 176, false), bpW(172, 176, true)) }

    private fun widgetSetup(name: String, bp: Boolean, mode: ThemeMode = ThemeMode.Light) = shot(name, mode) {
        pl.asystent.leki.widget.WidgetConfigScreen(bp, listOf(ProfileInfo("p1", "Osoba A"), ProfileInfo("p2", "Osoba B")), "p1", pl.asystent.leki.widget.WidgetConfig(), { wState }, wDay.atTime(13, 5), preview = false) {}
    }
    @Test fun widzetUstawienia() = widgetSetup("widzet-ustawienia", false)
    @Test fun widzetUstawieniaCiemny() = widgetSetup("widzet-ustawienia-ciemny", true, ThemeMode.Dark)

    // ---- Okna, edytory i podstrony, których nie widać na zwykłych zrzutach. Dane zmyślone, nazwy celowo długie. ----

    private val longState: AppState = LocalDate.now().let { d ->
        val dow = pl.asystent.leki.core.Defaults.allDow
        fun med(id: String, name: String, unit: String, dose: Double, sub: String, note: String = "", left: Double? = null, prn: Boolean = false) = pl.asystent.leki.core.Med(
            id, name, unit = unit, substance = sub, note = note, stock = left, stockDate = left?.let { _ -> d }, prn = prn, expires = d.plusDays(9), rxUntil = d.plusDays(4),
            phases = listOf(pl.asystent.leki.core.Phase(d.minusDays(30), mapOf("a" to dose, "b" to dose, "c" to dose), dow)),
        )
        state.copy(
            slots = listOf(
                pl.asystent.leki.core.Slot("a", "Przed drugim śniadaniem", LocalTime.of(0, 1)), pl.asystent.leki.core.Slot("b", "Podwieczorek", LocalTime.of(0, 30)),
                pl.asystent.leki.core.Slot("c", "Wieczorem przed snem", LocalTime.of(23, 59)),
            ),
            meds = listOf(
                med("a", "Preparat testowy forte 100 mg", "kaps.", 1.5, "Substancja przykładowa bezwodna", "Popić dużą ilością wody, nie łączyć z nabiałem", 132.0),
                med("b", "Magnetozwiązek musujący bezcukrowy", "saszetki", 2.0, "Wodorowęglan przykładowy", left = 6.0), med("c", "Lek C", "tabl.", 1.0, "", left = 0.0),
                med("p", "Preparat doraźny przeciwbólowy", "tabl.", 1.0, "Substancja doraźna", prn = true, left = 3.0),
            ),
            days = emptyMap(),
            events = listOf(pl.asystent.leki.core.Event("e1", d.plusDays(12), "Kontrola w poradni specjalistycznej z wynikami", "Zabrać skierowanie i wypis"), pl.asystent.leki.core.Event("e2", d.minusDays(3), "Badanie krwi", "")),
        )
    }

    /** Ekran z oknem albo edytorem narysowanym na miejscu ([pl.asystent.leki.ui.LocalStillOpen]), w zwykłym rozmiarze telefonu. */
    private fun pane(name: String, content: @Composable () -> Unit) {
        config(DeviceConfig.PIXEL_5.copy(screenWidth = 589, screenHeight = 1500, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false))
        snap(name) {
            val host = remember { pl.asystent.leki.ui.OverlayHost() }
            CompositionLocalProvider(
                LocalToast provides {}, LocalActivityResultRegistryOwner provides registryOwner, pl.asystent.leki.ui.LocalOverlayHost provides host, pl.asystent.leki.ui.LocalStillOpen provides 1f,
            ) { LekiTheme(ThemeMode.Light) { Box(Modifier.fillMaxSize().background(pal.bg)) { content(); pl.asystent.leki.ui.OverlayLayer(host) } } }
        }
    }
    private fun page(name: String, page: String) = pane(name) { SettingsScreen(longState, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = LazyListState(0, 0), initialPage = page) }

    @Test fun dlugieLeki() = pane("dlugie-leki") { MedsScreen(longState, store, nav, onGoData = {}, listState = LazyListState(0, 0)) }
    @Test fun dlugieZalatwienia() = pane("dlugie-zalatwienia") { Column(Modifier.padding(16.dp)) { pl.asystent.leki.ui.TodoCard(longState.todoItems(LocalDate.now(), 12 * 60)) { _, _ -> } } }
    @Test fun dlugieUstawieniaLeki() = page("dlugie-ustawienia-leki", "Meds")
    @Test fun stronaPory() = page("strona-pory", "Slots")
    @Test fun stronaKontrole() = page("strona-kontrole", "Events")
    @Test fun stronaPrzypomnienia() = page("strona-przypomnienia", "Reminders")
    @Test fun oknoDorazne() = pane("okno-dorazne") { pl.asystent.leki.ui.PrnLogDialog(longState.meds.last(), LocalTime.of(20, 35), { _, _, _ -> }, {}, {}) }
    @Test fun oknoGodzina() = pane("okno-godzina") {
        pl.asystent.leki.ui.TimeDialog(LocalTime.of(20, 35), {}, "Preparat testowy forte 100 mg", listOf("O czasie" to LocalTime.of(20, 0), "Teraz" to LocalTime.of(20, 35))) {}
    }
    @Test fun oknoPotwierdzenie() = pane("okno-potwierdzenie") {
        Column {
            pl.asystent.leki.ui.ConfirmDialog("Usunąć lek?", "Preparat testowy forte 100 mg zniknie z planu.", "Usuń lek", {}, {}, danger = true)
            pl.asystent.leki.ui.ConfirmDialog("Zastąpić wpisaną treść?", "W polu jest już tekst.", "Zastąp treść", {}, {})
            pl.asystent.leki.ui.ConfirmDialog("Wyłączyć szyfrowanie?", "Dane zostaną zapisane jawnie.", "Wyłącz szyfrowanie", {}, {}, danger = true)
        }
    }
    @Test fun oknoHaslo() = pane("okno-haslo") { pl.asystent.leki.ui.PasswordDialog({}, {}) }
    @Test fun oknoOdszyfruj() = pane("okno-odszyfruj") { pl.asystent.leki.ui.DecryptDialog(kotlinx.serialization.json.JsonNull, {}, {}) }
    @Test fun oknoZaszyfruj() = pane("okno-zaszyfruj") { pl.asystent.leki.ui.EncryptBackupDialog(longState, store) {} }
    @Test fun oknoSzyfrowanie() = pane("okno-szyfrowanie") { pl.asystent.leki.ui.EnableEncryptionDialog(store) {} }
    @Test fun oknoOsoba() = pane("okno-osoba") { pl.asystent.leki.ui.AddPersonDialog(store) {} }
    @Test fun edytorPory() = pane("edytor-pory") { pl.asystent.leki.ui.SlotEditor(longState, longState.slots.first(), {}, {}, {}) }
    @Test fun edytorKontroli() = pane("edytor-kontroli") { pl.asystent.leki.ui.EventEditor(longState, longState.events.first(), {}, {}, {}) }
    @Test fun edytorWyniku() = pane("edytor-wyniku") { pl.asystent.leki.ui.LabEditor(state, state.labs.first(), state.labs.first().marker, {}, {}, {}) }
    @Test fun edytorParametru() = pane("edytor-parametru") { pl.asystent.leki.ui.MarkerEditor(state, state.markers.first(), {}, {}, {}) }
    @Test fun listaParametrow() = pane("lista-parametrow") { pl.asystent.leki.ui.MarkersDialog(state, {}, {}, {}) }
    @Test fun edytorBadania() = pane("edytor-badania") { pl.asystent.leki.ui.StudyEditor(studyState.studies.first(), store) {} }
    @Test fun edytorAnalizy() = pane("edytor-analizy") { pl.asystent.leki.ui.AnalysisEditor(analysisState.analyses.firstOrNull(), store, LocalDate.now()) {} }
    @Test fun edytorDlugi() = pane("edytor-dlugi") { pl.asystent.leki.ui.MedEditor(longState, store, "a", null, {}, {}) }
    @Test fun skanLeku() = pane("skan-leku") { pl.asystent.leki.ui.MedScanDialog({ _, _ -> }, {}) }
    @Test fun skanStart() = pane("skan-start") { pl.asystent.leki.ui.ScanDialog(state, store) {} }
    @Test fun cisnieniomierz() = pane("cisnieniomierz") { pl.asystent.leki.ui.BpDeviceSheet(store, {}, { _, _ -> }) }
    /** Cała aplikacja z dłuższym imieniem w nagłówku i pięcioma zakładkami. */
    @Test fun naglowkiAplikacji() {
        val st = longState.copy(patient = "Maksymilian Testowy", settings = longState.settings.copy(cyklOn = true))
        listOf(0 to "leki", 1 to "cisnienie", 2 to "badania", 3 to "raport", 4 to "ustawienia", 5 to "cykl").forEach { (t, n) -> shell("naglowek-$n", 393, 852, st = st, tab = t) }
    }
}

/** Zrzuty na typowym telefonie (393 dp), publikowane w wydaniu „zrzuty-ekranow”; nazwa klasy jest częścią nazw plików w README. */
class ScreenshotTest : ScreenCases(null)
