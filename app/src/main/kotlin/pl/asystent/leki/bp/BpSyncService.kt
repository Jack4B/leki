package pl.asystent.leki.bp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.asystent.leki.MainActivity
import pl.asystent.leki.R

/**
 * Usługa pierwszoplanowa (FGS typu `connectedDevice`) utrzymująca krótką sesję synchronizacji BLE
 * z ciśnieniomierzem Braun BUA6350, w tym ponawianie po GATT status 19 (do 3 prób).
 *
 * Powiadomienie używa [NotificationCompat.VISIBILITY_PRIVATE] i nigdy nie zawiera wartości ciśnienia ani MAC.
 * Usługa kończy się natychmiast po zakończeniu albo błędzie synchronizacji.
 */
class BpSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            syncJob?.cancel()
            _phase.value = BpSync.Phase.Idle
            finishForeground()
            return START_NOT_STICKY
        }

        val address = intent?.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val name = intent?.getStringExtra(EXTRA_NAME).orEmpty().ifBlank { "BUA6350" }
        if (address.isBlank() || !BpPermissions.hasConnectPermission(this)) {
            _lastError.value = "Brak uprawnień Bluetooth albo zapisanego urządzenia."
            _phase.value = BpSync.Phase.Idle
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel(this)
        val started = runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification("Łączenie z ciśnieniomierzem…"), fgsType)
            true
        }.getOrDefault(false)

        if (!started) {
            _lastError.value = "System nie zezwolił na uruchomienie synchronizacji w tle."
            _phase.value = BpSync.Phase.Idle
            stopSelf()
            return START_NOT_STICKY
        }

        if (syncJob?.isActive == true) return START_NOT_STICKY

        _lastError.value = ""
        _pendingOutput.value = null
        syncJob = serviceScope.launch {
            try {
                val out = BpSync.syncDevice(
                    context = applicationContext,
                    address = address,
                    deviceName = name,
                    maxSessionRetries = BpSync.DEFAULT_STATUS19_RETRIES,
                ) { ph ->
                    _phase.value = ph
                    updateNotification(phaseNoticeText(ph))
                }
                _pendingOutput.value = out
                _phase.value = BpSync.Phase.Idle
            } catch (_: CancellationException) {
                _phase.value = BpSync.Phase.Idle
            } catch (e: GattException) {
                _phase.value = BpSync.Phase.Idle
                _lastError.value = BpSync.friendlyError(e)
            } catch (_: Exception) {
                _phase.value = BpSync.Phase.Idle
                _lastError.value = "Synchronizacja nie powiodła się. Sprawdź, czy ciśnieniomierz jest włączony."
            } finally {
                finishForeground()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        syncJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun finishForeground() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NOTIF_ID, buildNotification(text)) }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openPending = PendingIntent.getActivity(
            this, 41, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val cancelIntent = Intent(this, BpSyncService::class.java).setAction(ACTION_CANCEL)
        val cancelPending = PendingIntent.getService(
            this, 42, cancelIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val publicVer = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Synchronizacja urządzenia Bluetooth")
            .build()

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setContentTitle("Synchronizacja ciśnieniomierza")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVer)
            .setContentIntent(openPending)
            .addAction(0, "Anuluj", cancelPending)
            .build()
    }

    private fun phaseNoticeText(phase: BpSync.Phase): String = when (phase) {
        BpSync.Phase.Scanning -> "Szukanie ciśnieniomierza…"
        is BpSync.Phase.Connecting -> "Łączenie z ciśnieniomierzem…"
        BpSync.Phase.ReadingInfo -> "Odczyt informacji o urządzeniu…"
        BpSync.Phase.SyncingClock -> "Synchronizacja zegara…"
        is BpSync.Phase.Downloading -> "Pobieranie pamięci (${phase.done}/${phase.total})…"
        is BpSync.Phase.Retrying -> "Ponawianie połączenia (próba ${phase.attempt})…"
        else -> "Synchronizacja w toku…"
    }

    companion object {
        private const val CHANNEL_ID = "bp_sync"
        private const val NOTIF_ID = 4101
        private const val EXTRA_ADDRESS = "address"
        private const val EXTRA_NAME = "name"
        private const val ACTION_CANCEL = "pl.asystent.leki.BP_SYNC_CANCEL"

        private val _phase = MutableStateFlow<BpSync.Phase>(BpSync.Phase.Idle)
        val phase: StateFlow<BpSync.Phase> = _phase.asStateFlow()

        private val _pendingOutput = MutableStateFlow<BpSync.SyncOutput?>(null)
        val pendingOutput: StateFlow<BpSync.SyncOutput?> = _pendingOutput.asStateFlow()

        private val _lastError = MutableStateFlow("")
        val lastError: StateFlow<String> = _lastError.asStateFlow()

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    ctx.getString(R.string.channel_bp_sync),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    setShowBadge(false)
                    enableVibration(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(ch)
            }
        }

        /**
         * Uruchamia synchronizację w usłudze pierwszoplanowej `connectedDevice` (z widocznej aktywności).
         * Zwraca `false`, gdy system odrzuci start FGS (wywołujący może wtedy uruchomić sesję bezpośrednio w korutynie UI).
         */
        fun startSync(ctx: Context, address: String, name: String): Boolean {
            if (!BpPermissions.hasConnectPermission(ctx)) return false
            ensureChannel(ctx)
            val intent = Intent(ctx, BpSyncService::class.java)
                .putExtra(EXTRA_ADDRESS, address)
                .putExtra(EXTRA_NAME, name)
            return runCatching {
                ContextCompat.startForegroundService(ctx, intent)
                true
            }.getOrDefault(false)
        }

        fun cancelSync(ctx: Context) {
            val intent = Intent(ctx, BpSyncService::class.java).setAction(ACTION_CANCEL)
            runCatching { ctx.startService(intent) }
            _phase.value = BpSync.Phase.Idle
        }

        fun consumePendingOutput() {
            _pendingOutput.value = null
        }

        fun clearError() {
            _lastError.value = ""
        }

        fun setFallbackState(phase: BpSync.Phase? = null, output: BpSync.SyncOutput? = null, error: String? = null) {
            if (phase != null) _phase.value = phase
            if (output != null) _pendingOutput.value = output
            if (error != null) _lastError.value = error
        }
    }
}
