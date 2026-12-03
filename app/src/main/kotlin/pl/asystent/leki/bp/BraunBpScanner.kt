package pl.asystent.leki.bp

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import pl.asystent.leki.core.BpMeasurementParser
import pl.asystent.leki.core.BraunAdvertisement
import pl.asystent.leki.core.BraunUuids

data class ScannedBraun(
    val device: BluetoothDevice,
    val address: String,
    val name: String,
    val rssi: Int,
    val adv: BraunAdvertisement?,
)

class BraunScanException(message: String, val errorCode: Int? = null) : Exception(message)

/**
 * Skaner BLE z filtrem usługi pomiarowej Braun (56484AAE-…).
 * Sprawdza uprawnienia i stan Bluetooth przed startem; zawsze wywołuje stopScan w awaitClose.
 */
class BraunBpScanner(private val context: Context) {

    @SuppressLint("MissingPermission")
    fun scan(): Flow<ScannedBraun> = callbackFlow {
        when (BpPermissions.checkReadiness(context, forScan = true)) {
            BpPermissions.Readiness.Ready -> Unit
            BpPermissions.Readiness.NoBle -> {
                close(BraunScanException("Ten telefon nie obsługuje Bluetooth Low Energy."))
                return@callbackFlow
            }
            is BpPermissions.Readiness.MissingPermissions -> {
                close(BraunScanException("Brak wymaganych uprawnień Bluetooth do skanowania."))
                return@callbackFlow
            }
            BpPermissions.Readiness.BluetoothOff -> {
                close(BraunScanException("Bluetooth jest wyłączony."))
                return@callbackFlow
            }
            BpPermissions.Readiness.LocationOff -> {
                close(BraunScanException("Włącz lokalizację systemową (wymóg Androida 11 i starszego dla skanu Bluetooth)."))
                return@callbackFlow
            }
        }

        val scanner = context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner
        if (scanner == null) {
            close(BraunScanException("Skaner Bluetooth jest niedostępny."))
            return@callbackFlow
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                emitIfBraun(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach(::emitIfBraun)
            }

            override fun onScanFailed(errorCode: Int) {
                close(BraunScanException("Nie udało się uruchomić skanowania Bluetooth (kod $errorCode).", errorCode))
            }

            private fun emitIfBraun(r: ScanResult) {
                val rec = r.scanRecord
                val name = rec?.deviceName ?: runCatching { r.device.name }.getOrNull().orEmpty()
                val mfr = rec?.manufacturerSpecificData
                var adv: BraunAdvertisement? = null
                if (mfr != null) {
                    for (i in 0 until mfr.size()) {
                        val parsed = BpMeasurementParser.parseAdvertisement(mfr.keyAt(i), mfr.valueAt(i))
                        if (parsed != null) {
                            adv = parsed
                            break
                        }
                    }
                }
                // Akceptujemy BUA6350 / model 3 albo urządzenia reklamujące usługę BP z nazwą BUA*
                val matchesModel = adv == null || adv.modelCode == 3
                val matchesName = name.isBlank() || name.startsWith("BUA", ignoreCase = true)
                if (!matchesModel && !matchesName) return

                trySend(
                    ScannedBraun(
                        device = r.device,
                        address = r.device.address,
                        name = name.ifBlank { "BUA6350" },
                        rssi = r.rssi,
                        adv = adv,
                    ),
                )
            }
        }

        val filters = listOf(
            ScanFilter.Builder().setServiceUuid(ParcelUuid(BraunUuids.BP_SERVICE)).build(),
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val started = runCatching { scanner.startScan(filters, settings, callback) }
        if (started.isFailure) {
            close(BraunScanException("Nie udało się rozpocząć skanowania Bluetooth."))
            return@callbackFlow
        }

        awaitClose {
            runCatching { scanner.stopScan(callback) }
        }
    }

    companion object {
        const val SCAN_TIMEOUT_MS = 60_000L
    }
}
