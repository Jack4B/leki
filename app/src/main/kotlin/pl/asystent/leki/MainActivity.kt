package pl.asystent.leki

import android.os.Bundle
import android.content.Intent
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItemDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material3.Text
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
import pl.asystent.leki.ui.AnalysisEditor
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
import pl.asystent.leki.ui.Mono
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
            ACTION_ADD_BP -> requestedTab = 1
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
            val w = (view.context as? android.app.Activity)?.window
            if (w != null) {
                val c = WindowCompat.getInsetsController(w, view)
                c.isAppearanceLightStatusBars = !dark
                c.isAppearanceLightNavigationBars = !dark
            }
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
            // poziomo (≥ 600 dp szerokości) pasek boczny, żeby wykresy i listy dostały wysokość ekranu; gdy zakładki z etykietami nie zmieszczą się
            // w wysokości (duża czcionka, niski ekran), niski pasek dolny z ikoną obok etykiety. Pionowo i na tabletach wybór biblioteki.
            val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
            val adaptiveType = NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())
            val navType = if (cfg.screenWidthDp > cfg.screenHeightDp && cfg.screenWidthDp >= 600) {
                val need = 44 + visibleTabs(s.settings).size * 64 * maxOf(1f, fontScale * 0.9f) + 16
                if (need <= cfg.screenHeightDp - 24) NavigationSuiteType.WideNavigationRailCollapsed else NavigationSuiteType.ShortNavigationBarMedium
            } else adaptiveType
            val rail = navType == NavigationSuiteType.WideNavigationRailCollapsed || navType == NavigationSuiteType.WideNavigationRailExpanded || navType == NavigationSuiteType.NavigationRail
            val barItemColors = ShortNavigationBarItemDefaults.colors(
                selectedIconColor = pal.accent, selectedTextColorTopIconPosition = pal.accent, selectedTextColorStartIconPosition = pal.accent,
                selectedIndicatorColor = pal.accentSoft, unselectedIconColor = pal.ink3, unselectedTextColor = pal.ink3,
            )
            val railItemColors = WideNavigationRailItemDefaults.colors(
                selectedIconColor = pal.accent, selectedTextColorTopIconPosition = pal.accent, selectedTextColorStartIconPosition = pal.accent,
                selectedIndicatorColor = pal.accentSoft, unselectedIconColor = pal.ink3, unselectedTextColor = pal.ink3,
            )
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
            val navLabel: @Composable (Int) -> Unit = { i -> Text(tabs[i], maxLines = 1, style = TextStyle(fontSize = 12.sp, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium)) }
            CompositionLocalProvider(LocalOverlayHost provides overlays, LocalPersonName provides whoName) {
            Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().then(if (isLocked) Modifier.clearAndSetSemantics {} else Modifier)) {
            // pod pełnoekranowym edytorem czytnik ekranu nie ma czytać zasłoniętej aplikacji
            // pasek dolny albo boczny z biblioteki nawigacji adaptacyjnej: ta sama lista zakładek, a biblioteka zużywa wcięcia systemowe po swojej stronie
            NavigationSuiteScaffold(
                navigationItems = {
                    visibleTabs(s.settings).forEach { i ->
                        NavigationSuiteItem(
                            selected = tab == i, onClick = { setTab(i) }, icon = { lateDot(i) }, label = { navLabel(i) },
                            navigationSuiteType = navType, colors = if (rail) railItemColors else barItemColors,
                        )
                    }
                },
                modifier = if (overlays.entries.isNotEmpty() || isLocked) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize(),
                navigationSuiteType = navType,
                navigationSuiteColors = NavigationSuiteDefaults.colors(
                    shortNavigationBarContainerColor = pal.surface, shortNavigationBarContentColor = pal.ink3,
                    wideNavigationRailColors = WideNavigationRailDefaults.colors(containerColor = pal.surface, contentColor = pal.ink3),
                ),
                containerColor = pal.bg,
            ) {
            Scaffold(
                containerColor = pal.bg,
                snackbarHost = { SnackbarHost(snackbar) { data -> Snackbar(data, containerColor = pal.ink, contentColor = pal.bg, actionColor = snackAction(), shape = CtlShape) } },
                topBar = {
                    Column(
                        Modifier.fillMaxWidth().background(pal.bg).statusBarsPadding()
                            .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal)),
                    ) {
                        Row(
                            // niski ekran (telefon obrócony): jedna linia tytułu bez nazwy aplikacji
                            Modifier.fillMaxWidth().heightIn(min = if (shortScreen) 48.dp else 62.dp).padding(start = 18.dp, end = 10.dp, top = if (shortScreen) 0.dp else 4.dp, bottom = if (shortScreen) 0.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                if (!shortScreen) Text("Asystent leków", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = pal.ink3))
                                // tytuł zmniejsza się obok szerokiego przełącznika osoby zamiast urwać się w połowie słowa („Ciśnieni”)
                                pl.asystent.leki.ui.FitText(topTitles.getOrElse(tab) { "Asystent leków" }, TextStyle(fontSize = if (shortScreen) 18.sp else 22.sp, fontWeight = FontWeight.Bold, color = pal.ink), minSp = 14f, wrap = false)
                            }
                            // długie imię nie może wypchnąć tytułu ani ikon z paska
                            PersonSwitcher(store, profiles, activeId, onManage = { setTab(4); showPeople = true }, modifier = Modifier.padding(end = 4.dp).widthIn(max = 136.dp))
                            IconAction(Ph.Notebook, "Zasady i notatki", { rules = true })
                            Box {
                                IconAction(Ph.GearSix, "Ustawienia", { setTab(4) }, selected = tab == 4)
                                if (hasSettingsNotice && tab != 4) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp).size(8.dp)
                                            .background(pal.warn, androidx.compose.foundation.shape.CircleShape),
                                    )
                                }
                            }
                        }
                        Divider()
                    }
                },
            ) { padding ->
                // imePadding: od Androida 15 okno nie zmniejsza się samo przy klawiaturze, a pole wpisywania nie może zostać zasłonięte
                Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                    val nav = Nav(
                        goSettings = { setTab(4) },
                        newMed = { setTab(4); newMed = true },
                        showMeds = { setTab(4); showMeds = true },
                        showEvents = { setTab(4); showEvents = true },
                        editMed = { id -> setTab(4); editMedId = id },
                    )
                    // stan każdej zakładki (wybrany dzień, zakres, widok, przewinięcie) przeżywa przełączanie zakładek, a nie tylko obrót ekranu
                    // po zmianie osoby ekrany startują od nowa (formularze i wersje robocze nie mogą przenieść danych jednej osoby do drugiej)
                    androidx.compose.runtime.key(activeId) { saveable.SaveableStateProvider("$activeId:$tab") {
                        when (tab) {
                            0 -> MedsScreen(s, store, nav, onGoData = { setTab(4) })
                            1 -> BpScreen(s, store, openFormRequest = bpQuickOpen, onFormRequestHandled = { bpQuickOpen = false })
                            2 -> LabsScreen(s, store, onImport = importer)
                            3 -> ReportScreen(s, store)
                            TAB_CYKL -> CyklScreen(store)
                            else -> SettingsScreen(
                                s, store, importer, newMed, onNewMedHandled = { newMed = false },
                                showMedsRequest = showMeds, onShowMedsHandled = { showMeds = false },
                                showEventsRequest = showEvents, onShowEventsHandled = { showEvents = false },
                                onOpenCykl = { setTab(TAB_CYKL) },
                                showPeopleRequest = showPeople, onShowPeopleHandled = { showPeople = false },
                                onOpenCyklReport = { store.update { it.copy(settings = it.settings.copy(rp = it.settings.rp.copy(cykl = true))) }; setTab(3) },
                                editMedRequest = editMedId, onEditMedHandled = { editMedId = null },
                            )
                        }
                    } }
                    TimerBanner(s.timerEnd, s.timerMed, s.timerNote, onHide = { store.update { it.clearTimer() } }, onDone = { name -> store.update { it.clearTimer() }; toast("Odliczanie po $name zakończone.") },
                        modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
            }
            // odpowiedź AI udostępniona z innej aplikacji: edytor analizy otwiera się od razu z wczytanym tekstem
            if (incoming != null) AnalysisEditor(null, store, java.time.LocalDate.now(), onClose = onIncomingHandled, prefill = incoming)
            OverlayLayer(overlays)
            // komunikaty muszą być widoczne także nad pełnoekranowym edytorem, który zasłania pasek główny
            if (overlays.entries.isNotEmpty()) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).imePadding().navigationBarsPadding().padding(bottom = 88.dp)) { data ->
                Snackbar(data, containerColor = pal.ink, contentColor = pal.bg, actionColor = snackAction(), shape = CtlShape)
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
        Text("%02d:%02d".format(sec / 60, sec % 60), style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = Mono, color = pal.warn))
        TextButton(onClick = onHide) { Text("Ukryj", color = pal.ink2) }
    }
}
