package pl.ariku.braundiag

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.Build
import android.os.ParcelUuid
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import pl.ariku.braundiag.ble.DiagGatt
import pl.ariku.braundiag.protocol.BpMeasurement
import pl.ariku.braundiag.protocol.BpMeasurementParser
import pl.ariku.braundiag.protocol.BraunAes
import pl.ariku.braundiag.protocol.BraunCommands
import pl.ariku.braundiag.protocol.BraunUuids
import pl.ariku.braundiag.protocol.toHex
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ScanItem(
    val address: String,
    val name: String?,
    val rssi: Int,
    val rawHex: String,
    val mfrText: String,
    val hasBpService: Boolean,
    val serviceUuids: String,
)

enum class AesMode(val label: String) { AUTO("Auto (wg firmware)"), OFF("Wyłączone"), ON("Włączone") }

@SuppressLint("MissingPermission")
class DiagViewModel(app: Application) : AndroidViewModel(app) {

    val logLines = mutableStateListOf<String>()
    val scanItems = mutableStateMapOf<String, ScanItem>()
    val decoded = mutableStateListOf<String>()
    val scanning = mutableStateOf(false)
    val showAll = mutableStateOf(false)
    val connectedAddress = mutableStateOf<String?>(null)
    val connState = mutableStateOf("Rozłączono")
    val gattTree = mutableStateOf("")
    val deviceInfo = mutableStateOf("")
    val firmware = mutableStateOf<String?>(null)
    val aesMode = mutableStateOf(AesMode.AUTO)
    val busy = mutableStateOf(false)

    private var gatt: DiagGatt? = null
    private var notifyJob: Job? = null
    private val tsFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val prefs = app.getSharedPreferences("diag", 0)

    val pairingHash: Long
        get() {
            var h = prefs.getLong("hash", 0)
            if (h == 0L) { h = BraunCommands.newPairingHash(); prefs.edit().putLong("hash", h).apply() }
            return h
        }

    init {
        log("Braun Diag ${BuildConfig.VERSION_NAME} | ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        log("Hash aplikacji (do parowania): 0x%06X".format(pairingHash))
    }

    fun log(msg: String) {
        val line = "${tsFmt.format(Date())}  $msg"
        android.util.Log.i("BraunDiag", line)
        viewModelScope.launch { logLines.add(line) }
    }

    fun clearLog() { logLines.clear(); log("Log wyczyszczony") }

    fun fullLog(): String = buildString {
        appendLine("=== Braun Diag log ===")
        logLines.forEach { appendLine(it) }
        appendLine(); appendLine("=== Drzewo GATT ==="); appendLine(gattTree.value)
        appendLine("=== Informacje o urządzeniu ==="); appendLine(deviceInfo.value)
        appendLine("=== Zdekodowane pakiety ==="); decoded.forEach { appendLine(it); appendLine() }
    }

    // ---------------- Skan ----------------
    private val scanCb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, r: ScanResult) = handle(r)
        override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach(::handle)
        override fun onScanFailed(errorCode: Int) {
            log("Skan nieudany, kod $errorCode"); scanning.value = false
        }
    }

    private fun handle(r: ScanResult) {
        val rec = r.scanRecord
        val uuids = rec?.serviceUuids?.map { it.uuid } ?: emptyList()
        val has = BraunUuids.BP_SERVICE in uuids
        val mfr = rec?.manufacturerSpecificData
        val mfrText = buildString {
            if (mfr != null) for (i in 0 until mfr.size()) {
                val key = mfr.keyAt(i); val v = mfr.valueAt(i)
                append("id 0x%04X: %s".format(key, v.toHex()))
                BpMeasurementParser.parseAdvertisement(key, v)?.takeIf { has }?.let { a ->
                    append("\n  → model=${a.modelCode} użytk.=${a.numUsers} parowanie A=${a.userAPairable} B=${a.userBPairable} " +
                        "hashA=0x%06X hashB=0x%06X".format(a.userAHash, a.userBHash))
                    a.userIndexFor(pairingHash)?.let { append("  [nasz hash w slocie ${if (it == 0) "A" else "B"}]") }
                }
                append('\n')
            }
        }.trim()
        val item = ScanItem(
            address = r.device.address,
            name = rec?.deviceName ?: runCatching { r.device.name }.getOrNull(),
            rssi = r.rssi,
            rawHex = rec?.bytes?.let { trimAdv(it).toHex() } ?: "",
            mfrText = mfrText,
            hasBpService = has,
            serviceUuids = uuids.joinToString { DiagGatt.short(it) },
        )
        val prev = scanItems[item.address]
        if (prev == null || prev.rawHex != item.rawHex) {
            log("SKAN ${item.address} '${item.name ?: "?"}' RSSI ${item.rssi} usługaBP=${if (has) "TAK" else "nie"} adv=${item.rawHex}")
        }
        scanItems[item.address] = item
    }

    /** Ucina zera na końcu surowego rekordu (Android zwraca stałe 62 B). */
    private fun trimAdv(b: ByteArray): ByteArray {
        var end = b.size
        while (end > 0 && b[end - 1].toInt() == 0) end--
        return b.copyOf(end)
    }

    fun startScan() {
        val scanner = adapter()?.bluetoothLeScanner ?: run { log("Bluetooth wyłączony"); return }
        if (scanning.value) return
        scanItems.clear()
        val filters = if (showAll.value) emptyList() else listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(BraunUuids.BP_SERVICE)).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        log("Start skanu (${if (showAll.value) "wszystkie urządzenia" else "filtr usługi 56484AAE"})")
        runCatching { scanner.startScan(filters, settings, scanCb) }.onFailure { log("Błąd skanu: ${it.message}"); return }
        scanning.value = true
        viewModelScope.launch { delay(60_000); if (scanning.value) { log("Skan: limit 60 s"); stopScan() } }
    }

    fun stopScan() {
        if (!scanning.value) return
        runCatching { adapter()?.bluetoothLeScanner?.stopScan(scanCb) }
        scanning.value = false
        log("Stop skanu, znaleziono ${scanItems.size}")
    }

    fun adapter() = getApplication<Application>().getSystemService(BluetoothManager::class.java)?.adapter

    // ---------------- Połączenie ----------------
    fun connect(address: String) = launchOp("Połączenie") {
        stopScan()
        gatt?.closeNow()
        val dev = adapter()?.getRemoteDevice(address) ?: error("Brak adaptera")
        val g = DiagGatt(getApplication(), dev, ::log)
        gatt = g
        connectedAddress.value = address
        connState.value = "Łączenie…"
        viewModelScope.launch {
            g.state.collect { s ->
                connState.value = when (s) {
                    DiagGatt.State.CONNECTING -> "Łączenie…"
                    DiagGatt.State.CONNECTED -> "Połączono"
                    DiagGatt.State.DISCONNECTED -> "Rozłączono"
                }
            }
        }
        var ok = false
        for (attempt in 1..3) {
            try { g.connect(); ok = true; break } catch (e: Exception) {
                log("Próba $attempt nieudana: ${e.message}")
                g.closeNow(); if (attempt < 3) delay(5_000)
            }
        }
        if (!ok) error("Nie udało się połączyć")
        runCatching { g.requestMtu(256) }.onFailure { log("MTU: ${it.message}") }
        delay(200)
        g.discover()
        gattTree.value = g.dumpTree()
        log("Drzewo GATT:\n${gattTree.value}")
        notifyJob?.cancel()
        notifyJob = viewModelScope.launch { g.notifications.collect { (u, v) -> onPacket(u, v) } }
        readDeviceInfoInternal(g)
    }

    fun disconnect() { gatt?.disconnect() }

    private suspend fun readDeviceInfoInternal(g: DiagGatt) {
        val chars = listOf(0x2A29 to "Producent", 0x2A24 to "Model", 0x2A25 to "Nr seryjny", 0x2A27 to "Hardware",
            0x2A26 to "Firmware", 0x2A28 to "Software", 0x2A23 to "System ID", 0x2A50 to "PnP ID", 0x2A19 to "Bateria")
        val sb = StringBuilder()
        for ((id, label) in chars) {
            val u = UUID.fromString(String.format("%08X-0000-1000-8000-00805F9B34FB", id))
            if (!g.hasChar(u)) continue
            val r = runCatching { g.read(u) }
            if (r.isFailure) { sb.appendLine("$label: błąd ${r.exceptionOrNull()?.message}"); continue }
            val v = r.getOrThrow()
            val text = if (id in listOf(0x2A23, 0x2A50, 0x2A19)) v.toHex() else String(v).trim { it <= ' ' } + "  (${v.toHex()})"
            sb.appendLine("$label: $text")
            if (id == 0x2A26) firmware.value = String(v).trim { it <= ' ' }
            delay(100)
        }
        if (sb.isEmpty()) sb.append("Brak usługi 0x180A")
        val fw = firmware.value
        sb.appendLine("Szyfrowanie wg firmware: " + if (fw == null) "nieznane" else if (BpMeasurementParser.requiresAes(fw)) "TAK (fw > 1.0.14)" else "NIE (fw ≤ 1.0.14)")
        deviceInfo.value = sb.toString().trim()
        log("Info o urządzeniu:\n${deviceInfo.value}")
    }

    fun readDeviceInfo() = launchOp("Odczyt 0x180A") { readDeviceInfoInternal(requireGatt()) }

    // ---------------- AES ----------------
    fun aesForUse(): BraunAes? = when (aesMode.value) {
        AesMode.OFF -> null
        AesMode.ON -> BraunAes()
        AesMode.AUTO -> firmware.value?.takeIf { BpMeasurementParser.requiresAes(it) }?.let { BraunAes() }
    }

    // ---------------- Pakiety ----------------
    private fun onPacket(u: UUID, v: ByteArray) {
        when (u) {
            BraunUuids.MEASUREMENT -> decodeMeasurement("POMIAR NA ŻYWO", v)
            BraunUuids.REQUESTED_READING -> decodeMeasurement("REKORD Z PAMIĘCI", v)
            BraunUuids.ERROR -> {
                val code = if (v.isNotEmpty()) v[0].toInt() and 0xFF else -1
                val txt = when (code) { 0 -> "błąd pomiaru"; 1 -> "pompowanie"; 2 -> "wynik"; 3 -> "czas pompowania"; 4 -> "timeout"; 254 -> "sprzęt"; 255 -> "brak kalibracji"; else -> "?" }
                addDecoded("BŁĄD URZĄDZENIA: kod $code ($txt) raw ${v.toHex()}")
            }
            else -> {}
        }
    }

    private fun decodeMeasurement(title: String, v: ByteArray) {
        val selected = aesForUse() != null
        val sb = StringBuilder("$title (${v.size} B)\nraw: ${v.toHex()}\n")
        sb.append(describe("Jawnie", runCatching { BpMeasurementParser.parseMeasurement(v, null) }, !selected))
        sb.append(describe("AES", runCatching { BpMeasurementParser.parseMeasurement(v, BraunAes()) }, selected))
        addDecoded(sb.toString().trim())
    }

    private fun describe(label: String, r: Result<BpMeasurement>, chosen: Boolean): String {
        val mark = if (chosen) "  ← WYBRANE" else ""
        val m = r.getOrElse { return "[$label] nie da się zdekodować: ${it.message}$mark\n" }
        val user = when (m.userIndex) { 0 -> "A"; 1 -> "B"; null -> "-"; else -> "?${m.userIndex}" }
        val status = m.statusRaw?.let { Integer.toBinaryString(it).padStart(16, '0').chunked(4).joinToString(" ") } ?: "-"
        return buildString {
            append("[$label]$mark\n")
            append("  SYS ${fmt(m.systolic)}  DIA ${fmt(m.diastolic)}  MAP ${fmt(m.meanArterial)} ${m.unit}  puls ${m.pulse?.let(::fmt) ?: "-"}\n")
            append("  czas ${m.deviceTime ?: "-"}${if (m.clockNotSet) " (ZEGAR NIEUSTAWIONY)" else ""}  użytkownik $user\n")
            append("  status bity [15..0]: $status")
            if (m.statusRaw != null) append("  (bit0=${m.statusRaw and 1}: apka Braun='arytmia', standard='ruch'; bit2=${(m.statusRaw shr 2) and 1}: standard='nieregularny puls')")
            append('\n')
        }
    }

    private fun fmt(d: Double) = if (d.isNaN()) "NaN" else if (d == Math.floor(d)) d.toInt().toString() else "%.1f".format(d)

    private fun addDecoded(s: String) {
        decoded.add(0, "${tsFmt.format(Date())}\n$s")
        log("DEKODOWANIE:\n$s")
    }

    // ---------------- Akcje ----------------
    fun subscribeLive() = launchOp("Subskrypcja") {
        val g = requireGatt()
        for (u in listOf(BraunUuids.MEASUREMENT, BraunUuids.REQUESTED_READING, BraunUuids.ERROR, BraunUuids.INTERMEDIATE_CUFF, BraunUuids.USER_NAME)) {
            runCatching { g.subscribe(u) }.onFailure { log("Subskrypcja ${DiagGatt.short(u)}: ${it.message}") }
        }
        log("Subskrypcje gotowe. Zrób pomiar na ciśnieniomierzu.")
    }

    fun readClock() = launchOp("Zegar") {
        val v = requireGatt().read(BraunUuids.CLOCK)
        val c = runCatching { BpMeasurementParser.parseClock(v) }.getOrNull()
        addDecoded("ZEGAR raw ${v.toHex()}\n  → ${c?.time ?: "nie do zdekodowania"}${if (c?.clockNotSet == true) " (NIEUSTAWIONY)" else ""}  | telefon: ${LocalDateTime.now().withNano(0)}")
    }

    fun setClock() = launchOp("Ustaw zegar") {
        val is12 = !android.text.format.DateFormat.is24HourFormat(getApplication())
        requireGatt().write(BraunUuids.CLOCK, BraunCommands.setClock(LocalDateTime.now(), is12, aesForUse()))
        delay(300)
        val v = requireGatt().read(BraunUuids.CLOCK)
        addDecoded("ZEGAR po ustawieniu raw ${v.toHex()} → ${runCatching { BpMeasurementParser.parseClock(v).time }.getOrNull()}")
    }

    fun readCounts() = launchOp("Liczniki") {
        val v = requireGatt().read(BraunUuids.STORED_COUNTS)
        val plain = runCatching { BpMeasurementParser.parseStoredCounts(v, null) }
        val aes = runCatching { BpMeasurementParser.parseStoredCounts(v, BraunAes()) }
        val sel = aesForUse() != null
        addDecoded("LICZNIKI raw ${v.toHex()}\n  [Jawnie]${if (!sel) " ← WYBRANE" else ""} ${plain.getOrNull() ?: plain.exceptionOrNull()?.message}\n  [AES]${if (sel) " ← WYBRANE" else ""} ${aes.getOrNull() ?: aes.exceptionOrNull()?.message}")
    }

    fun pair(user: Int) = launchOp("Parowanie ${userName(user)}") {
        log("Parowanie: slot ${userName(user)}, hash 0x%06X".format(pairingHash))
        requireGatt().write(BraunUuids.PAIRING, BraunCommands.pairing(user, pairingHash))
        delay(300)
        log("Parowanie wysłane. Sprawdź ekran ciśnieniomierza, potem ponów skan (flagi i hash w reklamie).")
    }

    fun downloadMemory(user: Int) = launchOp("Pamięć ${userName(user)}") {
        val g = requireGatt()
        runCatching { g.subscribe(BraunUuids.REQUESTED_READING) }
        val aes = aesForUse()
        val raw = g.read(BraunUuids.STORED_COUNTS)
        val counts = runCatching { BpMeasurementParser.parseStoredCounts(raw, aes) }.getOrElse { error("Liczniki: ${it.message} raw ${raw.toHex()}") }
        val n = counts.forUser(user)
        log("Liczniki: $counts → do pobrania dla ${userName(user)}: $n")
        if (n == 0) { addDecoded("PAMIĘĆ ${userName(user)}: 0 rekordów ($counts)"); return@launchOp }
        var got = 0
        for (i in 0 until n) {
            var done = false
            for (attempt in 1..3) {
                try {
                    withTimeout(5_000) {
                        coroutineScope {
                            // najpierw słuchaj, potem wyślij żądanie
                            val waiter = async(start = CoroutineStart.UNDISPATCHED) {
                                g.notifications.first { it.first == BraunUuids.REQUESTED_READING }
                            }
                            g.write(BraunUuids.READING_REQUEST, BraunCommands.readingRequest(user, i, aes))
                            waiter.await()
                        }
                    }
                    done = true; got++; break
                } catch (e: TimeoutCancellationException) {
                    log("Rekord $i: brak odpowiedzi (próba $attempt)")
                }
            }
            if (!done) { log("Przerywam na rekordzie $i. Jeśli brak odpowiedzi od początku, spróbuj najpierw 'Paruj' w menu parowania."); break }
            delay(100)
        }
        log("Pobrano $got z $n rekordów (${userName(user)}). Pamięć NIE została skasowana.")
    }

    fun deleteReadings(user: Int) = launchOp("Kasowanie ${userName(user)}") {
        val g = requireGatt()
        val aes = aesForUse()
        val counts = BpMeasurementParser.parseStoredCounts(g.read(BraunUuids.STORED_COUNTS), aes)
        val n = counts.forUser(user)
        log("KASOWANIE ${userName(user)}: $n rekordów")
        g.write(BraunUuids.DELETE_READINGS, BraunCommands.deleteReadings(user, n, aes))
        delay(500)
        val after = g.read(BraunUuids.STORED_COUNTS)
        addDecoded("LICZNIKI po kasowaniu raw ${after.toHex()} → ${runCatching { BpMeasurementParser.parseStoredCounts(after, aes) }.getOrNull()}")
    }

    fun readChar(u: UUID) = launchOp("Odczyt") { requireGatt().read(u) }

    private fun userName(u: Int) = if (u == 0) "A" else "B"

    private fun requireGatt(): DiagGatt {
        val g = gatt ?: error("Brak połączenia")
        if (g.state.value != DiagGatt.State.CONNECTED) error("Urządzenie rozłączone, połącz ponownie")
        return g
    }

    private fun launchOp(name: String, block: suspend () -> Unit) {
        if (busy.value) { log("Poczekaj, trwa inna operacja"); return }
        viewModelScope.launch {
            busy.value = true
            try { block() } catch (e: Exception) { log("$name: BŁĄD ${e.javaClass.simpleName}: ${e.message}") } finally { busy.value = false }
        }
    }

    override fun onCleared() {
        stopScan(); gatt?.closeNow()
    }
}
