package pl.asystent.leki.bp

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
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import pl.asystent.leki.BuildConfig
import pl.asystent.leki.core.BraunUuids
import pl.asystent.leki.core.WriteBlocklist
import java.util.UUID

class GattException(message: String, val status: Int? = null) : Exception(message)

/**
 * Sesja GATT dla ciśnieniomierza Braun BUA6350 oparta na wzorcu zweryfikowanym na sprzęcie (DiagGatt).
 * - Serializuje operacje GATT (Mutex + CompletableDeferred) z timeoutami.
 * - Obsługuje API 33+ i starsze (< 33) w odczytach, zapisach i powiadomieniach.
 * - Każdy zapis przechodzi przez twardą blokadę [WriteBlocklist.requireWritable].
 * - W wersji release nie loguje wartości ciśnienia, MAC ani surowych bajtów.
 */
@SuppressLint("MissingPermission")
class BraunBpSession(
    private val context: Context,
    val device: BluetoothDevice,
) {
    enum class State { CONNECTING, CONNECTED, DISCONNECTED }

    private val _state = MutableStateFlow(State.CONNECTING)
    val state: StateFlow<State> = _state

    private val _notifications = MutableSharedFlow<Pair<UUID, ByteArray>>(extraBufferCapacity = 256)
    val notifications: SharedFlow<Pair<UUID, ByteArray>> = _notifications

    private enum class OpKind { CONNECT, MTU, DISCOVER, READ, WRITE, DESCRIPTOR_WRITE }
    private class PendingOp(val kind: OpKind, val deferred: CompletableDeferred<Pair<Int, ByteArray?>>)

    private val mutex = Mutex()
    private val gattLock = Any()
    @Volatile private var pending: PendingOp? = null
    @Volatile private var gatt: BluetoothGatt? = null
    @Volatile private var closed = false

    private fun debugLog(msg: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, msg)
    }

    private fun completePending(kind: OpKind, status: Int, value: ByteArray? = null) {
        val p = pending ?: return
        if (p.kind == kind) p.deferred.complete(status to value)
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            debugLog("GATT state=$newState status=$status")
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                _state.value = State.CONNECTED
                completePending(OpKind.CONNECT, status)
            } else if (newState == BluetoothProfile.STATE_CONNECTED) {
                _state.value = State.DISCONNECTED
                pending?.deferred?.completeExceptionally(GattException("Błąd połączenia z urządzeniem (status $status)", status))
                runCatching { g.close() }
                synchronized(gattLock) {
                    closed = true
                    if (gatt === g) gatt = null
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _state.value = State.DISCONNECTED
                pending?.deferred?.completeExceptionally(GattException("Rozłączono z urządzeniem (status $status)", status))
                runCatching { g.close() }
                synchronized(gattLock) {
                    closed = true
                    if (gatt === g) gatt = null
                }
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            debugLog("MTU=$mtu status=$status")
            completePending(OpKind.MTU, status)
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            debugLog("Discovery status=$status services=${g.services.size}")
            completePending(OpKind.DISCOVER, status)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            completePending(OpKind.DESCRIPTOR_WRITE, status)
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            completePending(OpKind.WRITE, status)
        }

        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            completePending(OpKind.READ, status, value.copyOf())
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            _notifications.tryEmit(c.uuid to value.copyOf())
        }

        @Deprecated("API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (Build.VERSION.SDK_INT < 33) {
                completePending(OpKind.READ, status, c.value?.copyOf() ?: ByteArray(0))
            }
        }

        @Deprecated("API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) {
                _notifications.tryEmit(c.uuid to (c.value?.copyOf() ?: ByteArray(0)))
            }
        }
    }

    private suspend fun op(kind: OpKind, name: String, timeoutMs: Long = OP_TIMEOUT_MS, start: () -> Boolean): ByteArray? =
        mutex.withLock {
            val d = CompletableDeferred<Pair<Int, ByteArray?>>()
            pending = PendingOp(kind, d)
            try {
                if (!start()) throw GattException("$name: nie udało się rozpocząć operacji Bluetooth.")
                val (status, value) = withTimeout(timeoutMs) { d.await() }
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    throw GattException("$name: błąd GATT (status $status)", status)
                }
                value
            } finally {
                pending = null
            }
        }

    suspend fun connect() {
        if (!BpPermissions.hasConnectPermission(context)) {
            throw GattException("Brak uprawnienia BLUETOOTH_CONNECT.")
        }
        _state.value = State.CONNECTING
        synchronized(gattLock) { closed = false }
        op(OpKind.CONNECT, "connect", CONNECT_TIMEOUT_MS) {
            val g = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
            synchronized(gattLock) {
                if (closed && g != null) {
                    runCatching { g.close() }
                    gatt = null
                    return@op false
                }
                gatt = g
            }
            g != null
        }
    }

    /** Łączy z ponawianiem po błędzie GATT 133 (do 3 prób, odstęp 5 s, z pełnym close między próbami). */
    suspend fun connectWithRetry(maxAttempts: Int = 3, retryDelayMs: Long = 5_000L) {
        var lastError: Exception? = null
        for (attempt in 1..maxAttempts) {
            try {
                connect()
                return
            } catch (e: kotlinx.coroutines.CancellationException) {
                closeNow()
                throw e
            } catch (e: Exception) {
                lastError = e
                closeNow()
                if (attempt < maxAttempts) delay(retryDelayMs)
            }
        }
        throw lastError ?: GattException("Nie udało się połączyć z ciśnieniomierzem.")
    }

    /** Opcjonalna negocjacja MTU (na BUA6350 fw 1.0.14 zostaje 23; błąd inny niż status 19 lub anulowanie jest ignorowany). */
    suspend fun requestMtuOptional(mtu: Int = 256) {
        try {
            op(OpKind.MTU, "MTU", 4_000L) { gatt?.requestMtu(mtu) == true }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: GattException) {
            if (e.status == STATUS_REMOTE_USER_TERMINATED || _state.value == State.DISCONNECTED) throw e
        } catch (_: Exception) {
            // opcjonalne MTU
        }
    }

    suspend fun discover() {
        op(OpKind.DISCOVER, "discoverServices", DISCOVER_TIMEOUT_MS) { gatt?.discoverServices() == true }
    }

    fun findCharacteristic(charUuid: UUID): BluetoothGattCharacteristic? =
        gatt?.services?.firstNotNullOfOrNull { s -> s.getCharacteristic(charUuid) }

    fun hasCharacteristic(charUuid: UUID): Boolean = findCharacteristic(charUuid) != null

    suspend fun read(charUuid: UUID): ByteArray {
        val c = findCharacteristic(charUuid) ?: throw GattException("Brak oczekiwanej charakterystyki na urządzeniu.")
        return op(OpKind.READ, "read") { gatt?.readCharacteristic(c) == true } ?: ByteArray(0)
    }

    /**
     * Jedyny punkt zapisu GATT w całej aplikacji.
     * Przed każdym zapisem wywołuje [WriteBlocklist.requireWritable] (reset fabryczny, OAD/OTA, kasowanie, zdalny pomiar).
     */
    @Suppress("DEPRECATION")
    suspend fun write(charUuid: UUID, value: ByteArray) {
        val c = findCharacteristic(charUuid) ?: throw GattException("Brak oczekiwanej charakterystyki na urządzeniu.")
        val serviceUuid = c.service?.uuid ?: throw GattException("Brak usługi dla charakterystyki.")
        try {
            WriteBlocklist.requireWritable(serviceUuid, charUuid)
        } catch (e: IllegalStateException) {
            throw GattException("Zapis do tej charakterystyki jest zablokowany ze względów bezpieczeństwa.")
        }
        op(OpKind.WRITE, "write") {
            val type = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt?.writeCharacteristic(c, value, type) == BluetoothStatusCodes.SUCCESS
            } else {
                c.writeType = type
                c.value = value
                gatt?.writeCharacteristic(c) == true
            }
        }
    }

    @Suppress("DEPRECATION")
    suspend fun subscribe(charUuid: UUID): Boolean {
        val c = findCharacteristic(charUuid) ?: return false
        val g = gatt ?: return false
        val props = c.properties
        val hasNotify = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
        val hasIndicate = (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
        if (!hasNotify && !hasIndicate) return false

        g.setCharacteristicNotification(c, true)
        val cccd = c.getDescriptor(BraunUuids.CCCD) ?: return false
        val enableValue = if (hasNotify) {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        }
        op(OpKind.DESCRIPTOR_WRITE, "CCCD") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(cccd, enableValue) == BluetoothStatusCodes.SUCCESS
            } else {
                cccd.value = enableValue
                g.writeDescriptor(cccd)
            }
        }
        return true
    }

    fun disconnect() {
        runCatching { gatt?.disconnect() }
    }

    fun closeNow() {
        val g = synchronized(gattLock) {
            closed = true
            val cur = gatt
            gatt = null
            cur
        }
        pending?.deferred?.cancel()
        pending = null
        runCatching { g?.close() }
        _state.value = State.DISCONNECTED
    }

    companion object {
        private const val TAG = "BraunBpSession"
        const val CONNECT_TIMEOUT_MS = 20_000L
        const val DISCOVER_TIMEOUT_MS = 15_000L
        const val OP_TIMEOUT_MS = 10_000L
        const val STATUS_REMOTE_USER_TERMINATED = 19
    }
}
