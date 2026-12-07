package pl.asystent.leki.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import pl.asystent.leki.Store
import pl.asystent.leki.bp.BpDeviceStore
import pl.asystent.leki.bp.BpPermissions
import pl.asystent.leki.bp.BpSync
import pl.asystent.leki.bp.BraunBpScanner
import pl.asystent.leki.bp.BraunScanException
import pl.asystent.leki.bp.ScannedBraun
import pl.asystent.leki.core.Bp
import pl.asystent.leki.core.BpDupKind
import pl.asystent.leki.core.BpImport
import pl.asystent.leki.core.addBp
import pl.asystent.leki.core.deleteBp
import pl.asystent.leki.core.hhmm
import pl.asystent.leki.core.shortDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val SYNC_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM, HH:mm")

internal fun formatSyncTime(epochMs: Long): String {
    if (epochMs <= 0L) return "nigdy"
    return runCatching {
        Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(SYNC_FMT)
    }.getOrDefault("—")
}

/**
 * Pełnoekranowy arkusz konfiguracji ciśnieniomierza Braun BUA6350:
 * uprawnienia, skanowanie 60 s, zapis urządzenia, mapowanie slotów A/B na osoby, instrukcja i „Zapomnij”.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BpDeviceSheet(
    store: Store,
    onClose: () -> Unit,
    onSyncNow: (address: String, name: String) -> Unit,
    onSyncFull: ((address: String, name: String) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val profiles by store.profiles.collectAsStateWithLifecycle()
    val activeId by store.activeId.collectAsStateWithLifecycle()

    var refreshTick by remember { mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        refreshTick++
        onPauseOrDispose {}
    }
    val saved = remember(refreshTick) { runCatching { BpDeviceStore.load(ctx) }.getOrNull() }
    val readiness = remember(refreshTick) { runCatching { BpPermissions.checkReadiness(ctx, forScan = true) }.getOrDefault(BpPermissions.Readiness.NoBle) }

    var scanning by remember { mutableStateOf(false) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var scanErr by remember { mutableStateOf("") }
    val found = remember { mutableStateListOf<ScannedBraun>() }
    var confirmForget by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { scanJob?.cancel() }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshTick++
    }

    fun startScan() {
        scanJob?.cancel()
        found.clear()
        scanErr = ""
        val ready = BpPermissions.checkReadiness(ctx, forScan = true)
        if (ready != BpPermissions.Readiness.Ready) {
            refreshTick++
            return
        }
        scanning = true
        lateinit var currentJob: Job
        currentJob = scope.launch {
            try {
                withTimeoutOrNull(BraunBpScanner.SCAN_TIMEOUT_MS) {
                    BraunBpScanner(ctx).scan().collect { item ->
                        val idx = found.indexOfFirst { it.address == item.address }
                        if (idx >= 0) found[idx] = item else found.add(item)
                    }
                }
                if (found.isEmpty()) {
                    scanErr = "Nie znaleziono ciśnieniomierza Braun w ciągu 60 s. Włącz urządzenie i spróbuj ponownie."
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: BraunScanException) {
                scanErr = e.message ?: "Błąd skanowania Bluetooth."
            } catch (_: Exception) {
                scanErr = "Skanowanie zostało przerwane."
            } finally {
                if (scanJob == currentJob) {
                    scanning = false
                    scanJob = null
                }
            }
        }
        scanJob = currentJob
    }

    fun stopScan() {
        val j = scanJob
        scanJob = null
        scanning = false
        j?.cancel()
    }

    FullScreenDialog(title = "Ciśnieniomierz Braun", onClose = { stopScan(); onClose() }) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // 1. Gotowość Bluetooth i uprawnień
            when (readiness) {
                BpPermissions.Readiness.NoBle -> Notice("Ten telefon nie obsługuje Bluetooth Low Energy. Pomiary możesz nadal wpisywać ręcznie.")
                is BpPermissions.Readiness.MissingPermissions -> {
                    LekiCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Wymagane uprawnienia", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                            BodyText(BpPermissions.explainMissingPermission())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LekiButton("Nadaj uprawnienia", { permLauncher.launch(BpPermissions.requiredPermissions()) }, Modifier.weight(1f), primary = true)
                                LekiButton("Ustawienia", { BpPermissions.openAppSettings(ctx) }, small = true)
                            }
                        }
                    }
                }
                BpPermissions.Readiness.BluetoothOff -> {
                    LekiCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Bluetooth jest wyłączony", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                            BodyText("Włącz Bluetooth w telefonie, aby wyszukać i zsynchronizować ciśnieniomierz.")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LekiButton("Włącz Bluetooth", { BpPermissions.openBluetoothSettings(ctx) }, Modifier.weight(1f), primary = true)
                                LekiButton("Odśwież", { refreshTick++ }, small = true)
                            }
                        }
                    }
                }
                BpPermissions.Readiness.LocationOff -> {
                    LekiCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Wymagana lokalizacja systemowa", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                            BodyText("Na Androidzie 11 i starszym skanowanie urządzeń Bluetooth zwraca pustą listę, dopóki lokalizacja systemowa jest wyłączona. Aplikacja nie odczytuje ani nie zapisuje Twojego położenia.")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LekiButton("Włącz lokalizację", { BpPermissions.openLocationSettings(ctx) }, Modifier.weight(1f), primary = true)
                                LekiButton("Odśwież", { refreshTick++ }, small = true)
                            }
                        }
                    }
                }
                BpPermissions.Readiness.Ready -> Unit
            }

            // 2. Zapisane urządzenie
            if (saved != null) {
                LekiCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(saved.name, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                                Hint("Adres: ${saved.maskedAddress}" + (if (saved.firmware.isNotEmpty()) " · fw ${saved.firmware}" else ""))
                            }
                            StatusPill("Zapisany", kind = "ok")
                        }
                        if (saved.lastSyncEpochMs > 0L) {
                            BodyText("Ostatnia synchronizacja: ${formatSyncTime(saved.lastSyncEpochMs)} (dodano: ${saved.lastAdded}, pominięto duplikatów: ${saved.lastSkipped}).")
                        } else {
                            Hint("Jeszcze nie synchronizowano.")
                        }
                        val canSync = readiness == BpPermissions.Readiness.Ready || BpPermissions.checkReadiness(ctx, forScan = false) == BpPermissions.Readiness.Ready
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LekiButton(
                                "Synchronizuj",
                                { stopScan(); onClose(); onSyncNow(saved.address, saved.name) },
                                Modifier.weight(1.3f),
                                primary = true,
                                enabled = canSync,
                            )
                            LekiButton("Zapomnij", { confirmForget = true }, Modifier.weight(1f), danger = true)
                        }
                        if (onSyncFull != null) {
                            LekiButton(
                                "Pobierz całą pamięć",
                                { stopScan(); onClose(); onSyncFull(saved.address, saved.name) },
                                Modifier.fillMaxWidth(),
                                small = true,
                                enabled = canSync,
                            )
                        }
                    }
                }

                // 3. Mapowanie użytkowników A / B na osoby w aplikacji
                LekiCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Przypisanie użytkowników urządzenia", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                        Hint("Ciśnieniomierz ma dwie pamięci (użytkownik A i B). Rekordy ze slotu bez przypisania nigdy nie trafiają po cichu do dziennika — aplikacja zapyta przy zapisie.")

                        SlotMappingRow(
                            label = "Użytkownik A (slot A)",
                            selectedProfileId = saved.slotAProfileId.ifEmpty { activeId },
                            profiles = profiles,
                            allowAsk = false,
                            onSelect = { pid ->
                                BpDeviceStore.setSlotProfile(ctx, 0, pid)
                                refreshTick++
                            },
                        )
                        Divider()
                        SlotMappingRow(
                            label = "Użytkownik B (slot B)",
                            selectedProfileId = saved.slotBProfileId,
                            profiles = profiles,
                            allowAsk = true,
                            onSelect = { pid ->
                                BpDeviceStore.setSlotProfile(ctx, 1, pid)
                                refreshTick++
                            },
                        )
                    }
                }
            }

            // 4. Skanowanie nowego / innego urządzenia
            LekiCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (saved == null) "Znajdź ciśnieniomierz" else "Wyszukaj inne urządzenie", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                    Hint("Włącz ciśnieniomierz (wystarczy uruchomić go jak do zwykłego pomiaru). Aplikacja wyszukuje modele Braun ExactFit 5 Connect (BUA6350) przez 60 s.")
                    LekiButton(
                        if (scanning) "Zatrzymaj skanowanie…" else "Szukaj ciśnieniomierza",
                        { if (scanning) stopScan() else startScan() },
                        Modifier.fillMaxWidth(),
                        primary = saved == null && !scanning,
                        tonal = scanning,
                        enabled = readiness == BpPermissions.Readiness.Ready,
                    )
                    if (scanErr.isNotEmpty()) ErrorText(scanErr)
                    if (found.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            found.forEach { dev ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(CtlShape)
                                        .background(pal.sunken)
                                        .border(1.dp, pal.line, CtlShape)
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(dev.name, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                                        Hint("${BpDeviceStore.maskAddress(dev.address)} · sygnał ${dev.rssi} dBm" +
                                            (if (dev.adv?.isPairingMode == true) " · tryb parowania" else ""))
                                    }
                                    LekiButton("Wybierz", {
                                        stopScan()
                                        BpDeviceStore.saveDevice(ctx, dev.address, dev.name)
                                        if (BpDeviceStore.profileIdForSlot(ctx, 0).isEmpty()) {
                                            BpDeviceStore.setSlotProfile(ctx, 0, activeId)
                                        }
                                        toast("Zapisano urządzenie ${dev.name}")
                                        refreshTick++
                                    }, primary = true, small = true)
                                }
                            }
                        }
                    }
                }
            }

            // 5. Instrukcja i ostrzeżenie o aplikacji Healthy Heart
            LekiCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Wskazówki", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                    BodyText("• Najpierw wykonaj pomiar na ciśnieniomierzu, potem dotknij „Synchronizuj” — aplikacja odczytuje pamięć urządzenia (maks. 60 pomiarów na użytkownika) i nigdy jej nie kasuje.")
                    BodyText("• Zwykła synchronizacja czyta od najnowszych pomiarów i kończy pobieranie po napotkaniu już zapisanych wpisów. Jeśli chcesz odczytać całą pamięć jeszcze raz, użyj „Pobierz całą pamięć”.")
                    Notice("Oficjalna aplikacja Braun Healthy Heart kasuje pamięć ciśnieniomierza po synchronizacji i może zająć slot parowania. Jeśli z niej korzystasz, zsynchronizuj pomiary w Asystencie leków najpierw.")
                }
            }
        }
    }

    if (confirmForget) {
        ConfirmDialog(
            title = "Zapomnieć urządzenie?",
            text = "Usunie to wyłącznie zapisany adres ciśnieniomierza i przypisanie slotów z tego telefonu. Wszystkie zapisane pomiary w dzienniku pozostaną bez zmian.",
            confirmText = "Zapomnij",
            danger = true,
            onConfirm = {
                BpDeviceStore.forget(ctx)
                toast("Usunięto powiązanie urządzenia.")
                refreshTick++
            },
            onDismiss = { confirmForget = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotMappingRow(
    label: String,
    selectedProfileId: String,
    profiles: List<pl.asystent.leki.ProfileInfo>,
    allowAsk: Boolean,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (allowAsk) {
                ToggleChip("Pytaj przy synchronizacji", selectedProfileId.isEmpty()) { onSelect("") }
            }
            profiles.forEach { p ->
                ToggleChip(p.name, selectedProfileId == p.id) { onSelect(p.id) }
            }
        }
    }
}

/**
 * Podgląd pomiarów pobranych z ciśnieniomierza Braun przed zapisem do dziennika.
 * Pozwala odznaczyć wybrane rekordy, pokazuje duplikaty (domyślnie odznaczone),
 * ostrzeżenie o zegarze, etykietę nieregularnego rytmu oraz wybór osoby dla nieprzypisanego slotu B.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BpImportPreviewSheet(
    output: BpSync.SyncOutput,
    store: Store,
    onClose: () -> Unit,
    onSaved: (added: Int, skipped: Int) -> Unit,
) {
    val ctx = LocalContext.current
    val undo = LocalUndo.current
    val profiles by store.profiles.collectAsStateWithLifecycle()
    val activeId by store.activeId.collectAsStateWithLifecycle()

    val slotGroups = remember(output) {
        val grouped = output.measurements.groupBy { it.userIndex?.takeIf { u -> u in 0..1 } ?: 0 }
        grouped.entries.sortedBy { it.key }.map { it.key to it.value }
    }

    // Wybrany profil dla każdego obecnego slotu: slot A domyślnie aktywna osoba; slot B domyślnie "" (wymaga wyboru!)
    val slotTargets = remember(output, activeId) {
        mutableStateMapOf<Int, String>().apply {
            for ((slot, _) in slotGroups) {
                val stored = runCatching { BpDeviceStore.profileIdForSlot(ctx, slot) }.getOrDefault("")
                val validStored = stored.takeIf { pid -> profiles.any { it.id == pid } }.orEmpty()
                this[slot] = when {
                    validStored.isNotEmpty() -> validStored
                    slot == 0 -> activeId
                    else -> "" // Slot B nigdy nie trafia po cichu do aktywnej osoby
                }
            }
        }
    }
    var rememberSlotB by remember { mutableStateOf(true) }

    // Przygotowanie pozycji dla każdego slotu (zależne od wybranego profilu, bo sprawdzamy jego istniejące wpisy)
    val preparedBySlot = slotGroups.associate { (slot, list) ->
        val pid = slotTargets[slot].orEmpty()
        val existingBp = if (pid.isNotEmpty()) store.profileState(pid)?.bp.orEmpty() else emptyList()
        slot to remember(output, slot, pid, existingBp.size) {
            BpImport.prepare(existingBp, list, output.deviceAddress, output.phoneNow, output.zoneId, output.deviceClockBefore)
        }
    }

    // Zaznaczenia rekordów (klucz: "slot:idx"). Domyślnie zaznaczone wyłącznie poprawne rekordy bez duplikatu.
    val checkedMap = remember(output) {
        mutableStateMapOf<String, Boolean>().apply {
            preparedBySlot.forEach { (slot, items) ->
                items.forEachIndexed { idx, item ->
                    val defaultOn = item.bp != null && item.duplicate == BpDupKind.NONE && !slotTargets[slot].isNullOrEmpty()
                    this["$slot:$idx"] = defaultOn
                }
            }
        }
    }

    // Liczba zaznaczonych rekordów przypisanych do konkretnej osoby
    val selectedCount = preparedBySlot.entries.sumOf { (slot, items) ->
        val pid = slotTargets[slot].orEmpty()
        if (pid.isEmpty()) 0
        else items.indices.count { idx -> items[idx].bp != null && checkedMap["$slot:$idx"] == true }
    }
    val newCount = preparedBySlot.values.sumOf { items -> items.count { it.bp != null && it.duplicate == BpDupKind.NONE } }
    val dupCount = preparedBySlot.values.sumOf { items -> items.count { it.duplicate != BpDupKind.NONE } }
    var onlyNew by remember(output) { mutableStateOf(newCount > 0 && dupCount > 0) }

    fun saveSelected() {
        val addedByProfile = mutableMapOf<String, MutableList<Bp>>()
        var totalSkipped = 0

        preparedBySlot.forEach { (slot, items) ->
            val pid = slotTargets[slot].orEmpty()
            if (pid.isEmpty()) {
                totalSkipped += items.size
                return@forEach
            }
            if (slot == 0 && BpDeviceStore.profileIdForSlot(ctx, 0).isEmpty()) {
                BpDeviceStore.setSlotProfile(ctx, 0, pid)
            }
            if (slot == 1 && rememberSlotB && BpDeviceStore.profileIdForSlot(ctx, 1).isEmpty()) {
                BpDeviceStore.setSlotProfile(ctx, 1, pid)
            }
            items.forEachIndexed { idx, item ->
                val bp = item.bp
                if (bp != null && checkedMap["$slot:$idx"] == true) {
                    addedByProfile.getOrPut(pid) { mutableListOf() }.add(bp)
                } else {
                    totalSkipped++
                }
            }
        }

        val totalAdded = addedByProfile.values.sumOf { it.size }
        addedByProfile.forEach { (pid, list) ->
            store.updateProfile(pid) { st ->
                list.fold(st) { acc, bp -> acc.addBp(bp) }
            }
        }
        runCatching { BpDeviceStore.recordSync(ctx, totalAdded, totalSkipped) }
        if (totalAdded > 0) {
            undo("Zapisano $totalAdded ${pl.asystent.leki.core.plN(totalAdded, "pomiar", "pomiary", "pomiarów")} z ciśnieniomierza") {
                addedByProfile.forEach { (pid, list) ->
                    val ids = list.map { it.id }.toSet()
                    store.updateProfile(pid) { st -> ids.fold(st) { acc, id -> acc.deleteBp(id) } }
                }
            }
        }
        onSaved(totalAdded, totalSkipped)
        onClose()
    }

    FullScreenDialog(
        title = "Pobrane pomiary (${output.measurements.size})",
        onClose = onClose,
        footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LekiButton("Anuluj", onClose, Modifier.weight(1f))
                LekiButton(
                    if (selectedCount > 0) "Zapisz ($selectedCount)" else "Zamknij",
                    { if (selectedCount > 0) saveSelected() else onClose() },
                    Modifier.weight(1.4f),
                    primary = true,
                    icon = if (selectedCount > 0) Ph.Check else null,
                )
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (output.clockHadWarning) {
                val msg = if (output.deviceClockBefore?.looksUnset == true) {
                    "Zegar ciśnieniomierza nie był ustawiony (rok ≤ 2000). Czasy pomiarów przeliczono względem telefonu" +
                        (if (output.clockUpdated) ", a zegar urządzenia zsynchronizowano." else ".")
                } else {
                    val drift = BpImport.clockDriftMinutes(output.deviceClockBefore, output.phoneNow)
                    "Zegar ciśnieniomierza różnił się od telefonu o ok. ${drift ?: ">10"} min" +
                        (if (output.clockUpdated) " — został automatycznie zsynchronizowany." else ".")
                }
                Notice(msg)
            }

            if (output.incrementalStopped) {
                Hint("Szybka synchronizacja: pobrano najnowsze pomiary i zatrzymano po napotkaniu już zapisanych wpisów. Pełny odczyt pamięci dostępny jest w arkuszu „Urządzenie”.")
            }

            if (output.measurements.isNotEmpty() && dupCount > 0) {
                if (newCount == 0) {
                    Notice("Wszystkie pobrane pomiary ($dupCount) są już zapisane w dzienniku.")
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToggleChip("Tylko nowe ($newCount)", onlyNew) { onlyNew = !onlyNew }
                        if (onlyNew) Hint("Ukryto już zapisane: $dupCount", Modifier.align(Alignment.CenterVertically))
                    }
                }
            }

            if (output.measurements.isEmpty()) {
                EmptyBox("Pamięć ciśnieniomierza jest pusta (0 rekordów). Wykonaj pomiar na urządzeniu i spróbuj ponownie.")
            }

            slotGroups.forEach { (slot, _) ->
                val slotLabel = if (slot == 0) "Użytkownik A (slot A)" else "Użytkownik B (slot B)"
                val items = preparedBySlot[slot].orEmpty()
                val targetPid = slotTargets[slot].orEmpty()
                val visibleIndexed = items.withIndex().filter { (_, it) -> !onlyNew || it.duplicate == BpDupKind.NONE }

                LekiCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("$slotLabel · ${if (onlyNew) "${visibleIndexed.size} z ${items.size}" else "${items.size}"}", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))

                        if (slot == 1 && targetPid.isEmpty()) {
                            Notice("Wykryto pomiary w pamięci użytkownika B. Wybierz osobę, do której chcesz je zapisać, albo pomiń ten slot.")
                        }

                        if (profiles.size > 1 || slot == 1) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (slot == 1) {
                                    ToggleChip("Pomiń slot B", targetPid.isEmpty()) {
                                        slotTargets[slot] = ""
                                        items.indices.forEach { idx -> checkedMap["$slot:$idx"] = false }
                                    }
                                }
                                profiles.forEach { p ->
                                    ToggleChip(p.name, targetPid == p.id) {
                                        if (targetPid != p.id) {
                                            slotTargets[slot] = p.id
                                            val stBp = store.profileState(p.id)?.bp.orEmpty()
                                            val fresh = BpImport.prepare(stBp, slotGroups.first { it.first == slot }.second, output.deviceAddress, output.phoneNow, output.zoneId, output.deviceClockBefore)
                                            fresh.forEachIndexed { idx, it ->
                                                checkedMap["$slot:$idx"] = it.bp != null && it.duplicate == BpDupKind.NONE
                                            }
                                        }
                                    }
                                }
                            }
                            if (slot == 1 && targetPid.isNotEmpty() && BpDeviceStore.profileIdForSlot(ctx, 1).isEmpty()) {
                                CheckRow("Zapamiętaj przypisanie slotu B dla tej osoby", rememberSlotB, { rememberSlotB = it })
                            }
                        }

                        if (visibleIndexed.isEmpty()) {
                            Hint("Brak nowych pomiarów w tym slocie (wszystkie są już w dzienniku).")
                        }
                        visibleIndexed.forEachIndexed { visPos, (idx, item) ->
                            if (visPos > 0) Divider()
                            val key = "$slot:$idx"
                            val bp = item.bp
                            val isDup = item.duplicate != BpDupKind.NONE
                            val canToggle = bp != null && targetPid.isNotEmpty()
                            val checked = checkedMap[key] == true && canToggle

                            Row(
                                Modifier.fillMaxWidth()
                                    .alpha(if (isDup || !canToggle) 0.62f else 1f)
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = canToggle, role = Role.Checkbox) {
                                        checkedMap[key] = !checked
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    Modifier.clip(RoundedCornerShape(6.dp))
                                        .border(2.dp, if (checked) pal.accent else pal.ink3, RoundedCornerShape(6.dp))
                                        .background(if (checked) pal.accent else androidx.compose.ui.graphics.Color.Transparent)
                                        .padding(3.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PhIcon(Ph.Check, size = 14.dp, tint = if (checked) pal.accentInk else androidx.compose.ui.graphics.Color.Transparent)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (bp != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("${bp.sys}/${bp.dia}", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink))
                                            bp.pulse?.let {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    PhIcon(Ph.Heart, size = 13.dp, tint = pal.ink3)
                                                    Text("$it/min", style = TextStyle(fontSize = 13.sp, fontFeatureSettings = TNUM, color = pal.ink2))
                                                }
                                            }
                                            Text("${shortDate(bp.date)}, ${bp.time.hhmm()}", style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink3))
                                        }
                                        if (bp.irregularHeartbeat) {
                                            StatusPill(BpImport.IRREGULAR_HEARTBEAT_LABEL, kind = "warn")
                                        }
                                        when (item.duplicate) {
                                            BpDupKind.ORIGIN_KEY -> Hint("Już w dzienniku (pominięto domyślnie)")
                                            BpDupKind.MANUAL_MATCH -> Hint("Prawdopodobny duplikat ręcznego pomiaru (±2 min)")
                                            BpDupKind.NONE -> Unit
                                        }
                                    } else {
                                        Text("Pomiar odrzucony", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.danger))
                                        Hint(item.invalidReason ?: "Wartość poza zakresem")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
