package pl.asystent.leki.bp

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Kontrola uprawnień i gotowości Bluetooth LE na Androidzie 8–16 (API 26–35+).
 * Na Androidzie 12+ wymagane są BLUETOOTH_SCAN (neverForLocation) i BLUETOOTH_CONNECT.
 * Na Androidzie 8–11 system wymaga ACCESS_FINE_LOCATION oraz włączonej lokalizacji systemowej do skanu BLE.
 */
object BpPermissions {

    sealed class Readiness {
        data object Ready : Readiness()
        data object NoBle : Readiness()
        data class MissingPermissions(val permissions: List<String>) : Readiness()
        data object BluetoothOff : Readiness()
        data object LocationOff : Readiness()
    }

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun missingPermissions(ctx: Context): List<String> =
        requiredPermissions().filter {
            ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
        }

    fun hasPermissions(ctx: Context): Boolean = missingPermissions(ctx).isEmpty()

    fun hasConnectPermission(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun isBleSupported(ctx: Context): Boolean {
        if (!ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) return false
        return ctx.getSystemService(BluetoothManager::class.java)?.adapter != null
    }

    fun isBluetoothEnabled(ctx: Context): Boolean =
        ctx.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

    fun requiresSystemLocationForScan(): Boolean = Build.VERSION.SDK_INT <= Build.VERSION_CODES.R

    fun isLocationEnabled(ctx: Context): Boolean {
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }

    /** Sprawdza gotowość urządzenia do skanowania (lub łączenia po zapisanym adresie, gdy [forScan] == false). */
    fun checkReadiness(ctx: Context, forScan: Boolean = true): Readiness {
        if (!isBleSupported(ctx)) return Readiness.NoBle
        val missing = missingPermissions(ctx)
        if (missing.isNotEmpty()) return Readiness.MissingPermissions(missing)
        if (!isBluetoothEnabled(ctx)) return Readiness.BluetoothOff
        if (forScan && requiresSystemLocationForScan() && !isLocationEnabled(ctx)) return Readiness.LocationOff
        return Readiness.Ready
    }

    fun explainMissingPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "Aby wyszukać i odczytać pomiary z ciśnieniomierza Braun, aplikacja potrzebuje uprawnień „Urządzenia w pobliżu” (Bluetooth). Dane zostają wyłącznie na telefonie."
        } else {
            "Na Androidzie 11 i starszym system wymaga uprawnienia lokalizacji oraz włączonej lokalizacji systemowej do wyszukania ciśnieniomierza Bluetooth. Aplikacja nie odczytuje ani nie zapisuje Twojego położenia."
        }

    fun openBluetoothSettings(ctx: Context) {
        val i = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }

    fun openLocationSettings(ctx: Context) {
        val i = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }

    fun openAppSettings(ctx: Context) {
        val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }
}
