package pl.asystent.leki.bp

import android.content.Context
import pl.asystent.leki.core.BraunCommands

/**
 * Lokalne ustawienia zapamiętanego ciśnieniomierza Braun BUA6350 w SharedPreferences.
 * Nigdy nie trafiają do AppState ani do kopii zapasowej JSON (wzór: AutoBackup).
 */
object BpDeviceStore {
    private const val PREFS = "braun_bp_device"

    data class SavedDevice(
        val address: String,
        val name: String,
        val model: String = "",
        val firmware: String = "",
        val pairingHash: Long = 0L,
        val slotAProfileId: String = "",
        val slotBProfileId: String = "",
        val lastSyncEpochMs: Long = 0L,
        val lastAdded: Int = 0,
        val lastSkipped: Int = 0,
    ) {
        /** Zamaskowany adres do bezpiecznego wyświetlenia w UI (bez pełnego MAC). */
        val maskedAddress: String get() = maskAddress(address)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): SavedDevice? {
        val p = prefs(ctx)
        val addr = p.getString("address", null)?.takeIf { it.isNotBlank() } ?: return null
        return SavedDevice(
            address = addr,
            name = p.getString("name", "BUA6350").orEmpty().ifBlank { "BUA6350" },
            model = p.getString("model", "").orEmpty(),
            firmware = p.getString("firmware", "").orEmpty(),
            pairingHash = p.getLong("pairingHash", 0L),
            slotAProfileId = p.getString("slotAProfile", "").orEmpty(),
            slotBProfileId = p.getString("slotBProfile", "").orEmpty(),
            lastSyncEpochMs = p.getLong("lastSyncMs", 0L),
            lastAdded = p.getInt("lastAdded", 0),
            lastSkipped = p.getInt("lastSkipped", 0),
        )
    }

    fun saveDevice(ctx: Context, address: String, name: String, model: String = "", firmware: String = "") {
        val e = prefs(ctx).edit()
            .putString("address", address)
            .putString("name", name.ifBlank { "BUA6350" })
        if (model.isNotBlank()) e.putString("model", model)
        if (firmware.isNotBlank()) e.putString("firmware", firmware)
        e.apply()
    }

    fun updateInfo(ctx: Context, model: String?, firmware: String?) {
        val e = prefs(ctx).edit()
        if (!model.isNullOrBlank()) e.putString("model", model)
        if (!firmware.isNullOrBlank()) e.putString("firmware", firmware)
        e.apply()
    }

    fun profileIdForSlot(ctx: Context, userIndex: Int): String = when (userIndex) {
        0 -> prefs(ctx).getString("slotAProfile", "").orEmpty()
        1 -> prefs(ctx).getString("slotBProfile", "").orEmpty()
        else -> ""
    }

    fun setSlotProfile(ctx: Context, userIndex: Int, profileId: String) {
        val key = when (userIndex) {
            0 -> "slotAProfile"
            1 -> "slotBProfile"
            else -> return
        }
        prefs(ctx).edit().putString(key, profileId).apply()
    }

    fun recordSync(ctx: Context, added: Int, skipped: Int, epochMs: Long = System.currentTimeMillis()) {
        prefs(ctx).edit()
            .putLong("lastSyncMs", epochMs)
            .putInt("lastAdded", added)
            .putInt("lastSkipped", skipped)
            .apply()
    }

    fun getOrCreatePairingHash(ctx: Context): Long {
        val p = prefs(ctx)
        val existing = p.getLong("pairingHash", 0L)
        if (existing != 0L) return existing
        val created = BraunCommands.newPairingHash()
        p.edit().putLong("pairingHash", created).apply()
        return created
    }

    /** Usuwa tylko lokalne dane parowania/urządzenia na telefonie — nie usuwa żadnych pomiarów z dziennika. */
    fun forget(ctx: Context) {
        prefs(ctx).edit().clear().apply()
    }

    fun maskAddress(address: String): String {
        val parts = address.split(":")
        return if (parts.size == 6) "••:••:••:••:${parts[4]}:${parts[5]}" else "••••"
    }
}
