package pl.asystent.leki

import android.os.Bundle
import android.content.Intent
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import pl.asystent.leki.ui.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.asystent.leki.core.clearTimer
import pl.asystent.leki.core.lowStock
import pl.asystent.leki.core.expiryAlerts
import pl.asystent.leki.core.needBackup
import pl.asystent.leki.core.scheduleFor
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import pl.asystent.leki.ui.AnalysisEditor
import pl.asystent.leki.ui.BAR_HEIGHT
import pl.asystent.leki.ui.GlassNav
import pl.asystent.leki.ui.GlassPill
import pl.asystent.leki.ui.LocalBarPadding
import pl.asystent.leki.ui.LocalRailPadding
import pl.asystent.leki.ui.RAIL_WIDTH
import pl.asystent.leki.ui.glass
import pl.asystent.leki.ui.tightWidth
import pl.asystent.leki.ui.BodyText
import pl.asystent.leki.ui.IncomingAi
import pl.asystent.leki.ui.BpScreen
import pl.asystent.leki.ui.CardShape
import pl.asystent.leki.ui.CtlShape
import pl.asystent.leki.ui.CyklScreen
import pl.asystent.leki.ui.PersonSwitcher
import pl.asystent.leki.ui.LocalPersonName
import pl.asystent.leki.ui.Divider
import pl.asystent.leki.ui.IconAction
import pl.asystent.leki.ui.LabsScreen
import pl.asystent.leki.ui.LekiButton
import pl.asystent.leki.ui.LekiTheme
import pl.asystent.leki.ui.LocalToast
import pl.asystent.leki.ui.LocalUndo
import pl.asystent.leki.ui.OverlayLayer
import pl.asystent.leki.ui.OverlayHost
import pl.asystent.leki.ui.LocalOverlayHost
import pl.asystent.leki.ui.LockScreen
import pl.asystent.leki.ui.MedsScreen
import pl.asystent.leki.ui.Nav
import pl.asystent.leki.ui.Ph
import pl.asystent.leki.ui.PhIcon
import pl.asystent.leki.ui.ReportScreen
import pl.asystent.leki.ui.SettingsScreen
import pl.asystent.leki.ui.pal
import pl.asystent.leki.ui.rememberImporter

class MainActivity : FragmentActivity() {
    private lateinit var lock: LockController
    /** Zakładka, którą ma otworzyć skrót lub widżet (null = bez prośby). */
    private var requestedTab by mutableStateOf<Int?>(null)
    /** Odpowiedź AI udostępniona z innej aplikacji albo otwarty plik .md (czeka na wyświetlenie w edytorze analizy). */
    private var incoming by mutableStateOf<IncomingAi?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // ekran startowy z ikoną (motyw Theme.Leki.Starting), potem zwykły motyw aplikacji
        installSplashScreen()
        super.onCreate(savedInstanceState)
        Platform.clearShareCache(this)
        enableEdgeToEdge()
        val store = (application as LekiApp).store
        // sprzątanie danych szyfrowanych (dokończenie operacji, resztki) tylko na pierwszym planie i poza wątkiem głównym
        Thread { runCatching { store.bootstrap() } }.start()
        lock = LockController(this)
        if (savedInstanceState == null) handleIntent(intent)
        setContent { App(store, lock, requestedTab, { requestedTab = null }, incoming) { incoming = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i == null) return
        when (i.action) {
            // widżet jest przypisany do osoby: otwiera właśnie jej dane, żeby pomiar albo odhaczenie nie trafiły do kogoś innego
            ACTION_ADD_BP -> { switchPerson(i); requestedTab = 1 }
            ACTION_OPEN_MEDS -> { switchPerson(i); requestedTab = 0 }
            Intent.ACTION_SEND -> {
                // EXTRA_TEXT bywa Spanned (aplikacje AI, przeglądarki), więc czytamy jako CharSequence; plik tylko jako content://
                val text = i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                val uri = androidx.core.content.IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, android.net.Uri::class.java)?.takeIf { it.scheme == "content" }
                if (!text.isNullOrBlank()) { incoming = IncomingAi(text, null); requestedTab = 3 }
                else if (uri != null) { incoming = IncomingAi(null, uri); requestedTab = 3 }
            }
            Intent.ACTION_VIEW -> i.data?.takeIf { it.scheme == "content" }?.let { incoming = IncomingAi(null, it); requestedTab = 3 }
        }
    }

    private fun switchPerson(i: Intent) { i.getStringExtra(EXTRA_PID)?.let { (application as LekiApp).store.switchTo(it) } }

    override fun onStart() {
        super.onStart()
        lock.onStart()
    }

    // zapis przy każdym opuszczeniu ekranu, a nie dopiero w onStop: system może zabić proces między onPause a onStop
    override fun onPause() {
        super.onPause()
        (application as LekiApp).store.flush()
    }

    override fun onStop() {
        super.onStop()
        lock.onStop()
        (application as LekiApp).store.flush()
    }

    companion object {
        /** Skrót na ikonie aplikacji i widżet: otwiera ekran dodawania pomiaru ciśnienia. */
        const val ACTION_ADD_BP = "pl.asystent.leki.ADD_BP"
        /** Dotknięcie widżetu dawek: plan dnia osoby [EXTRA_PID]. */
        const val ACTION_OPEN_MEDS = "pl.asystent.leki.OPEN_MEDS"
        const val EXTRA_PID = "pid"
    }
}

private val tabs = listOf("Leki", "Ciśnienie", "Badania", "Raport", "Ustawienia", "Cykl")
/**
 * Kolejność zakładek na dolnym pasku. Leki (0) i Raport (3) są zawsze; Ciśnienie (1), Badania (2) i „Cykl” (5, przed Raportem) każda osoba
 * może ukryć w Ustawieniach → Moduły (dane zostają). Ustawienia (numer 4) są pod ikoną koła zębatego w nagłówku. Numery zakładek się nie zmieniają.
 */
private fun visibleTabs(c: pl.asystent.leki.core.Settings): List<Int> = listOfNotNull(0, 1.takeIf { c.bpOn }, 2.takeIf { c.labsOn }, 5.takeIf { c.cyklOn }, 3)
private const val TAB_CYKL = 5

/** Kolor przycisku „Cofnij” na ciemnym (jasny motyw) lub jasnym (ciemny motyw) pasku komunikatu: kontrast ≥ 6,9:1. */
@Composable
private fun snackAction(): androidx.compose.ui.graphics.Color = if (pal.dark) androidx.compose.ui.graphics.Color(0xFF1E4DB7) else androidx.compose.ui.graphics.Color(0xFF9EC0FF)

@Composable
fun App(store: Store, lock: LockController? = null, requestedTab: Int? = null, onTabHandled: () -> Unit = {}, incoming: IncomingAi? = null, onIncomingHandled: () -> Unit = {}) {
    val s by store.state.collectAsStateWithLifecycle()
    LekiTheme(s.settings.theme, dynamic = s.settings.dynamicColor) {
        val view = LocalView.current
        val dark = pal.dark
        SideEffect {
            // kolor ikon paska stanu zależy od zakładki i jest ustawiany niżej, w jednym miejscu (onHero)
            (view.context as? android.app.Activity)?.window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightNavigationBars = !dark }
        }
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val toast: (String) -> Unit = { msg -> scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(msg) } }
        val saveFailed by store.saveFailed.collectAsStateWithLifecycle()
        LaunchedEffect(saveFailed) {
            // ostrzeżenie o niezapisanych danych nie znika samo: zostaje do udanego zapisu albo zamknięcia
            if (saveFailed) scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("Nie udało się zapisać danych. Sprawdź wolne miejsce w telefonie i zrób kopię w Ustawieniach.", actionLabel = "Zamknij", duration = SnackbarDuration.Indefinite) }
            else snackbar.currentSnackbarData?.dismiss()
        }
        // usunięcie pojedynczej pozycji: bez okna potwierdzenia, za to z komunikatem i przyciskiem „Cofnij” (długo widocznym)
        val undo: (String, () -> Unit) -> Unit = { msg, restore ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar(msg, actionLabel = "Cofnij", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) restore()
            }
        }
        CompositionLocalProvider(LocalToast provides toast, LocalUndo provides undo, LocalLock provides lock) {
            var rawTab by rememberSaveable { mutableIntStateOf(0) }
            // moduł ukryty w Ustawieniach (albo po zmianie osoby), a zakładka była otwarta: wracamy do pierwszej
            val tab = if (rawTab in 0..5 && rawTab != 4 && rawTab !in visibleTabs(s.settings)) 0 else rawTab
            val setTab: (Int) -> Unit = { rawTab = it }
            val saveable = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            var bpQuickOpen by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(requestedTab) {
                requestedTab?.let {
                    setTab(it); onTabHandled()
                    if (it == 1) {
                        if (!s.settings.bpOn) toast("Zakładka Ciśnienie jest ukryta. Pokaż ją w Ustawienia → Moduły aplikacji.")
                        else bpQuickOpen = true
                    }
                }
            }
            var newMed by remember { mutableStateOf(false) }
            var editMedId by remember { mutableStateOf<String?>(null) }
            var showMeds by remember { mutableStateOf(false) }
            var showEvents by remember { mutableStateOf(false) }
            var showPeople by remember { mutableStateOf(false) }
            val profiles by store.profiles.collectAsStateWithLifecycle()
            val activeId by store.activeId.collectAsStateWithLifecycle()
            var rules by remember { mutableStateOf(false) }
            val importer = rememberImporter(s, store)
            val now by pl.asystent.leki.ui.rememberNow()
            val today = now.toLocalDate()
            val hasLateMeds = remember(s, today, now.hour, now.minute) {
                val rec = s.day(today)
                s.settings.lateMin > 0 && s.scheduleFor(today).any { x ->
                    x.key !in rec.taken && x.key !in rec.skipped && (now.hour * 60 + now.minute) > (x.slot.time.hour * 60 + x.slot.time.minute + s.settings.lateMin)
                }
            }
            val hasSettingsNotice = remember(s, today) {
                s.lowStock(today).isNotEmpty() || s.expiryAlerts(today).isNotEmpty() || s.needBackup(today) != null
            }
            BackHandler(enabled = tab != 0) { setTab(0) }

            val overlays = remember { OverlayHost() }
            val whoName = profiles.firstOrNull { it.id == activeId }?.name?.takeIf { profiles.size > 1 }
            val topTitles = listOf("Plan dnia", "Ciśnienie", "Badania", "Raport", "Ustawienia", "Cykl")
            val isLocked = lock?.locked == true
            // telefon obrócony poziomo: niższy nagłówek, żeby wykresy i listy dostały wysokość ekranu
            val cfg = androidx.compose.ui.platform.LocalConfiguration.current
            // poziomo (≥ 600 dp szerokości) i na szerokich tabletach pasek boczny, żeby wykresy i listy dostały wysokość ekranu
            val rail = (cfg.screenWidthDp > cfg.screenHeightDp && cfg.screenWidthDp >= 600) || cfg.screenWidthDp >= 840
            val shortScreen = cfg.screenHeightDp < 480
            val navIcons = listOf(Ph.Pill, Ph.Heartbeat, Ph.Flask, Ph.FileText, Ph.GearSix, Ph.CalendarBlank)
            val lateDot: @Composable (Int) -> Unit = { i ->
                Box {
                    Icon(navIcons[i], contentDescription = null, modifier = Modifier.size(24.dp))
                    if (i == 0 && hasLateMeds && tab != 0) {
                        Box(
                            Modifier.align(Alignment.TopEnd).size(8.dp)
                                .background(pal.warn, androidx.compose.foundation.shape.CircleShape),
                        )
                    }
                }
            }
            // szkło (etap 2b): treść zakładki jest źródłem rozmycia dla pływającego paska i komunikatów
            val glass = rememberHazeState()
            val inset = WindowInsets.safeDrawing.asPaddingValues()
            val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
            val railPad = if (rail) WindowInsets.displayCutout.union(WindowInsets.navigationBars).asPaddingValues().calculateStartPadding(dir) + RAIL_WIDTH + 20.dp else 0.dp
            val sysBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val barPad = sysBottom + if (rail) 0.dp else BAR_HEIGHT + 22.dp
            // Leki, Ciśnienie i Cykl zaczynają się kobaltowym polem, które łączy się z nagłówkiem i sięga pod pasek stanu i pasek boczny
            val heroTab = tab == 0 || tab == 1 || tab == TAB_CYKL
            val onHero = !isLocked && when (overlays.cover) { null -> heroTab; pl.asystent.leki.ui.OverlayKind.Hero -> true; else -> false }
            // osobne źródło rozmycia dla arkusza: cały ekran razem z paskiem nawigacji, rysowane tylko przy otwartym arkuszu
            val screenHaze = rememberHazeState()
            SideEffect {
                // kobaltowe pole łuku sięga pod pasek stanu, więc w jasnym motywie ikony systemu muszą być tam jasne
                (view.context as? android.app.Activity)?.window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = !dark && !onHero }
            }
            CompositionLocalProvider(LocalOverlayHost provides overlays, LocalPersonName provides whoName) {
            Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().then(if (isLocked) Modifier.clearAndSetSemantics {} else Modifier)) {
            // pod pełnoekranowym edytorem czytnik ekranu nie ma czytać zasłoniętej aplikacji
            Box((if (overlays.entries.isNotEmpty() || isLocked) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize()).then(if (overlays.sheetOpen) Modifier.hazeSource(screenHaze) else Modifier)) {
            Scaffold(
                containerColor = pal.bg,
                // dół obsługuje sama treść (LocalBarPadding), żeby przewijała się pod szklanym paskiem
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.End),
                snackbarHost = {
                    SnackbarHost(snackbar, Modifier.padding(start = railPad, bottom = barPad)) { data ->
                        Snackbar(data, Modifier.padding(horizontal = 16.dp).glass(glass, GlassPill, pal.ink.copy(alpha = 0.86f)), containerColor = androidx.compose.ui.graphics.Color.Transparent, contentColor = pal.bg, actionColor = snackAction(), shape = GlassPill)
                    }
                },
                topBar = {
                    Column(
                        Modifier.fillMaxWidth().background(if (heroTab) pal.hero else pal.bg).statusBarsPadding().padding(start = railPad)
                            .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(if (rail) WindowInsetsSides.End else WindowInsetsSides.Horizontal)),
                    ) {
                        Row(
                            // niski ekran (telefon obrócony): jedna linia tytułu bez nazwy aplikacji
                            Modifier.fillMaxWidth().heightIn(min = if (shortScreen) 48.dp else 62.dp).padding(start = 18.dp, end = 10.dp, top = if (shortScreen) 0.dp else 4.dp, bottom = if (shortScreen) 0.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                if (!shortScreen && !tightWidth) Text("Asystent leków", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (heroTab) pal.heroInk2 else pal.ink3))
                                // tytuł zmniejsza się obok szerokiego przełącznika osoby zamiast urwać się w połowie słowa („Ciśnieni”)
                                pl.asystent.leki.ui.FitText(topTitles.getOrElse(tab) { "Asystent leków" }, TextStyle(fontSize = if (shortScreen) 18.sp else 22.sp, fontWeight = FontWeight.Bold, color = if (heroTab) pal.heroInk else pal.ink), minSp = 14f, wrap = false)
                            }
                            // długie imię nie może wypchnąć tytułu ani ikon z paska
                            PersonSwitcher(store, profiles, activeId, onManage = { setTab(4); showPeople = true }, modifier = Modifier.widthIn(max = if (tightWidth) 96.dp else 144.dp), hero = heroTab)
                            IconAction(Ph.Notebook, "Zasady i notatki", { rules = true }, hero = heroTab)
                            Box {
                                IconAction(Ph.GearSix, "Ustawienia", { setTab(4) }, selected = tab == 4, hero = heroTab)
                                if (hasSettingsNotice && tab != 4) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 2.dp).size(10.dp).background(if (heroTab) pal.hero else pal.bg, androidx.compose.foundation.shape.CircleShape).padding(1.dp)
                                            .background(if (heroTab) pal.heroWarn else pal.warn, androidx.compose.foundation.shape.CircleShape),
                                    )
                                }
                            }
                        }
                        if (!heroTab) Divider()
                    }
                },
            ) { padding ->
                // imePadding: od Androida 15 okno nie zmniejsza się samo przy klawiaturze, a pole wpisywania nie może zostać zasłonięte
                CompositionLocalProvider(LocalBarPadding provides barPad, LocalRailPadding provides railPad) {
                Box(
                    Modifier.padding(padding).consumeWindowInsets(padding).imePadding()
                        // ekrany z kobaltowym polem same prowadzą je pod paskiem bocznym
                        .padding(start = if (heroTab) 0.dp else railPad).fillMaxSize(),
                ) {
                    Box(Modifier.fillMaxSize().hazeSource(glass)) {
                    val nav = Nav(
                        goSettings = { setTab(4) },
                        newMed = { setTab(4); newMed = true },
                        showMeds = { setTab(4); showMeds = true },
                        showEvents = { setTab(4); showEvents = true },
                        editMed = { id -> setTab(4); editMedId = id },
                    )
                    val openCyklReport = { store.update { it.copy(settings = it.settings.copy(rp = it.settings.rp.copy(cykl = true))) }; setTab(3) }
                    // stan każdej zakładki (wybrany dzień, zakres, widok, przewinięcie) przeżywa przełączanie zakładek, a nie tylko obrót ekranu
                    // po zmianie osoby ekrany startują od nowa (formularze i wersje robocze nie mogą przenieść danych jednej osoby do drugiej)
                    androidx.compose.runtime.key(activeId) { saveable.SaveableStateProvider("$activeId:$tab") {
                        when (tab) {
                            0 -> MedsScreen(s, store, nav, onGoData = { setTab(4) })
                            1 -> BpScreen(s, store, openFormRequest = bpQuickOpen, onFormRequestHandled = { bpQuickOpen = false })
                            2 -> LabsScreen(s, store, onImport = importer)
                            3 -> ReportScreen(s, store)
                            TAB_CYKL -> CyklScreen(store, onOpenReport = openCyklReport)
                            else -> SettingsScreen(
                                s, store, importer, newMed, onNewMedHandled = { newMed = false },
                                showMedsRequest = showMeds, onShowMedsHandled = { showMeds = false },
                                showEventsRequest = showEvents, onShowEventsHandled = { showEvents = false },
                                onOpenCykl = { setTab(TAB_CYKL) },
                                showPeopleRequest = showPeople, onShowPeopleHandled = { showPeople = false },
                                onOpenCyklReport = openCyklReport,
                                editMedRequest = editMedId, onEditMedHandled = { editMedId = null },
                            )
                        }
                    } }
                    }
                    TimerBanner(s.timerEnd, s.timerMed, s.timerNote, onHide = { store.update { it.clearTimer() } }, onDone = { name -> store.update { it.clearTimer() }; toast("Odliczanie po $name zakończone.") },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(start = if (heroTab) railPad else 0.dp, bottom = barPad))
                }
                }
            }
            val navTabs = visibleTabs(s.settings).map { it to tabs[it] }
            GlassNav(
                glass, navTabs, tab, rail, setTab,
                if (rail) Modifier.align(Alignment.CenterStart).padding(start = railPad - RAIL_WIDTH - 8.dp, top = inset.calculateTopPadding() + 8.dp, bottom = inset.calculateBottomPadding() + 8.dp)
                else Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = sysBottom + 12.dp),
            ) { i -> lateDot(i) }
            }
            // odpowiedź AI udostępniona z innej aplikacji: edytor analizy otwiera się od razu z wczytanym tekstem
            if (incoming != null) AnalysisEditor(null, store, java.time.LocalDate.now(), onClose = onIncomingHandled, prefill = incoming)
            CompositionLocalProvider(pl.asystent.leki.ui.LocalScreenHaze provides screenHaze) { OverlayLayer(overlays) }
            // komunikaty muszą być widoczne także nad pełnoekranowym edytorem, który zasłania pasek główny
            if (overlays.entries.isNotEmpty()) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).imePadding().navigationBarsPadding().padding(bottom = 88.dp)) { data ->
                Snackbar(data, Modifier.padding(horizontal = 16.dp), containerColor = pal.ink, contentColor = pal.bg, actionColor = snackAction(), shape = CtlShape)
            }
            }
            // ekran blokady jest ostatni, więc zasłania wszystko, także edytory i komunikaty
            if (lock != null && isLocked) LockScreen(lock)
            }
            }
            if (rules) AlertDialog(
                onDismissRequest = { rules = false },
                title = { Text("Zasady i notatki", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = pal.ink)) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (s.rules.isNotBlank()) BodyText(s.rules) else BodyText("Nie ma jeszcze notatek. Dopisz je w Ustawieniach, w sekcji Ogólne.")
                    }
                },
                confirmButton = { TextButton(onClick = { rules = false }) { Text("Zamknij", color = pal.accent, fontWeight = FontWeight.SemiBold) } },
                containerColor = pal.surface,
            )
        }
    }
}

/** Odliczanie po dawce (np. nie kłaść się przez 30 minut). */
@Composable
private fun TimerBanner(timerEnd: Long, med: String, note: String, onHide: () -> Unit, onDone: (String) -> Unit, modifier: Modifier = Modifier) {
    if (timerEnd <= 0) return
    var left by remember(timerEnd) { mutableStateOf(timerEnd - System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(timerEnd) {
        while (true) {
            val l = timerEnd - System.currentTimeMillis()
            left = l
            if (l <= 0) break
            delay(1000)
        }
    }
    if (left <= 0) {
        androidx.compose.runtime.LaunchedEffect(timerEnd) { onDone(med) }
        return
    }
    val sec = ((left + 999) / 1000).toInt()
    Row(
        modifier.fillMaxWidth().padding(12.dp).shadow(6.dp, CardShape).background(pal.warnBg, CardShape).border(1.dp, pal.warnLine, CardShape).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Po przyjęciu: $med", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            Text(note.ifEmpty { "Odliczanie od przyjęcia dawki." }, style = TextStyle(fontSize = 13.sp, color = pal.ink2))
        }
        Text("%02d:%02d".format(sec / 60, sec % 60), style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = pl.asystent.leki.ui.TNUM, color = pal.warn))
        TextButton(onClick = onHide) { Text("Ukryj", color = pal.ink2) }
    }
}
