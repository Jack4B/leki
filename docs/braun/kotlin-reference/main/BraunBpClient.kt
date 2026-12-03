// Oryginalny kod (nie kopia kodu Braun/Kaz). Opis protokołu: PROTOKOL-BUA6350.md.
// Klient BLE dla Braun ExactFit 5 Connect (BUA6350): skan, połączenie, notyfikacje,
// pomiar na żywo i pobranie historii. Wymaga uprawnień opisanych w INTEGRACJA-ANDROID.md.
package com.example.braunbp

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.time.LocalDateTime
import java.util.UUID

class BraunBleException(message: String, val gattStatus: Int? = null) : Exception(message)

data class FoundMonitor(
    val device: BluetoothDevice,
    val name: String?,
    val rssi: Int,
    val adv: BraunAdvertisement?,
)

/** Skaner. Filtr po usłudze 56484AAE (urządzenie reklamuje ją także poza trybem parowania). */
@SuppressLint("MissingPermission")
class BraunBpScanner(private val context: Context) {

    fun scan(): Flow<FoundMonitor> = callbackFlow {
        val scanner = context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner
            ?: throw BraunBleException("Bluetooth wyłączony albo niedostępny")
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val rec = result.scanRecord
                val mfr = rec?.manufacturerSpecificData
                val adv = if (mfr != null && mfr.size() > 0)
                    BpMeasurementParser.parseAdvertisement(mfr.keyAt(0), mfr.valueAt(0)) else null
                trySend(FoundMonitor(result.device, rec?.deviceName, result.rssi, adv))
            }
            override fun onScanFailed(errorCode: Int) {
                close(BraunBleException("Skan nieudany, kod $errorCode"))
            }
        }
        val filters = listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(BraunUuids.BP_SERVICE)).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(filters, settings, cb)
        awaitClose { runCatching { scanner.stopScan(cb) } }
    }
}

/**
 * Jedno połączenie GATT. Operacje są szeregowane (Android pozwala na jedną operację GATT naraz).
 * Użycie: val s = BraunBpSession.connect(context, device); s.awaitReady(); ... ; s.close()
 */
@SuppressLint("MissingPermission")
class BraunBpSession private constructor(private val context: Context, private val device: BluetoothDevice) {

    enum class State { CONNECTING, READY, DISCONNECTED }

    private val _state = MutableStateFlow(State.CONNECTING)
    val state: StateFlow<State> = _state

    private val notifications = MutableSharedFlow<Pair<UUID, ByteArray>>(extraBufferCapacity = 256)
    private val opMutex = Mutex()
    private var pending: CompletableDeferred<Pair<Int, ByteArray?>>? = null
    private var gatt: BluetoothGatt? = null

    /** Szyfrowanie aktywne dla firmware > 1.0.14 (ustawiane w [awaitReady]). */
    var aes: BraunAes? = null
        private set
    var firmwareRevision: String? = null
        private set
    var modelNumber: String? = null
        private set

    /** Pomiary "na żywo" (po skończonym pomiarze na urządzeniu, ok. 40-60 s po włączeniu). */
    val liveMeasurements: Flow<BpMeasurement> = notifications
        .filter { it.first == BraunUuids.MEASUREMENT }
        .map { BpMeasurementParser.parseMeasurement(it.second, aes) }

    /** Kody błędów z BC305904 (0 pomiar, 1 pompowanie, 2 wynik, 3 czas pompowania, 4 timeout, 254 sprzęt, 255 kalibracja). */
    val errors: Flow<Int> = notifications.filter { it.first == BraunUuids.ERROR }.map { it.second.u8(0) }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                complete(status, null) // zakończ operację "connect"
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _state.value = State.DISCONNECTED
                pending?.completeExceptionally(BraunBleException("Rozłączono (status $status)", status))
                g.close()
            }
        }
        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) = complete(status, null)
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = complete(status, null)
        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = complete(status, null)
        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) = complete(status, null)

        // API 33+
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) =
            complete(status, value)
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            notifications.tryEmit(c.uuid to value.copyOf())
        }

        // API < 33
        @Deprecated("API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (Build.VERSION.SDK_INT < 33) complete(status, c.value?.copyOf())
        }
        @Deprecated("API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) notifications.tryEmit(c.uuid to (c.value?.copyOf() ?: ByteArray(0)))
        }
    }

    private fun complete(status: Int, value: ByteArray?) {
        pending?.complete(status to value)
    }

    /** Wykonaj jedną operację GATT i poczekaj na jej callback. */
    private suspend fun op(name: String, timeoutMs: Long = 10_000, start: (BluetoothGatt?) -> Boolean): ByteArray? =
        opMutex.withLock {
            val d = CompletableDeferred<Pair<Int, ByteArray?>>()
            pending = d
            try {
                if (!start(gatt)) throw BraunBleException("$name: Android odrzucił operację")
                val (status, value) = withTimeout(timeoutMs) { d.await() }
                if (status != BluetoothGatt.GATT_SUCCESS) throw BraunBleException("$name: status GATT $status", status)
                value
            } finally {
                pending = null
            }
        }

    private fun ch(service: UUID, char: UUID): BluetoothGattCharacteristic =
        gatt?.getService(service)?.getCharacteristic(char)
            ?: throw BraunBleException("Brak charakterystyki $char w usłudze $service")

    suspend fun read(service: UUID, char: UUID): ByteArray =
        op("read $char") { g -> g?.readCharacteristic(ch(service, char)) == true } ?: ByteArray(0)

    @Suppress("DEPRECATION")
    suspend fun write(service: UUID, char: UUID, value: ByteArray) {
        op("write $char") { g ->
            val c = ch(service, char)
            val type = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT // z odpowiedzią, jak oficjalna apka
            if (Build.VERSION.SDK_INT >= 33) {
                g?.writeCharacteristic(c, value, type) == BluetoothStatusCodes.SUCCESS
            } else {
                c.writeType = type; c.value = value; g?.writeCharacteristic(c) == true
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun enableNotify(c: BluetoothGattCharacteristic) {
        val g = gatt ?: return
        g.setCharacteristicNotification(c, true)
        val cccd = c.getDescriptor(BraunUuids.CCCD) ?: return
        val v = if (c.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0)
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        op("CCCD ${c.uuid}") { gg ->
            if (Build.VERSION.SDK_INT >= 33) gg?.writeDescriptor(cccd, v) == BluetoothStatusCodes.SUCCESS
            else { cccd.value = v; gg?.writeDescriptor(cccd) == true }
        }
    }

    /**
     * MTU -> discovery -> CCCD na wszystkich notify/indicate (oprócz baterii) -> odczyt DIS.
     * Po tym sesja jest gotowa. Urządzenie samo rozłącza się ok. 60 s po pomiarze/wyłączeniu.
     */
    suspend fun awaitReady() {
        runCatching { op("MTU") { it?.requestMtu(256) == true } } // nieobowiązkowe
        delay(200) // apka Brauna też robi przerwy ~200 ms
        op("discoverServices", 15_000) { it?.discoverServices() == true }
        val g = gatt ?: throw BraunBleException("Brak GATT")
        for (s in g.services) for (c in s.characteristics) {
            val p = c.properties
            val notifiable = p and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
            if (notifiable && c.uuid != BraunUuids.BATTERY_LEVEL) enableNotify(c)
        }
        firmwareRevision = runCatching { String(read(BraunUuids.DEVICE_INFO_SERVICE, BraunUuids.FIRMWARE_REV)) }.getOrNull()
        modelNumber = runCatching { String(read(BraunUuids.DEVICE_INFO_SERVICE, BraunUuids.MODEL_NUMBER)) }.getOrNull()
        val isBua6350 = modelNumber?.let { "BUA6350" in it || "BUA4500" in it } ?: true
        aes = if (isBua6350 && firmwareRevision?.let(BpMeasurementParser::requiresAes) == true) BraunAes() else null
        _state.value = State.READY
    }

    suspend fun readClock(): DeviceClock = BpMeasurementParser.parseClock(read(BraunUuids.KAZ_SERVICE, BraunUuids.CLOCK))

    suspend fun setClock(now: LocalDateTime = LocalDateTime.now(), use12h: Boolean = false) =
        write(BraunUuids.KAZ_SERVICE, BraunUuids.CLOCK, BraunCommands.setClock(now, use12h, aes))

    suspend fun readCounts(): StoredCounts =
        BpMeasurementParser.parseStoredCounts(read(BraunUuids.KAZ_SERVICE, BraunUuids.STORED_COUNTS), aes)

    /** Zapisz "hash" telefonu w slocie użytkownika (A=0, B=1). Najpewniej działa tylko w trybie parowania. */
    suspend fun pair(userIndex: Int, hash24: Long) =
        write(BraunUuids.KAZ_SERVICE, BraunUuids.PAIRING, BraunCommands.pairing(userIndex, hash24))

    /**
     * Pobierz historię jednego użytkownika: dla i = 0..n-1 zapis [user, i] do D4A0C8C3
     * i czekanie na notyfikację 991DEE0F. [deleteAfter] = true kasuje pamięć jak oficjalna apka (domyślnie NIE).
     */
    suspend fun downloadHistory(
        userIndex: Int,
        pairingHash: Long? = null,
        deleteAfter: Boolean = false,
        perRecordTimeoutMs: Long = 5_000,
    ): List<BpMeasurement> {
        if (pairingHash != null) {
            pair(userIndex, pairingHash)
            delay(200)
        }
        val count = readCounts().forUser(userIndex)
        val out = ArrayList<BpMeasurement>(count)
        for (i in 0 until count) {
            var attempt = 0
            while (true) {
                try {
                    val packet: ByteArray = withTimeout(perRecordTimeoutMs) {
                        coroutineScope {
                            // Najpierw zacznij słuchać, potem wyślij żądanie - żeby nie zgubić szybkiej odpowiedzi.
                            val reply = async(start = CoroutineStart.UNDISPATCHED) {
                                notifications.first { it.first == BraunUuids.REQUESTED_READING }.second
                            }
                            write(BraunUuids.KAZ_SERVICE, BraunUuids.READING_REQUEST, BraunCommands.readingRequest(userIndex, i, aes))
                            reply.await()
                        }
                    }
                    val m = BpMeasurementParser.parseMeasurement(packet, aes)
                    if (m.userIndex == null || m.userIndex == userIndex) out += m
                    break
                } catch (e: TimeoutCancellationException) {
                    if (++attempt >= 3) throw BraunBleException("Brak odpowiedzi dla rekordu $i")
                }
            }
        }
        if (deleteAfter && count > 0) {
            write(BraunUuids.KAZ_SERVICE, BraunUuids.DELETE_READINGS, BraunCommands.deleteReadings(userIndex, count, aes))
        }
        return out
    }

    fun close() {
        runCatching { gatt?.disconnect() }
        // gatt.close() wołane w onConnectionStateChange(DISCONNECTED)
    }

    companion object {
        /** Połącz z retry (status 133 = typowy błąd stosu Androida, ponów po 5 s jak oficjalna apka). */
        @Suppress("DEPRECATION")
        suspend fun connect(context: Context, device: BluetoothDevice, attempts: Int = 3): BraunBpSession {
            var last: Throwable? = null
            repeat(attempts) { n ->
                val s = BraunBpSession(context, device)
                try {
                    s.op("connect", 20_000) {
                        s.gatt = device.connectGatt(context, false, s.callback, BluetoothDevice.TRANSPORT_LE)
                        s.gatt != null
                    }
                    return s
                } catch (e: Exception) {
                    last = e
                    runCatching { s.gatt?.close() }
                    if (n < attempts - 1) delay(5_000)
                }
            }
            throw BraunBleException("Nie udało się połączyć: ${last?.message}")
        }
    }
}
