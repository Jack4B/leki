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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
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
import java.time.LocalTime

private val RANGES = listOf(7, 30, 90, 365, 0)
private val RANGE_LABELS = listOf("7 dni", "30 dni", "90 dni", "Rok", "Wszystko")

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
        scope.launch { listState.animateScrollToItem(0) }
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
    val list = s.bp.sortedWith(bpOrder).let { all -> if (range == 0) all else all.filter { it.date >= today.minusDays((range - 1).toLong()) } }
    val st = bpStats(list)
    val all = s.bp.sortedWith(bpOrder).reversed()

    LazyColumn(modifier, state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp + LocalBarPadding.current), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        item {
            // Stała wskazówka bezpieczeństwa po ostatnim pomiarze z dziś lub wczoraj (niezależna od zwinięcia formularza)
            latest?.takeIf { it.date >= today.minusDays(1) }?.let { last ->
                if (bpVeryHigh(last)) Notice("Ostatni pomiar ${last.sys}/${last.dia}. $BP_ALERT_HIGH", Modifier.padding(bottom = 12.dp))
                else if (bpVeryLow(last)) Notice("Ostatni pomiar ${last.sys}/${last.dia}. $BP_ALERT_LOW", Modifier.padding(bottom = 12.dp))
            }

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
            } else if (latest != null) {
                val latestFlag = s.settings.bpFlagText(latest)
                val latestDanger = bpVeryHigh(latest)
                val latestLinked = remember(latest, s.days, s.meds) { pl.asystent.leki.core.BpMedLink.find(s, latest) }
                val latestHeader = "Ostatni · " + (if (latest.date == today) "dziś" else if (latest.date == today.minusDays(1)) "wczoraj" else shortDate(latest.date)) + ", " + latest.time.hhmm() +
                    (if (latest.source == "braun") " · Braun" else "")
                val fontScale = LocalDensity.current.fontScale
                LekiCard {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
                        val stack = maxWidth < 330.dp || fontScale >= 1.2f
                        @Composable
                        fun LatestInfo(mod: Modifier) {
                            Column(mod, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(latestHeader, style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink3))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "${latest.sys}/${latest.dia}",
                                        maxLines = 1,
                                        softWrap = false,
                                        style = TextStyle(
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TNUM,
                                            color = if (latestDanger) pal.danger else pal.ink,
                                        ),
                                    )
                                    latest.pulse?.let {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            PhIcon(Ph.Heart, size = 14.dp, tint = pal.ink3)
                                            Text("$it/min", maxLines = 1, softWrap = false, style = TextStyle(fontSize = 13.5.sp, fontFeatureSettings = TNUM, color = pal.ink2))
                                        }
                                    }
                                }
                                if (latestFlag.isNotEmpty()) {
                                    StatusPill(latestFlag, kind = if (latestDanger) "danger" else "warn")
                                }
                                if (latest.irregularHeartbeat) {
                                    Text(BpImport.IRREGULAR_HEARTBEAT_LABEL, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = pal.warn))
                                }
                                if (latestLinked.isNotEmpty()) {
                                    Text(
                                        pl.asystent.leki.core.BpMedLink.summaryText(latestLinked),
                                        style = TextStyle(fontSize = 12.sp, color = if (latestLinked.any { it.bpRelated }) pal.accent else pal.ink3),
                                    )
                                }
                            }
                        }
                        if (stack) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                LatestInfo(Modifier.fillMaxWidth())
                                LekiButton("Dodaj pomiar", { clearForm(); formOpen = true }, Modifier.fillMaxWidth(), primary = true, icon = Ph.Plus)
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                LatestInfo(Modifier.weight(1f))
                                LekiButton("Dodaj pomiar", { clearForm(); formOpen = true }, primary = true, icon = Ph.Plus)
                            }
                        }
                    }
                }
            }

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

        item {
            Column(Modifier.padding(top = 16.dp)) {
                if (s.bp.isNotEmpty()) SegRow(RANGE_LABELS, RANGES.indexOf(range).coerceAtLeast(0), { range = RANGES[it] }, Modifier.padding(bottom = 14.dp))
                if (list.isNotEmpty()) {
                    LekiCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Podsumowanie okresu", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Stat("${st.s}/${st.d}", "średnie ciśnienie", Modifier.weight(1f))
                                Stat("${st.n}", "pomiarów", Modifier.weight(1f))
                                Stat(st.p?.toString() ?: "brak", "średnie tętno", Modifier.weight(1f))
                            }
                            if (st.rano.n > 0 || st.wieczor.n > 0) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (st.rano.n > 0) StatusPill("Rano: ${st.rano.s}/${st.rano.d} (${st.rano.n})")
                                    if (st.wieczor.n > 0) StatusPill("Wieczór: ${st.wieczor.s}/${st.wieczor.d} (${st.wieczor.n})")
                                }
                            }
                            Hint("Progi oznaczeń: ${s.settings.thresholdText()}. Ocenia lekarz.")
                        }
                    }
                } else if (s.bp.isNotEmpty()) Hint("Brak pomiarów w tym okresie.")
            }
        }

        if (list.isNotEmpty()) item {
            val from = if (range == 0) list.minOf { it.date } else today.minusDays((range - 1).toLong())
            LekiCard(Modifier.padding(top = 14.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Przebieg w czasie", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                    BpLegend(s.settings.hiSys, s.settings.hiDia, Modifier.padding(top = 8.dp, bottom = 8.dp))
                    BpZoomChart(s, list, from, today, bpBars) { bpBars = it }
                }
            }
        }
        if (s.bp.isEmpty()) item { EmptyBox("Brak pomiarów. Wpisz pierwszy wynik w formularzu powyżej.", Modifier.padding(top = 20.dp)) }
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
 * Przebieg ciśnienia na wspólnym wykresie z przybliżaniem ([ZoomChart]): skurczowe i rozkurczowe (pojedyncze pomiary, po oddaleniu średnie
 * dnia, tygodnia albo 30 dni), progi z Ustawień, wartości na progu lub powyżej na czerwono i przyjęte dawki leków w pasku nad wykresem
 * (tylko leki na ciśnienie, jeśli któryś jest tak oznaczony). Wykres w raporcie dla lekarza rysuje dalej [pl.asystent.leki.core.Trend].
 */
@Composable
private fun BpZoomChart(s: AppState, list: List<Bp>, from: LocalDate, today: LocalDate, bars: Boolean, onBars: (Boolean) -> Unit) {
    val hiSys = s.settings.hiSys; val hiDia = s.settings.hiDia
    val accent = pal.accent; val ink3 = pal.ink3
    val series = remember(list, from, hiSys, hiDia, accent, ink3) {
        val lv = BpChart.levels(list, from, hiSys, hiDia)
        listOf(
            ZSeries("skurczowe", accent, lv.map { ZLevel(it.step, it.sys.map { p -> p.toZ() }, it.gapX, it.name) }),
            ZSeries("rozkurczowe", ink3, lv.map { ZLevel(it.step, it.dia.map { p -> p.toZ() }, it.gapX, it.name) }, width = 2.dp, hollow = true),
        )
    }
    val fromT = from.atStartOfDay(); val toT = today.plusDays(1).atStartOfDay()
    val (doses, onlyBp) = remember(s.days, s.meds, from, today) { BpChart.doses(s, fromT, toT) }
    val markers = remember(doses) { doses.map { ZMarker(BpChart.x(it.at), it.label, 1) } }
    fun at(x: Double): java.time.LocalDateTime = java.time.LocalDateTime.of(LocalDate.ofEpochDay(Math.floorDiv(x.toLong(), 1440L)), java.time.LocalTime.MIDNIGHT).plusMinutes(Math.floorMod(x.toLong(), 1440L))
    fun label(x: Double): String = at(x).let { "%02d.%02d %02d:%02d".format(it.dayOfMonth, it.monthValue, it.hour, it.minute) }
    fun axis(x: Double, step: Double): String = at(x).let { if (step >= 1440 || (it.hour == 0 && it.minute == 0)) "%02d.%02d".format(it.dayOfMonth, it.monthValue) else "%02d:%02d".format(it.hour, it.minute) }
    ZoomChart(
        series, BpChart.x(fromT), BpChart.x(toT), ::label, ::axis,
        "Wykres ciśnienia skurczowego i rozkurczowego z progami $hiSys/$hiDia i przyjętymi dawkami leków",
        refs = listOf(hiSys.toDouble(), hiDia.toDouble()), markers = markers, height = 260.dp, minSpan = 360.0,
        bars = bars, onBars = onBars, pair = true, legend = false, title = "Ciśnienie: skurczowe i rozkurczowe",
    )
    Hint(
        "Dotknij punktu, żeby zobaczyć pomiar; przybliżaj dwoma palcami albo podwójnym dotknięciem, przesuwaj palcem w poziomie albo suwakiem. " +
            "Po oddaleniu linia pokazuje średnie dnia, tygodnia albo 30 dni. " +
            (if (markers.isEmpty()) "" else if (onlyBp) "Kropki nad wykresem: przyjęte dawki leków na ciśnienie. " else "Kropki nad wykresem: przyjęte dawki leków (oznacz lek „Lek na ciśnienie”, aby pokazywać tylko takie). ") +
            "Przerwy od ${Trend.GAP_DAYS} dni bez pomiaru przerywają linię. Przycisk ze strzałkami otwiera wykres na całym ekranie (najlepiej po obróceniu telefonu).",
        Modifier.padding(top = 6.dp),
    )
}
