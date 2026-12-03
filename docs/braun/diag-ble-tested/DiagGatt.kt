// Warstwa GATT dla aplikacji diagnostycznej. Na podstawie BraunBpSession (braun-ble/kotlin),
// rozszerzona o logowanie każdego zdarzenia i blokadę niebezpiecznych zapisów.
package pl.ariku.braundiag.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import pl.ariku.braundiag.protocol.BraunUuids
import pl.ariku.braundiag.protocol.toHex
import java.util.UUID

class GattException(msg: String, val status: Int? = null) : Exception(msg)

/** Zapisy do tych charakterystyk/usług są twardo zablokowane w kodzie. */
object WriteBlocklist {
    val chars: Set<UUID> = setOf(
        BraunUuids.FACTORY_RESET,                                     // 598040AF - reset fabryczny
        UUID.fromString("F000FFC1-0451-4000-B000-000000000000"),     // TI OAD image
        UUID.fromString("F000FFC2-0451-4000-B000-000000000000"),     // TI OAD block
        UUID.fromString("825EE269-4BE8-488A-9176-F095D40256B8"),     // reset do trybu OTA
        UUID.fromString("49E63A0C-366D-403D-A3D6-6D9E31FDCC58"),     // OTA image
        UUID.fromString("7CC7A24C-EF5B-48BE-A265-2F1924CA2518"),     // OTA block
        UUID.fromString("5C21B6DD-C8B8-4D4D-91D9-CF0076304AD0"),     // OTA control
    )
    val services: Set<UUID> = setOf(
        UUID.fromString("F000FFC0-0451-4000-B000-000000000000"),
        UUID.fromString("D874AEA1-2E6E-44B4-A2E7-BCE4D34886E6"),
        UUID.fromString("BDF86A20-6851-4876-A17E-962F22142A13"),
    )
    fun isBlocked(service: UUID, char: UUID) = char in chars || service in services
}

@SuppressLint("MissingPermission")
class DiagGatt(
    private val context: Context,
    val device: BluetoothDevice,
    private val log: (String) -> Unit,
) {
    enum class State { CONNECTING, CONNECTED, DISCONNECTED }

    private val _state = MutableStateFlow(State.CONNECTING)
    val state: StateFlow<State> = _state

    private val _notifications = MutableSharedFlow<Pair<UUID, ByteArray>>(extraBufferCapacity = 512)
    val notifications: SharedFlow<Pair<UUID, ByteArray>> = _notifications

    private val mutex = Mutex()
    @Volatile private var pending: CompletableDeferred<Pair<Int, ByteArray?>>? = null
    @Volatile var gatt: BluetoothGatt? = null
        private set

    private val cb = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            log("GATT stan: status=$status newState=${stateName(newState)}")
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                _state.value = State.CONNECTED
                pending?.complete(status to null)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _state.value = State.DISCONNECTED
                pending?.completeExceptionally(GattException("Rozłączono (status $status)", status))
                runCatching { g.close() }
            }
        }
        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            log("MTU=$mtu status=$status"); pending?.complete(status to null)
        }
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            log("Discovery zakończone status=$status, usług: ${g.services.size}"); pending?.complete(status to null)
        }
        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            log("Deskryptor ${short(d.uuid)} dla ${short(d.characteristic.uuid)} zapisany status=$status"); pending?.complete(status to null)
        }
        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            log("ZAPIS OK? ${short(c.uuid)} status=$status"); pending?.complete(status to null)
        }
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            log("ODCZYT ${short(c.uuid)} status=$status <- ${value.toHex()}"); pending?.complete(status to value.copyOf())
        }
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            onNotify(c.uuid, value)
        }
        @Deprecated("API < 33") @Suppress("DEPRECATION")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (Build.VERSION.SDK_INT < 33) {
                val v = c.value?.copyOf() ?: ByteArray(0)
                log("ODCZYT ${short(c.uuid)} status=$status <- ${v.toHex()}"); pending?.complete(status to v)
            }
        }
        @Deprecated("API < 33") @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) onNotify(c.uuid, c.value?.copyOf() ?: ByteArray(0))
        }
    }

    private fun onNotify(uuid: UUID, value: ByteArray) {
        log("NOTIFY ${short(uuid)} <- ${value.toHex()} (${value.size} B)")
        _notifications.tryEmit(uuid to value.copyOf())
    }

    private suspend fun op(name: String, timeoutMs: Long = 10_000, start: () -> Boolean): ByteArray? = mutex.withLock {
        val d = CompletableDeferred<Pair<Int, ByteArray?>>()
        pending = d
        try {
            if (!start()) throw GattException("$name: Android odrzucił operację (zajęty stos albo brak połączenia)")
            val (status, value) = withTimeout(timeoutMs) { d.await() }
            if (status != BluetoothGatt.GATT_SUCCESS) throw GattException("$name: status GATT $status (${statusName(status)})", status)
            value
        } finally { pending = null }
    }

    @Suppress("DEPRECATION")
    suspend fun connect() {
        log("Łączenie z ${device.address} (TRANSPORT_LE)…")
        op("connect", 20_000) {
            gatt = device.connectGatt(context, false, cb, BluetoothDevice.TRANSPORT_LE)
            gatt != null
        }
    }

    suspend fun requestMtu(mtu: Int = 256) { op("MTU") { gatt?.requestMtu(mtu) == true } }

    suspend fun discover() { op("discoverServices", 15_000) { gatt?.discoverServices() == true } }

    fun findChar(char: UUID): BluetoothGattCharacteristic? =
        gatt?.services?.firstNotNullOfOrNull { s -> s.getCharacteristic(char) }

    fun hasChar(char: UUID) = findChar(char) != null

    private fun requireChar(char: UUID) = findChar(char) ?: throw GattException("Brak charakterystyki ${short(char)} na tym urządzeniu")

    suspend fun read(char: UUID): ByteArray {
        val c = requireChar(char)
        log("-> ODCZYT ${short(char)}")
        return op("read ${short(char)}") { gatt?.readCharacteristic(c) == true } ?: ByteArray(0)
    }

    @Suppress("DEPRECATION")
    suspend fun write(char: UUID, value: ByteArray) {
        val c = requireChar(char)
        if (WriteBlocklist.isBlocked(c.service.uuid, char)) {
            log("ZABLOKOWANO zapis do ${short(char)} (reset fabryczny/OTA)")
            throw GattException("Zapis do ${short(char)} jest zablokowany w tej aplikacji")
        }
        log("-> ZAPIS ${short(char)} -> ${value.toHex()} (${value.size} B)")
        op("write ${short(char)}") {
            val type = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            if (Build.VERSION.SDK_INT >= 33) gatt?.writeCharacteristic(c, value, type) == BluetoothStatusCodes.SUCCESS
            else { c.writeType = type; c.value = value; gatt?.writeCharacteristic(c) == true }
        }
    }

    @Suppress("DEPRECATION")
    suspend fun subscribe(char: UUID): Boolean {
        val c = findChar(char) ?: run { log("Brak ${short(char)} - pomijam subskrypcję"); return false }
        val g = gatt ?: return false
        val p = c.properties
        if (p and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) == 0) {
            log("${short(char)} nie ma notify/indicate"); return false
        }
        g.setCharacteristicNotification(c, true)
        val cccd = c.getDescriptor(BraunUuids.CCCD) ?: run { log("${short(char)} bez CCCD 0x2902"); return false }
        val v = if (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0)
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        log("-> CCCD ${short(char)} = ${v.toHex()}")
        op("CCCD ${short(char)}") {
            if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(cccd, v) == BluetoothStatusCodes.SUCCESS
            else { cccd.value = v; g.writeDescriptor(cccd) }
        }
        return true
    }

    fun disconnect() {
        log("Rozłączanie…")
        runCatching { gatt?.disconnect() }
    }

    fun closeNow() { runCatching { gatt?.close() }; _state.value = State.DISCONNECTED }

    /** Drzewo GATT jako tekst. */
    fun dumpTree(): String = buildString {
        val g = gatt ?: return "brak połączenia"
        for (s in g.services) {
            appendLine("USŁUGA ${s.uuid}  ${BraunNames.name(s.uuid)}")
            for (c in s.characteristics) {
                val blocked = if (WriteBlocklist.isBlocked(s.uuid, c.uuid)) "  [ZAPIS ZABLOKOWANY]" else ""
                appendLine("  CHAR ${c.uuid}  ${BraunNames.name(c.uuid)}")
                appendLine("       właściwości: ${props(c.properties)}$blocked")
                for (d in c.descriptors) appendLine("       desc ${d.uuid}")
            }
        }
    }

    companion object {
        fun short(u: UUID): String {
            val s = u.toString().uppercase()
            return if (s.endsWith("-0000-1000-8000-00805F9B34FB") && s.startsWith("0000")) "0x" + s.substring(4, 8) else s.substring(0, 8)
        }
        fun props(p: Int): String = listOfNotNull(
            if (p and 0x01 != 0) "broadcast" else null,
            if (p and 0x02 != 0) "read" else null,
            if (p and 0x04 != 0) "write-no-resp" else null,
            if (p and 0x08 != 0) "write" else null,
            if (p and 0x10 != 0) "notify" else null,
            if (p and 0x20 != 0) "indicate" else null,
            if (p and 0x40 != 0) "signed-write" else null,
            if (p and 0x80 != 0) "extended" else null,
        ).joinToString(", ").ifEmpty { "brak" }
        fun stateName(s: Int) = when (s) { 0 -> "DISCONNECTED"; 1 -> "CONNECTING"; 2 -> "CONNECTED"; 3 -> "DISCONNECTING"; else -> "$s" }
        fun statusName(s: Int) = when (s) {
            0 -> "SUCCESS"; 2 -> "READ_NOT_PERMITTED"; 3 -> "WRITE_NOT_PERMITTED"; 5 -> "INSUFFICIENT_AUTHENTICATION"
            6 -> "REQUEST_NOT_SUPPORTED"; 7 -> "INVALID_OFFSET"; 8 -> "TIMEOUT/INSUFFICIENT_AUTHORIZATION"; 13 -> "INVALID_ATTRIBUTE_LENGTH"
            15 -> "INSUFFICIENT_ENCRYPTION"; 19 -> "REMOTE_USER_TERMINATED"; 22 -> "LOCAL_HOST_TERMINATED"; 133 -> "GATT_ERROR (133)"
            else -> "?"
        }
    }
}

object BraunNames {
    private val map: Map<UUID, String> = mapOf(
        BraunUuids.BP_SERVICE to "[Braun: usługa pomiaru]",
        BraunUuids.MEASUREMENT to "[pomiar na żywo]",
        BraunUuids.INTERMEDIATE_CUFF to "[ciśnienie w mankiecie?]",
        BraunUuids.FEATURE to "[feature]",
        BraunUuids.KAZ_SERVICE to "[Braun/Kaz: sterowanie]",
        BraunUuids.ERROR to "[kod błędu]",
        BraunUuids.CLOCK to "[zegar]",
        BraunUuids.STORED_COUNTS to "[liczniki pamięci]",
        BraunUuids.USER_NAME to "[imię użytkownika]",
        BraunUuids.READING_REQUEST to "[żądanie rekordu]",
        BraunUuids.REQUESTED_READING to "[rekord z pamięci]",
        BraunUuids.PAIRING to "[parowanie aplikacji]",
        BraunUuids.DELETE_READINGS to "[KASOWANIE rekordów]",
        BraunUuids.MEASUREMENT_CONTROL to "[sterowanie pomiarem]",
        BraunUuids.FACTORY_RESET to "[RESET FABRYCZNY - zablokowane]",
        BraunUuids.DEVICE_INFO_SERVICE to "[Device Information]",
        BraunUuids.MODEL_NUMBER to "[model]",
        BraunUuids.FIRMWARE_REV to "[firmware]",
        BraunUuids.BATTERY_SERVICE to "[bateria]",
        BraunUuids.BATTERY_LEVEL to "[bateria 0x80/81/82]",
    )
    fun name(u: UUID) = map[u] ?: ""
}
