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
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Bp
import pl.asystent.leki.core.Ecg
import pl.asystent.leki.core.EcgAnalysis
import pl.asystent.leki.core.Backup
import pl.asystent.leki.core.LabScan
import pl.asystent.leki.core.ThemeMode
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import pl.asystent.leki.ui.BpScreen
import pl.asystent.leki.ui.CtlShape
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
import pl.asystent.leki.core.scheduleFor
import dev.chrisbanes.haze.hazeSource
import java.time.LocalDate
import java.time.LocalTime

/**
 * Zrzuty ekranów widoków na danych wzorcowych (render na JVM, bez telefonu): szerokość telefonu (393 dp), przewijane ekrany
 * w kilku "plasterkach" po ok. 667 dp. Pliki PNG trafiają do wydania "zrzuty-ekranow" w GitHubie.
 */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 590, screenHeight = 1000, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false),
        theme = "android:Theme.Material.Light.NoActionBar",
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

    private fun shot(name: String, mode: ThemeMode = ThemeMode.Light, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) {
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

    @Test fun waskiCisnienie() = narrow("waski-cisnienie") { BpScreen(state, store, listState = LazyListState(1, 0)) }
    @Test fun waskiCisnienieMiesiace() = narrow("waski-cisnienie-miesiace") { BpScreen(yearState, store, listState = LazyListState(3, 0), initialRange = 365, hist = remember { HistoryState(view = 2) }) }
    @Test fun waskiLeki() = narrow("waski-leki") { MedsScreen(state, store, nav, onGoData = {}, listState = LazyListState(0, 0)) }
    @Test fun waskiBadania() = narrow("waski-badania") { LabsScreen(state, store, onImport = {}, listState = LazyListState(0, 0)) }
    @Test fun waskiRaport() = narrow("waski-raport") { ReportScreen(state, store, listState = LazyListState(0, 0), initialMode = 0) }
    @Test fun waskiUstawienia() = narrow("waski-ustawienia") { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = LazyListState(0, 0)) }
    @Test fun waskiBadaniaMapa() = narrow("waski-badania-mapa") { LabsScreen(state, store, onImport = {}, listState = LazyListState(0, 0), initialMode = 1) }
    @Test fun waskiBadaniaPorownanie() = narrow("waski-badania-porownanie") { LabsScreen(state, store, onImport = {}, listState = LazyListState(0, 0), ui = remember { pl.asystent.leki.ui.LabsUi(compare = true) }) }
    @Test fun waskiEkg() = narrow("waski-ekg") { LabsScreen(ecgState, store, onImport = {}, listState = LazyListState(0, 0), initialMode = 3) }
    @Test fun waskiBlokada() = narrow("waski-blokada") { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = LazyListState(0, 0), initialPage = "Security") }

    /** Ekran na liście: kolejne "plasterki" przewinięcia (w pikselach). */
    private fun slices(name: String, n: Int, mode: ThemeMode = ThemeMode.Light, content: @Composable (LazyListState) -> Unit) {
        for (k in 0 until n) shot("$name-${k + 1}", mode) { content(remember { LazyListState(0, k * 950) }) }
    }

    @Test fun leki() = slices("leki", 3) { MedsScreen(state, store, nav, onGoData = {}, listState = it) }
    @Test fun lekiCiemny() = slices("leki-ciemny", 1, ThemeMode.Dark) { MedsScreen(state, store, nav, onGoData = {}, listState = it) }
    @Test fun lekiPuste() = slices("leki-puste", 1) { MedsScreen(AppState(), store, nav, onGoData = {}, listState = it) }
    @Test fun cisnienieCiemny() = slices("cisnienie-ciemny", 2, ThemeMode.Dark) { BpScreen(state, store, listState = it) }
    @Test fun cisnienieRokCiemny() = slices("cisnienie-rok-ciemny", 1, ThemeMode.Dark) { BpScreen(yearState, store, listState = it, initialRange = 365) }
    @Test fun badaniaMapaCiemny() = slices("badania-mapa-ciemny", 1, ThemeMode.Dark) { LabsScreen(state, store, onImport = {}, listState = it, initialMode = 1) }
    @Test fun badaniaCiemny() = slices("badania-ciemny", 1, ThemeMode.Dark) { LabsScreen(state, store, onImport = {}, listState = it) }
    @Test fun ekgCiemny() = slices("badania-ekg-ciemny", 1, ThemeMode.Dark) { LabsScreen(ecgState, store, onImport = {}, listState = it, initialMode = 3) }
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
    @Test fun cisnienieRok() = slices("cisnienie-rok", 2) { BpScreen(yearState, store, listState = it, initialRange = 365) }
    /** Długa historia pomiarów pogrupowana w tygodnie i w miesiące (karty ze zwiniętym podsumowaniem). */
    @Test fun cisnienieTygodnie() = slices("cisnienie-tygodnie", 1) { BpScreen(yearState, store, listState = LazyListState(3, 0), initialRange = 365, hist = remember { HistoryState(view = 1) }) }
    @Test fun cisnienieMiesiace() = slices("cisnienie-miesiace", 1) { BpScreen(yearState, store, listState = LazyListState(3, 0), initialRange = 365, hist = remember { HistoryState(view = 2) }) }

    private val analysisState: AppState = state.copy(analyses = listOf(Analysis("a1", LocalDate.of(2026, 1, 15), "Analiza AI", "# Analiza\n\n## Podsumowanie\nPrzykładowy wniosek.\n\n## Szczegóły\nDługi opis.\n\n## Pytania do lekarza\n1. Przykładowe pytanie?", listOf("Szczegóły"))))
    @Test fun raportAnaliza() = slices("raport-analiza", 1) { ReportScreen(analysisState, store, listState = it, initialMode = 0) }

    /** Zmyślone badania opisowe i obrazowe (jedno ze zdjęciem, jedno tylko z opisem) do sprawdzenia zakładki Badania → Opisowe. */
    private val studyState: AppState = state.copy(studies = listOf(
        pl.asystent.leki.core.Study("s1", LocalDate.of(2026, 1, 10), pl.asystent.leki.core.StudyKind.Usg, "USG jamy brzusznej", "Przychodnia Przykładowa", "Wątroba niepowiększona, bez zmian ogniskowych.", "Bez istotnych odchyleń.", listOf(pl.asystent.leki.core.StudyImage("i1", "/9j/QUJD", "Przekrój"))),
        pl.asystent.leki.core.Study("s2", LocalDate.of(2025, 11, 2), pl.asystent.leki.core.StudyKind.Tk, "Tomografia głowy", "", "Opis przykładowy tomografii.", ""),
    ))
    @Test fun badaniaOpisowe() = slices("badania-opisowe", 1) { LabsScreen(studyState, store, onImport = {}, listState = it, initialMode = 4) }
    @Test fun badaniaOpisowePuste() = slices("badania-opisowe-puste", 1) { LabsScreen(AppState(), store, onImport = {}, listState = it, initialMode = 4) }
    @Test fun waskiBadaniaOpisowe() = narrow("waski-badania-opisowe") { LabsScreen(studyState, store, onImport = {}, listState = LazyListState(0, 0), initialMode = 4) }

    /**
     * Cała aplikacja z nawigacją (etap 1): pionowo pasek dolny, poziomo (915×412 dp, jak duży telefon obrócony) pasek boczny,
     * a poziomo z czcionką 130% niski pasek dolny, bo zakładki z etykietami nie mieszczą się w wysokości paska bocznego.
     */
    private fun shell(name: String, wDp: Int, hDp: Int, fontScale: Float = 1f, st: AppState = dayState, tab: Int? = null) {
        paparazzi.unsafeUpdateConfig(
            deviceConfig = DeviceConfig.PIXEL_5.copy(
                screenWidth = wDp * 3 / 2, screenHeight = hDp * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false, fontScale = fontScale,
                orientation = if (wDp > hDp) com.android.resources.ScreenOrientation.LANDSCAPE else com.android.resources.ScreenOrientation.PORTRAIT,
            ),
        )
        store.replace(st)
        paparazzi.snapshot(name) { CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) { App(store, requestedTab = tab) } }
    }
    /** Warstwa nad ekranem Leki (arkusz, edytor) otwarta w części [open] (1: po animacji wejścia). */
    private fun layer(name: String, mode: ThemeMode = ThemeMode.Light, wDp: Int = 393, hDp: Int = 760, fontScale: Float = 1f, open: Float = 1f, content: @Composable () -> Unit) {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_5.copy(screenWidth = wDp * 3 / 2, screenHeight = hDp * 3 / 2, xdpi = 240, ydpi = 240, density = Density.HIGH, softButtons = false, fontScale = fontScale))
        paparazzi.snapshot(name) {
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
    @Test fun edytorNowegoLeku() = layer("edytor-nowego-leku") { editor(id = null) }
    @Test fun edytorPrzejscie() = layer("edytor-przejscie", open = 0.45f) { editor(androidx.compose.ui.geometry.Rect(24f, 500f, 565f, 640f)) }
    @Test fun szkieletPionowo() = shell("szkielet-pionowo", 393, 760)
    @Test fun szkieletRaport() = shell("szkielet-raport", 393, 760, tab = 3)
    @Test fun szkieletCiemny() = shell("szkielet-ciemny", 393, 760, st = dayState.copy(settings = dayState.settings.copy(theme = ThemeMode.Dark)))
    /** Najtrudniejszy przypadek paska: wąski telefon, czcionka 130% i pięć zakładek (włączony Cykl). */
    @Test fun szkieletWaski() = shell("szkielet-waski", 320, 640, 1.3f, dayState.copy(settings = dayState.settings.copy(cyklOn = true)))
    @Test fun szkieletPoziomo() = shell("szkielet-poziomo", 915, 412)
    @Test fun szkieletPoziomoDuzaCzcionka() = shell("szkielet-poziomo-duza-czcionka", 915, 412, 1.3f)

    /** Komunikat (snackbar) na jasnym pasku w ciemnym motywie: tekst ma być ciemny i czytelny (regresja: biała belka bez tekstu). */
    @Test fun komunikatCiemny() = shot("komunikat-ciemny", ThemeMode.Dark) {
        Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            Snackbar(containerColor = pal.ink, contentColor = pal.bg, shape = CtlShape) { Text("Wczytano kopię zapasową") }
            Text("Tekst na tle ekranu", color = pal.ink)
        }
    }
    @Test fun komunikatJasny() = shot("komunikat-jasny", ThemeMode.Light) {
        Column(Modifier.padding(16.dp)) { Snackbar(containerColor = pal.ink, contentColor = pal.bg, shape = CtlShape) { Text("Wczytano kopię zapasową") } }
    }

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
    @Test fun badaniaMapa() = slices("badania-mapa", 1) { LabsScreen(state, store, onImport = {}, listState = it, initialMode = 1) }
    @Test fun badaniaPorownanie() = slices("badania-porownanie", 1) { LabsScreen(state, store, onImport = {}, listState = it, ui = remember { pl.asystent.leki.ui.LabsUi(compare = true) }) }
    @Test fun badaniaEkg() = slices("badania-ekg", 1) { LabsScreen(ecgState, store, onImport = {}, listState = it, initialMode = 3) }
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
    @Test fun raportLekarz() = slices("raport-lekarz", 1) { ReportScreen(state, store, listState = it, initialMode = 0) }
    @Test fun raportAi() = slices("raport-ai", 2) { ReportScreen(state, store, listState = it, initialMode = 1) }
    @Test fun ustawienia() = slices("ustawienia", 1) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it) }
    @Test fun ustawieniaLeki() = slices("ustawienia-leki", 1) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "Meds") }
    @Test fun ustawieniaOgolne() = slices("ustawienia-ogolne", 2) { SettingsScreen(state, store, importer = {}, newMedRequest = false, onNewMedHandled = {}, listState = it, initialPage = "General") }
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
        val d = LocalDate.of(2030, 1, 15)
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
}

