package pl.asystent.leki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.asystent.leki.Store
import pl.asystent.leki.bp.BpDeviceStore
import pl.asystent.leki.bp.BpPermissions
import pl.asystent.leki.bp.BpSync
import pl.asystent.leki.bp.BpSyncService
import pl.asystent.leki.bp.GattException
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Bp
import pl.asystent.leki.core.BpChart
import pl.asystent.leki.core.BpImport
import pl.asystent.leki.core.BpMedLink
import pl.asystent.leki.core.BpStats
import pl.asystent.leki.core.Pl
import pl.asystent.leki.core.jsDow
import pl.asystent.leki.core.addBp
import pl.asystent.leki.core.Trend
import pl.asystent.leki.core.BP_ALERT_HIGH
import pl.asystent.leki.core.BP_ALERT_LOW
import pl.asystent.leki.core.bpFlag
import pl.asystent.leki.core.bpFlagText
import pl.asystent.leki.core.bpLiveStatus
import pl.asystent.leki.core.bpVeryHigh
import pl.asystent.leki.core.bpVeryLow
import pl.asystent.leki.core.bpGroupSummary
import pl.asystent.leki.core.bpOrder
import pl.asystent.leki.core.bpStats
import pl.asystent.leki.core.deleteBp
import pl.asystent.leki.core.hhmm
import pl.asystent.leki.core.newId
import pl.asystent.leki.core.plDate
import pl.asystent.leki.core.saveBp
import pl.asystent.leki.core.shortDate
import pl.asystent.leki.core.thresholdText
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Zakresy wykresu w dniach; 0 = wszystkie pomiary (tylko gdy są starsze niż rok). */
private val RANGES = listOf(7 to "7 dni", 30 to "30 dni", 90 to "90 dni", 365 to "Rok", 0 to "Całość")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BpScreen(
    s: AppState,
    store: Store,
    modifier: Modifier = Modifier,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    initialRange: Int = 7,
    hist: HistoryState = rememberHistoryState(),
    openFormRequest: Boolean = false,
    onFormRequestHandled: () -> Unit = {},
) {
    val now by rememberNow()
    val today = now.toLocalDate()
    val toast = LocalToast.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val wide = heroBeside
    // miejsce formularza na liście: pod polem z wykresem i podsumowaniem
    val formItem = if (wide) 1 else 2

    var formOpen by rememberSaveable { mutableStateOf(s.bp.isEmpty() || openFormRequest) }
    var editId by rememberSaveable { mutableStateOf("") }
    var avgMode by rememberSaveable { mutableStateOf(false) }
    var sys by rememberSaveable { mutableStateOf("") }
    var dia by rememberSaveable { mutableStateOf("") }
    var pulse by rememberSaveable { mutableStateOf("") }
    var sys2 by rememberSaveable { mutableStateOf("") }
    var dia2 by rememberSaveable { mutableStateOf("") }
    var bpNote by rememberSaveable { mutableStateOf("") }
    // puste = „teraz”: data, godzina i pora pomiaru podążają za zegarem, dopóki użytkownik ich nie zmieni
    var dateStr by rememberSaveable { mutableStateOf("") }
    var timeStr by rememberSaveable { mutableStateOf("") }
    var ctxSel by rememberSaveable { mutableStateOf(-1) }
    // pora edytowanego pomiaru spoza listy (np. z kopii starszej wersji): zostaje bez zmian, dopóki nie wybierzesz innej
    var editCtxRaw by rememberSaveable { mutableStateOf("") }

    val dateVal = if (dateStr.isEmpty()) today else LocalDate.parse(dateStr)
    val timeVal = if (timeStr.isEmpty()) now.toLocalTime().withSecond(0).withNano(0) else LocalTime.parse(timeStr)
    val ctxIdx = if (ctxSel >= 0) ctxSel else if (now.hour < 11) 0 else if (now.hour >= 17) 1 else 2
    var err by remember { mutableStateOf("") }
    var range by rememberSaveable { mutableStateOf(initialRange) }
    val ctxNames = listOf("rano", "wieczór", "inne")

    val diaFocus = remember { FocusRequester() }
    val pulseFocus = remember { FocusRequester() }

    LaunchedEffect(openFormRequest) {
        if (openFormRequest) {
            editId = ""
            formOpen = true
            onFormRequestHandled()
            listState.scrollToItem(formItem)
        }
    }

    fun clearForm() {
        editId = ""; avgMode = false; editCtxRaw = ""
        sys = ""; dia = ""; pulse = ""; sys2 = ""; dia2 = ""; bpNote = ""
        dateStr = ""; timeStr = ""; ctxSel = -1; err = ""
    }

    fun startEdit(b: Bp) {
        editId = b.id
        avgMode = false
        sys = b.sys.toString()
        dia = b.dia.toString()
        pulse = b.pulse?.toString().orEmpty()
        bpNote = b.note
        dateStr = b.date.toString()
        timeStr = b.time.toString()
        val ci = ctxNames.indexOf(b.ctx)
        ctxSel = if (ci >= 0) ci else 2
        editCtxRaw = if (ci >= 0) "" else b.ctx
        err = ""
        formOpen = true
        scope.launch { listState.animateScrollToItem(formItem) }
    }

    val ctx = LocalContext.current
    var deviceSheetOpen by rememberSaveable { mutableStateOf(false) }
    var deviceTick by remember { mutableStateOf(0) }
    val syncPhase by BpSyncService.phase.collectAsStateWithLifecycle()
    val syncError by BpSyncService.lastError.collectAsStateWithLifecycle()
    val syncOutput by BpSyncService.pendingOutput.collectAsStateWithLifecycle()
    val savedDevice = remember(deviceTick) { runCatching { BpDeviceStore.load(ctx) }.getOrNull() }
    var fallbackJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { fallbackJob?.cancel() }
    }
    val syncing = (syncPhase !is BpSync.Phase.Idle && syncPhase !is BpSync.Phase.Done && syncPhase !is BpSync.Phase.Error) || fallbackJob?.isActive == true

    fun cancelBraunSync() {
        fallbackJob?.cancel()
        fallbackJob = null
        BpSyncService.cancelSync(ctx)
    }

    fun startBraunSync(address: String, name: String, fullSync: Boolean = false) {
        if (syncing) return
        val readiness = runCatching { BpPermissions.checkReadiness(ctx, forScan = false) }.getOrDefault(BpPermissions.Readiness.NoBle)
        if (readiness != BpPermissions.Readiness.Ready) {
            deviceSheetOpen = true
            return
        }
        BpSyncService.clearError()
        // Preferujemy usługę pierwszoplanową connectedDevice; gdy system odrzuci start FGS, używamy fallbacku w korutynie UI.
        if (BpSyncService.startSync(ctx, address, name, fullSync = fullSync)) return
        val knownKeys = if (fullSync) emptySet() else store.allStates()
            .flatMap { (_, st) -> st.bp.mapNotNull { it.originKey.takeIf(String::isNotEmpty) } }
            .toSet()
        BpSyncService.setFallbackState(phase = BpSync.Phase.Connecting(1), error = "")
        fallbackJob = scope.launch {
            try {
                val out = BpSync.syncDevice(
                    ctx,
                    address,
                    name,
                    maxSessionRetries = BpSync.DEFAULT_STATUS19_RETRIES,
                    knownOriginKeys = knownKeys,
                    fullSync = fullSync,
                ) { phase ->
                    BpSyncService.setFallbackState(phase = phase)
                }
                BpSyncService.setFallbackState(phase = BpSync.Phase.Idle, output = out)
                deviceTick++
            } catch (e: kotlinx.coroutines.CancellationException) {
                BpSyncService.setFallbackState(phase = BpSync.Phase.Idle)
                throw e
            } catch (e: GattException) {
                BpSyncService.setFallbackState(phase = BpSync.Phase.Idle, error = BpSync.friendlyError(e))
            } catch (_: Exception) {
                BpSyncService.setFallbackState(phase = BpSync.Phase.Idle, error = "Synchronizacja nie powiodła się. Sprawdź, czy ciśnieniomierz jest włączony.")
            } finally {
                fallbackJob = null
            }
        }
    }

    val latest = remember(s.bp) { s.bp.maxWithOrNull(compareBy({ it.date }, { it.time })) }
    var bpBars by rememberSaveable { mutableStateOf(false) }
    // bez pomiarów z datą w przyszłości (zły zegar ciśnieniomierza): oś kończy się na dziś, więc średnia i wykres liczą to samo
    val list = remember(s.bp, range, today) { s.bp.sortedWith(bpOrder).filter { it.date <= today && (range == 0 || it.date >= today.minusDays((range - 1).toLong())) } }
    val st = bpStats(list)
    val all = s.bp.sortedWith(bpOrder).reversed()
    val spec = if (list.isEmpty()) null else bpSpec(s, list, range, st, today)
    val view = spec?.let { rememberChartView(it) }
    val hero: @Composable (Modifier, androidx.compose.ui.graphics.Color, androidx.compose.ui.unit.Dp) -> Unit = { m, below, h ->
        val shownRanges = RANGES.filter { (d, _) -> d != 0 || range == 0 || (s.bp.minOfOrNull { it.date } ?: today) < today.minusDays(364) }
        ChartHero(
            value = if (list.isEmpty()) "" else "${st.s}/${st.d}",
            caption = when (range) { 0 -> "średnia ze wszystkich, mmHg"; 365 -> "średnia z roku, mmHg"; else -> "średnia z $range dni, mmHg" },
            spec = spec, view = view,
            empty = if (s.bp.isEmpty()) "Wpisz pierwszy pomiar, a tu pojawi się wykres i średnie." else "Brak pomiarów w tym okresie. Ostatni: ${latest?.let { "${it.sys}/${it.dia}, ${plDate(it.date)}" }}.",
            ranges = if (s.bp.isEmpty()) null else ChartRanges(shownRanges.map { it.second }, shownRanges.indexOfFirst { it.first == range }) { range = shownRanges[it].first },
            bars = bpBars, onBars = { bpBars = it }, modifier = m, below = below, chartHeight = h,
        ) {
            // Stała wskazówka bezpieczeństwa po ostatnim pomiarze z dziś lub wczoraj, nad wszystkim innym
            latest?.takeIf { it.date >= today.minusDays(1) }?.let { last ->
                if (bpVeryHigh(last)) Notice("Ostatni pomiar ${last.sys}/${last.dia}. $BP_ALERT_HIGH", Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                else if (bpVeryLow(last)) Notice("Ostatni pomiar ${last.sys}/${last.dia}. $BP_ALERT_LOW", Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
            }
        }
    }

    Row(modifier.fillMaxSize()) {
    if (wide) Box(Modifier.weight(0.56f).fillMaxHeight().background(pal.hero).verticalScroll(rememberScrollState()).padding(start = LocalRailPadding.current, bottom = 10.dp + if (LocalRailPadding.current > 0.dp) 0.dp else LocalBarPadding.current)) { hero(Modifier, pal.hero, 196.dp) }
    LazyColumn(Modifier.weight(0.44f), state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (wide) 12.dp else 0.dp, bottom = 28.dp + LocalBarPadding.current)) {
        if (!wide) item(key = "hero") { hero(Modifier.fullBleed(16.dp), pal.bg, 272.dp) }
        item(key = "podsumowanie") {
            if (list.isNotEmpty()) Column(Modifier.padding(top = if (wide) 0.dp else 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LegendRing("na progu ${s.settings.hiSys}/${s.settings.hiDia} lub powyżej", pal.warn)
                    if (spec?.markers?.isNotEmpty() == true && view!!.win.let { it.second - it.first } <= LANE_MAX_SPAN) LegendDiamond(if (s.meds.any { it.bpRelated }) "dawka leku na ciśnienie" else "dawka leku", pal.accent)
                    LegendText("góra: skurczowe, dół: rozkurczowe")
                    val level = view?.level.orEmpty()
                    LegendText(if (level.isEmpty() || level == BpChart.SINGLE) (if (bpBars) "każdy słupek to pomiar" else "każda kropka to pomiar") else "${if (bpBars) "słupek" else "kropka"}: $level")
                }
                NumbersCard(listOfNotNull(
                    if (st.rano.n > 0) "${st.rano.s}/${st.rano.d}" to "rano" else null,
                    if (st.wieczor.n > 0) "${st.wieczor.s}/${st.wieczor.d}" to "wieczorem" else null,
                    "${BpChart.raised(list, s.settings.hiSys, s.settings.hiDia)} z ${st.n}" to "podwyższone",
                ))
                Hint("${st.n} ${pl.asystent.leki.core.plN(st.n, "pomiar", "pomiary", "pomiarów")}" + (st.p?.let { ", średnie tętno $it/min" } ?: "") + ". Progi oznaczeń: ${s.settings.thresholdText()}. Ocenia lekarz.")
            } else Box(Modifier.height(14.dp))
        }
        item(key = "formularz") {
            if (s.bp.isEmpty() || formOpen) {
                val effSys = run {
                    val a = sys.toIntOrNull(); val b = sys2.toIntOrNull()
                    if (avgMode && a != null && b != null) Math.round((a + b) / 2.0).toInt() else a
                }
                val effDia = run {
                    val a = dia.toIntOrNull(); val b = dia2.toIntOrNull()
                    if (avgMode && a != null && b != null) Math.round((a + b) / 2.0).toInt() else a
                }
                LekiCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (editId.isNotEmpty()) "Edycja pomiaru" else "Nowy pomiar ciśnienia", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                            if (s.bp.isNotEmpty()) LinkButton("Zamknij", { clearForm(); formOpen = false })
                        }
                        BodyText("Mierz siedząc, po 5 minutach odpoczynku, na tym samym ramieniu.")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LekiField(
                                "Skurczowe", sys,
                                { v ->
                                    val clean = v.filter { c -> c.isDigit() }.take(3)
                                    sys = clean
                                    if (clean.length == 3 && (clean.toIntOrNull() ?: 0) >= 100) runCatching { diaFocus.requestFocus() }
                                },
                                Modifier.weight(1f), keyboard = KeyboardType.Number, mono = true,
                                imeAction = ImeAction.Next, keyboardActions = KeyboardActions(onNext = { runCatching { diaFocus.requestFocus() } }),
                            )
                            LekiField(
                                "Rozkurczowe", dia,
                                { v ->
                                    val clean = v.filter { c -> c.isDigit() }.take(3)
                                    dia = clean
                                    if (clean.length >= 2 && (clean.toIntOrNull() ?: 0) in 45..159 && clean.length == 2 && clean.first() in '5'..'9') {
                                        runCatching { pulseFocus.requestFocus() }
                                    } else if (clean.length == 3) {
                                        runCatching { pulseFocus.requestFocus() }
                                    }
                                },
                                Modifier.weight(1f).focusRequester(diaFocus), keyboard = KeyboardType.Number, mono = true,
                                imeAction = ImeAction.Next, keyboardActions = KeyboardActions(onNext = { runCatching { pulseFocus.requestFocus() } }),
                            )
                            LekiField(
                                "Tętno", pulse,
                                { pulse = it.filter { c -> c.isDigit() }.take(3) },
                                Modifier.weight(1f).focusRequester(pulseFocus), keyboard = KeyboardType.Number, mono = true,
                                imeAction = ImeAction.Done,
                            )
                        }
                        if (editId.isEmpty()) {
                            ToggleChip("Uśrednij 2 kolejne pomiary", avgMode) { avgMode = !avgMode }
                            if (avgMode) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    LekiField("2. skurczowe", sys2, { sys2 = it.filter { c -> c.isDigit() }.take(3) }, Modifier.weight(1f), keyboard = KeyboardType.Number, mono = true)
                                    LekiField("2. rozkurczowe", dia2, { dia2 = it.filter { c -> c.isDigit() }.take(3) }, Modifier.weight(1f), keyboard = KeyboardType.Number, mono = true)
                                }
                                if (effSys != null && effDia != null && sys2.isNotEmpty() && dia2.isNotEmpty()) {
                                    Hint("Średnia do zapisu: $effSys/$effDia mmHg")
                                }
                            }
                        }
                        s.settings.bpLiveStatus(effSys, effDia)?.let { (kind, msg) ->
                            StatusPill(msg, kind = kind)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DateField("Data", dateVal, { dateStr = it.toString() }, Modifier.weight(1f))
                            TimeField("Godzina", timeVal, { timeStr = it.toString() }, Modifier.weight(1f))
                        }
                        Column {
                            Text("Pora pomiaru", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2), modifier = Modifier.padding(bottom = 6.dp))
                            SegRow(listOf("Rano", "Wieczór", "Inne"), ctxIdx, { ctxSel = it; editCtxRaw = "" })
                            if (editCtxRaw.isNotEmpty()) Hint("Zapisana pora: „$editCtxRaw”. Zostanie bez zmian, chyba że wybierzesz inną.", Modifier.padding(top = 6.dp))
                        }
                        LekiField("Notatka (opcjonalnie)", bpNote, { bpNote = it }, placeholder = "np. po spacerze, przed lekiem")
                        val quickTags = listOf("spoczynek", "po wysiłku", "ból głowy", "lewe ramię", "prawe ramię")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            quickTags.forEach { tag ->
                                val parts = bpNote.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                val on = parts.any { it.equals(tag, ignoreCase = true) }
                                ToggleChip(tag, on) {
                                    val next = if (on) parts.filterNot { it.equals(tag, ignoreCase = true) } else parts + tag
                                    bpNote = next.joinToString(", ")
                                }
                            }
                        }
                        ErrorText(err)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (editId.isNotEmpty()) LekiButton("Anuluj", { clearForm(); formOpen = false }, Modifier.weight(1f))
                            LekiButton(
                                if (editId.isNotEmpty()) "Zapisz zmiany" else "Zapisz pomiar",
                                {
                                    val sy = effSys; val di = effDia; val pu = pulse.toIntOrNull()?.takeIf { it > 0 }
                                    err = when {
                                        sy == null || di == null || sy == 0 || di == 0 -> "Wpisz ciśnienie skurczowe i rozkurczowe."
                                        avgMode && (sys2.toIntOrNull() == null || dia2.toIntOrNull() == null) -> "Wpisz drugi pomiar do uśrednienia albo wyłącz tryb 2 pomiarów."
                                        sy < 60 || sy > 260 || di < 30 || di > 160 -> "Wartości poza zakresem aplikacji (skurczowe 60-260, rozkurczowe 30-160). Sprawdź wynik i zmierz ponownie; przy objawach zadzwoń pod 112."
                                        sy <= di -> "Skurczowe musi być większe od rozkurczowego."
                                        pu != null && (pu < 20 || pu > 250) -> "Tętno powinno mieścić się w zakresie 20-250."
                                        else -> ""
                                    }
                                    if (err.isEmpty()) {
                                        val entry = Bp(editId.ifEmpty { newId() }, dateVal, timeVal, sy!!, di!!, pu, editCtxRaw.ifEmpty { ctxNames[ctxIdx] }, bpNote.trim())
                                        val wasEdit = editId.isNotEmpty()
                                        store.update { if (wasEdit) it.saveBp(entry) else it.addBp(entry) }
                                        toast(
                                            if (bpVeryHigh(entry)) "Zapisano pomiar $sy/$di. Bardzo wysokie ciśnienie: zobacz wskazówkę u góry ekranu."
                                            else if (wasEdit) "Zaktualizowano pomiar $sy/$di"
                                            else "Zapisano pomiar $sy/$di",
                                        )
                                        clearForm()
                                        formOpen = false
                                    }
                                },
                                Modifier.weight(1.4f), primary = true, icon = if (editId.isNotEmpty()) Ph.Check else Ph.Plus,
                            )
                        }
                    }
                }
            } else LekiButton("Dodaj pomiar", { clearForm(); formOpen = true }, Modifier.fillMaxWidth(), primary = true, icon = Ph.Plus)

            if (s.settings.bpBleOn) {
                BpBraunBar(
                    saved = savedDevice,
                    phase = syncPhase,
                    error = syncError,
                    onSync = {
                        val d = savedDevice
                        if (d == null) deviceSheetOpen = true else startBraunSync(d.address, d.name)
                    },
                    onCancel = { cancelBraunSync() },
                    onDevice = { deviceSheetOpen = true },
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            // dane z zegarka przez Health Connect (włączane w Ustawieniach → Moduły aplikacji): kompaktowy kafelek, szczegóły w osobnym widoku
            if (s.settings.hrOn) WatchTile(s, store, today, Modifier.padding(top = 12.dp))
        }

        if (s.bp.isNotEmpty()) historyList(
            "bp", "Zapisane pomiary", all.let { a -> if (hist.flagOnly) a.filter { s.settings.bpFlag(it) == "podwyższone" } else a },
            hist, today, { it.date }, "Tylko podwyższone", "Pokaż wszystkie", "Brak pomiarów na progu podwyższonego ciśnienia lub powyżej.",
            { bpGroupSummary(it, s.settings) },
        ) { rows ->
            BpRows(
                rows, s,
                onEdit = ::startEdit,
                onDelete = { id ->
                    s.bp.firstOrNull { it.id == id }?.let { b ->
                        store.update { it.deleteBp(id) }
                        undo("Usunięto pomiar ${b.sys}/${b.dia}") { store.update { it.addBp(b) } }
                    }
                },
            )
        }
    }
    }

    if (deviceSheetOpen) {
        BpDeviceSheet(
            store = store,
            onClose = { deviceSheetOpen = false; deviceTick++ },
            onSyncNow = { addr, name -> startBraunSync(addr, name, fullSync = false) },
            onSyncFull = { addr, name -> startBraunSync(addr, name, fullSync = true) },
        )
    }

    syncOutput?.let { out ->
        BpImportPreviewSheet(
            output = out,
            store = store,
            onClose = { BpSyncService.consumePendingOutput(); deviceTick++ },
            onSaved = { added, skipped ->
                deviceTick++
                if (added == 0) {
                    toast(if (skipped > 0) "Brak nowych pomiarów (pominięto duplikaty: $skipped)." else "Brak pomiarów do zapisania.")
                }
            },
        )
    }
}

@Composable
private fun BpBraunBar(
    saved: BpDeviceStore.SavedDevice?,
    phase: BpSync.Phase,
    error: String,
    onSync: () -> Unit,
    onCancel: () -> Unit,
    onDevice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val busy = phase !is BpSync.Phase.Idle && phase !is BpSync.Phase.Done && phase !is BpSync.Phase.Error
    val statusLine = when (phase) {
        BpSync.Phase.Scanning -> "Szukam ciśnieniomierza…"
        is BpSync.Phase.Connecting -> if (phase.attempt > 1) "Łączę ponownie (próba ${phase.attempt})…" else "Łączę z ciśnieniomierzem…"
        BpSync.Phase.ReadingInfo -> "Odczytuję informacje o urządzeniu…"
        BpSync.Phase.SyncingClock -> "Sprawdzam zegar ciśnieniomierza…"
        is BpSync.Phase.Downloading -> {
            val slotName = if (phase.userIndex == 0) "A" else "B"
            "Pobieram pamięć $slotName: ${phase.done}/${phase.total}…"
        }
        is BpSync.Phase.Retrying -> "Rozłączono, ponawiam sesję (próba ${phase.attempt})…"
        else -> when {
            saved == null -> "Braun ExactFit 5 Connect · niepołączono"
            saved.lastSyncEpochMs > 0L -> "${saved.name} · ost. synchr. ${formatSyncTime(saved.lastSyncEpochMs)}"
            else -> "${saved.name} · gotowy do synchronizacji"
        }
    }
    LekiCard(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Ciśnieniomierz Bluetooth", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                    Text(statusLine, style = TextStyle(fontSize = 13.sp, fontFeatureSettings = TNUM, color = if (busy) pal.accent else pal.ink3))
                }
                StatusPill(
                    text = when {
                        busy -> "W toku"
                        saved != null -> "Gotowy"
                        else -> "Skonfiguruj"
                    },
                    kind = if (busy || saved != null) "ok" else "neutral",
                )
            }
            if (error.isNotEmpty() && !busy) {
                Text(error, style = TextStyle(fontSize = 13.sp, color = pal.warn))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (busy) {
                    LekiButton("Anuluj", onCancel, Modifier.weight(1.2f), danger = true, small = true)
                } else {
                    LekiButton("Synchronizuj", onSync, Modifier.weight(1.2f), tonal = true, small = true)
                }
                LekiButton(
                    "Urządzenie",
                    onDevice,
                    Modifier.weight(1f),
                    small = true,
                    enabled = !busy,
                )
            }
        }
    }
}

/** Pomiary jednego dnia: pora i godzina, wynik z tętnem, dotknięcie wiersza (ołówek) otwiera korektę, Usuń kasuje z opcją Cofnij. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BpRows(rows: List<Bp>, s: AppState, onEdit: (Bp) -> Unit, onDelete: (String) -> Unit) {
    rows.forEachIndexed { i, r ->
        if (i > 0) Divider()
        val f = s.settings.bpFlagText(r)
        val isDanger = bpVeryHigh(r)
        val sourceLabel = if (r.source == "braun") {
            when (r.deviceUser) {
                0 -> "Braun (A)"
                1 -> "Braun (B)"
                else -> "Braun"
            }
        } else null
        val tailMeta = listOfNotNull(sourceLabel, r.note.ifEmpty { null }).joinToString(" · ")
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Popraw pomiar") { onEdit(r) }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                Modifier.clip(RoundedCornerShape(10.dp)).background(if (isDanger) pal.dangerBg else pal.sunken).padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(r.time.hhmm(), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = if (isDanger) pal.danger else pal.ink2))
                Text(r.ctx, style = TextStyle(fontSize = 11.5.sp, color = if (isDanger) pal.danger else pal.ink3))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${r.sys}/${r.dia}", style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = if (isDanger) pal.danger else pal.ink))
                    if (f.isNotEmpty()) StatusPill(f, kind = if (isDanger) "danger" else "warn")
                }
                if (r.pulse != null || tailMeta.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (r.pulse != null) {
                            PhIcon(Ph.Heart, size = 13.dp, tint = pal.ink3)
                            Text(
                                "${r.pulse}/min" + if (tailMeta.isNotEmpty()) " · $tailMeta" else "",
                                style = TextStyle(fontSize = 13.sp, fontFeatureSettings = TNUM, color = pal.ink3),
                            )
                        } else {
                            Text(tailMeta, style = TextStyle(fontSize = 13.sp, color = pal.ink3))
                        }
                    }
                }
                if (r.irregularHeartbeat) {
                    Text(
                        BpImport.IRREGULAR_HEARTBEAT_LABEL,
                        style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = pal.warn),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                val linked = remember(r, s.days, s.meds) { pl.asystent.leki.core.BpMedLink.find(s, r) }
                if (linked.isNotEmpty()) {
                    Text(
                        pl.asystent.leki.core.BpMedLink.summaryText(linked),
                        style = TextStyle(fontSize = 12.5.sp, color = if (linked.any { it.bpRelated }) pal.accent else pal.ink3),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            PhIcon(Ph.Pencil, size = 16.dp, tint = pal.ink3)
            LekiButton("Usuń", { onDelete(r.id) }, danger = true, small = true)
        }
    }
}

/**
 * Dane wykresu ciśnienia ([ZoomChart]) z okresu [range] dni (0 = wszystkie): skurczowe i rozkurczowe (pojedyncze pomiary, a przy większej liczbie
 * średnie dnia, tygodnia albo 30 dni), progi z Ustawień i przyjęte dawki leków (tylko leki na ciśnienie, jeśli któryś jest tak oznaczony).
 * Wykres w raporcie dla lekarza rysuje dalej [pl.asystent.leki.core.Trend].
 */
@Composable
internal fun bpSpec(s: AppState, list: List<Bp>, range: Int, st: BpStats, today: LocalDate): ChartSpec {
    val hiSys = s.settings.hiSys; val hiDia = s.settings.hiDia
    return remember(list, s.bp, s.days, s.meds, range, today, hiSys, hiDia) {
        val from = if (range == 0) list.minOf { it.date } else today.minusDays((range - 1).toLong())
        val onlyBp = s.meds.any { it.bpRelated }
        val lv = BpChart.levels(list, from, hiSys, hiDia, today) { b -> BpChart.doseText(BpMedLink.find(s, b).filter { !onlyBp || it.bpRelated }) }
        val fromT = from.atStartOfDay(); val toT = today.plusDays(1).atStartOfDay()
        fun at(x: Double): LocalDateTime = LocalDateTime.of(LocalDate.ofEpochDay(Math.floorDiv(x.toLong(), 1440L)), LocalTime.MIDNIGHT).plusMinutes(Math.floorMod(x.toLong(), 1440L))
        ChartSpec(
            series = listOf(ZSeries("skurczowe", lv.map { ZLevel(it.step, it.sys, it.gapX, it.name) }), ZSeries("rozkurczowe", lv.map { ZLevel(it.step, it.dia, it.gapX, it.name) })),
            xMin = BpChart.x(fromT), xMax = BpChart.x(toT),
            xLabel = { x -> at(x).let { "%02d.%02d, %02d:%02d".format(it.dayOfMonth, it.monthValue, it.hour, it.minute) } },
            // przy kilku dniach dzień tygodnia, dalej daty; w obrębie doby godziny
            axisLabel = { x, step, span -> at(x).let { t -> if (span <= 9 * 1440 && (step >= 1440 || (t.hour == 0 && t.minute == 0))) Pl.dowShort[t.toLocalDate().jsDow].lowercase() else if (step >= 1440 || (t.hour == 0 && t.minute == 0)) "%02d.%02d".format(t.dayOfMonth, t.monthValue) else "%02d:%02d".format(t.hour, t.minute) } },
            title = "Ciśnienie ${st.s}/${st.d}",
            description = "Wykres ciśnienia skurczowego i rozkurczowego z progami $hiSys/$hiDia, średnia ${st.s}/${st.d}",
            style = ChartStyle.Pair,
            sentence = if (range == 0) "od ${plDate(from)}" else BpChart.comparison(s.bp, today, range) ?: if (range == 365) "brak pomiarów sprzed roku do porównania" else "brak pomiarów z poprzednich $range dni do porównania",
            refs = listOf(hiSys.toDouble(), hiDia.toDouble()),
            markers = BpChart.doses(s, fromT, toT).first.map { ZMarker(BpChart.x(it.at), it.label, 1) },
            minSpan = 360.0,
        )
    }
}
