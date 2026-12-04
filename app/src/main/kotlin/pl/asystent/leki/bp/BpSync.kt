package pl.asystent.leki.bp

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.text.format.DateFormat
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import pl.asystent.leki.core.BpImport
import pl.asystent.leki.core.BpMeasurement
import pl.asystent.leki.core.BpMeasurementParser
import pl.asystent.leki.core.BraunAes
import pl.asystent.leki.core.BraunCommands
import pl.asystent.leki.core.BraunUuids
import pl.asystent.leki.core.DeviceClock
import pl.asystent.leki.core.StoredCounts
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Orkiestracja bezpiecznej synchronizacji pamięci ciśnieniomierza Braun BUA6350:
 * connect → discovery → DIS/fw → CCCD (991DEE0F) → odczyt/ustawienie zegara → liczniki → pobranie pamięci (bez kasowania) → rozłączenie.
 */
object BpSync {

    sealed class Phase {
        data object Idle : Phase()
        data object Scanning : Phase()
        data class Connecting(val attempt: Int) : Phase()
        data object ReadingInfo : Phase()
        data object SyncingClock : Phase()
        data class Downloading(val userIndex: Int, val done: Int, val total: Int) : Phase()
        data class Retrying(val attempt: Int) : Phase()
        data class Done(val output: SyncOutput) : Phase()
        data class Error(val message: String, val gattStatus: Int? = null) : Phase()
    }

    data class SyncOutput(
        val deviceAddress: String,
        val deviceName: String,
        val model: String,
        val firmware: String,
        val deviceClockBefore: DeviceClock?,
        val clockUpdated: Boolean,
        val counts: StoredCounts,
        val measurements: List<BpMeasurement>,
        val phoneNow: LocalDateTime,
        val zoneId: String,
        val incrementalStopped: Boolean = false,
    ) {
        val clockHadWarning: Boolean get() = BpImport.isClockDriftWarning(deviceClockBefore, phoneNow)
    }

    const val DEFAULT_STATUS19_RETRIES = 3

    fun friendlyError(e: GattException): String = when (e.status) {
        BraunBpSession.STATUS_REMOTE_USER_TERMINATED ->
            "Ciśnieniomierz rozłączył połączenie (status 19) mimo ponowień. Włącz go ponownie i dotknij „Synchronizuj”."
        133 ->
            "Błąd połączenia Bluetooth (status 133). Włącz ciśnieniomierz i spróbuj ponownie za chwilę."
        8 ->
            "Przekroczono czas połączenia. Upewnij się, że ciśnieniomierz jest włączony i blisko telefonu."
        else -> e.message ?: "Błąd połączenia z ciśnieniomierzem."
    }

    /**
     * Pobiera pomiary z pamięci urządzenia o podanym [address] (bez kasowania pamięci).
     * Czyta od najnowszych rekordów (indeks `total - 1` w dół) i gdy [fullSync] = false oraz podano [knownOriginKeys],
     * kończy szybciej po napotkaniu [BpImport.INCREMENTAL_STOP_AFTER_KNOWN] kolejnych już zapisanych pomiarów.
     * Przy GATT status 19 automatycznie ponawia sesję do [maxSessionRetries] razy, wznawiając od brakującego indeksu.
     */
    @SuppressLint("MissingPermission")
    suspend fun syncDevice(
        context: Context,
        address: String,
        deviceName: String = "BUA6350",
        slotsToRead: List<Int> = listOf(0, 1),
        maxSessionRetries: Int = DEFAULT_STATUS19_RETRIES,
        knownOriginKeys: Set<String> = emptySet(),
        fullSync: Boolean = false,
        onPhase: (Phase) -> Unit = {},
    ): SyncOutput {
        when (BpPermissions.checkReadiness(context, forScan = false)) {
            BpPermissions.Readiness.Ready -> Unit
            BpPermissions.Readiness.NoBle -> throw GattException("Ten telefon nie obsługuje Bluetooth Low Energy.")
            is BpPermissions.Readiness.MissingPermissions -> throw GattException("Brak uprawnień Bluetooth.")
            BpPermissions.Readiness.BluetoothOff -> throw GattException("Włącz Bluetooth w telefonie.")
            BpPermissions.Readiness.LocationOff -> throw GattException("Włącz lokalizację systemową.")
        }

        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: throw GattException("Adapter Bluetooth jest niedostępny.")
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
            ?: throw GattException("Nieprawidłowy adres urządzenia.")

        val downloadedBySlot = mutableMapOf<Int, LinkedHashMap<Int, BpMeasurement>>()
        val slotFinished = mutableSetOf<Int>()
        var incrementalStopped = false
        var model = ""
        var firmware = ""
        var clockBefore: DeviceClock? = null
        var clockUpdated = false
        var counts = StoredCounts(2, 60, 0, 0)
        val phoneNow = LocalDateTime.now().withNano(0)
        val zoneId = ZoneId.systemDefault().id

        var lastError: Exception? = null
        for (sessionAttempt in 1..maxSessionRetries.coerceAtLeast(1)) {
            if (sessionAttempt > 1) {
                onPhase(Phase.Retrying(sessionAttempt))
                delay(1_500L)
            }
            val session = BraunBpSession(context, device)
            try {
                onPhase(Phase.Connecting(sessionAttempt))
                session.connectWithRetry()
                session.requestMtuOptional(256)
                delay(200)
                session.discover()

                onPhase(Phase.ReadingInfo)
                if (model.isEmpty() && session.hasCharacteristic(BraunUuids.MODEL_NUMBER)) {
                    model = runOptional(session) {
                        String(session.read(BraunUuids.MODEL_NUMBER), Charsets.UTF_8).trim { it <= ' ' }
                    }.orEmpty()
                    delay(100)
                }
                if (firmware.isEmpty() && session.hasCharacteristic(BraunUuids.FIRMWARE_REV)) {
                    firmware = runOptional(session) {
                        String(session.read(BraunUuids.FIRMWARE_REV), Charsets.UTF_8).trim { it <= ' ' }
                    }.orEmpty()
                    delay(100)
                }
                val aes: BraunAes? = if (BpMeasurementParser.requiresAes(firmware)) BraunAes() else null

                // Subskrypcja odpowiedzi z pamięci (obowiązkowa) + opcjonalny pomiar na żywo (nie opieramy na nim synchronizacji)
                if (!session.subscribe(BraunUuids.REQUESTED_READING)) {
                    throw GattException("Nie udało się włączyć powiadomień pamięci na urządzeniu.")
                }
                val liveMeasurements = mutableListOf<BpMeasurement>()
                runOptional(session) { session.subscribe(BraunUuids.MEASUREMENT) }
                delay(100)

                coroutineScope {
                    val liveJob = async(start = CoroutineStart.UNDISPATCHED) {
                        session.notifications.collect { (uuid, raw) ->
                            if (uuid == BraunUuids.MEASUREMENT) {
                                runCatching { BpMeasurementParser.parseMeasurement(raw, aes) }
                                    .getOrNull()
                                    ?.let { synchronized(liveMeasurements) { liveMeasurements.add(it) } }
                            }
                        }
                    }
                    try {
                        // Odczyt zegara przed ustawieniem, aby zachować clockBefore do korekty czasu rekordów przy looksUnset
                        if (clockBefore == null && session.hasCharacteristic(BraunUuids.CLOCK)) {
                            onPhase(Phase.SyncingClock)
                            clockBefore = runOptional(session) {
                                BpMeasurementParser.parseClock(session.read(BraunUuids.CLOCK), aes)
                            }
                            delay(100)
                        }
                        if (!clockUpdated && session.hasCharacteristic(BraunUuids.CLOCK)) {
                            val use12h = !DateFormat.is24HourFormat(context)
                            val now = LocalDateTime.now().withNano(0)
                            clockUpdated = runOptional(session) {
                                session.write(BraunUuids.CLOCK, BraunCommands.setClock(now, use12h, aes))
                                true
                            } == true
                            delay(150)
                        }

                        // Odczyt liczników pamięci (4 B jawnie na fw ≤ 1.0.14)
                        val rawCounts = session.read(BraunUuids.STORED_COUNTS)
                        counts = BpMeasurementParser.parseStoredCounts(rawCounts, aes)
                        delay(100)

                        // Pobranie rekordów od NAJNOWSZEGO (total - 1 w dół), z wczesnym zatrzymaniem po trafieniu na już zapisane
                        for (slot in slotsToRead) {
                            if (slot in slotFinished) continue
                            val total = counts.forUser(slot)
                            if (total <= 0) {
                                slotFinished.add(slot)
                                continue
                            }
                            val slotMap = downloadedBySlot.getOrPut(slot) { LinkedHashMap() }
                            var consecutiveKnown = 0
                            for (i in (total - 1) downTo 0) {
                                val existing = slotMap[i]
                                val measurement = if (existing != null) {
                                    existing
                                } else {
                                    onPhase(Phase.Downloading(slot, slotMap.size, total))
                                    val packet = requestRecordWithRetry(session, slot, i, aes)
                                        ?: throw GattException("Ciśnieniomierz nie odesłał rekordu ${i + 1} z $total.")
                                    val parsed = BpMeasurementParser.parseMeasurement(packet, aes)
                                    slotMap[i] = parsed
                                    onPhase(Phase.Downloading(slot, slotMap.size, total))
                                    delay(100)
                                    parsed
                                }
                                if (!fullSync && BpImport.isKnownForIncrementalStop(measurement, address, phoneNow, clockBefore, knownOriginKeys)) {
                                    consecutiveKnown++
                                    if (consecutiveKnown >= BpImport.INCREMENTAL_STOP_AFTER_KNOWN) {
                                        if (i > 0) incrementalStopped = true
                                        break
                                    }
                                } else {
                                    consecutiveKnown = 0
                                }
                            }
                            slotFinished.add(slot)
                        }
                    } finally {
                        liveJob.cancel()
                    }
                }

                // Rekordy pobrane — zwracamy w kolejności chronologicznej (od najstarszego pobranego), bez kasowania pamięci
                BpDeviceStore.updateInfo(context, model, firmware)
                val allMeasurements = slotsToRead.flatMap { slot ->
                    downloadedBySlot[slot]?.entries?.sortedBy { it.key }?.map { it.value }.orEmpty()
                } + synchronized(liveMeasurements) { liveMeasurements.toList() }
                val output = SyncOutput(
                    deviceAddress = address,
                    deviceName = deviceName,
                    model = model,
                    firmware = firmware,
                    deviceClockBefore = clockBefore,
                    clockUpdated = clockUpdated,
                    counts = counts,
                    measurements = allMeasurements,
                    phoneNow = phoneNow,
                    zoneId = zoneId,
                    incrementalStopped = incrementalStopped,
                )
                onPhase(Phase.Done(output))
                return output
            } catch (e: GattException) {
                lastError = e
                val isStatus19 = e.status == BraunBpSession.STATUS_REMOTE_USER_TERMINATED
                if (!isStatus19 || sessionAttempt >= maxSessionRetries) throw e
            } finally {
                // NonCancellable gwarantuje wywołanie closeNow() także przy anulowaniu korutyny (brak wycieku BluetoothGatt).
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    session.disconnect()
                    delay(100)
                    session.closeNow()
                }
            }
        }
        throw lastError ?: GattException("Synchronizacja nie powiodła się.")
    }

    /** Uruchamia krok opcjonalny bez połykania anulowania korutyny ani rozłączenia GATT status 19. */
    private suspend inline fun <T> runOptional(session: BraunBpSession, block: suspend () -> T): T? = try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: GattException) {
        if (e.status == BraunBpSession.STATUS_REMOTE_USER_TERMINATED || session.state.value == BraunBpSession.State.DISCONNECTED) {
            throw e
        }
        null
    } catch (_: Exception) {
        null
    }

    private suspend fun requestRecordWithRetry(
        session: BraunBpSession,
        userIndex: Int,
        recordIndex: Int,
        aes: BraunAes?,
    ): ByteArray? {
        for (attempt in 1..3) {
            try {
                return withTimeout(RECORD_TIMEOUT_MS) {
                    coroutineScope {
                        // Zawsze najpierw zacznij słuchać, dopiero potem wyślij żądanie rekordu
                        val waiter = async(start = CoroutineStart.UNDISPATCHED) {
                            session.notifications.first { it.first == BraunUuids.REQUESTED_READING }.second
                        }
                        session.write(
                            BraunUuids.READING_REQUEST,
                            BraunCommands.readingRequest(userIndex, recordIndex, aes),
                        )
                        waiter.await()
                    }
                }
            } catch (_: TimeoutCancellationException) {
                if (attempt < 3) delay(200)
            }
        }
        return null
    }

    private const val RECORD_TIMEOUT_MS = 5_000L
}
