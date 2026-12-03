// Oryginalny kod (nie kopia kodu Braun/Kaz). Opis protokołu: PROTOKOL-BUA6350.md.
// Czysty Kotlin/JVM bez zależności od Androida, więc testy jednostkowe idą na zwykłym JVM.
package com.example.braunbp

import java.time.LocalDateTime
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/** UUID-y GATT ciśnieniomierzy Braun/Kaz (BUA6350, BPW4500, BUA7200). */
object BraunUuids {
    private fun u(s: String): UUID = UUID.fromString(s)
    private fun sig(short: Int): UUID = u(String.format("%08X-0000-1000-8000-00805F9B34FB", short))

    // Usługa pomiarowa (też w reklamie BLE, filtr skanowania)
    val BP_SERVICE = u("56484AAE-A8EB-4A97-AC19-A8EA6373E05A")
    val MEASUREMENT = u("2DB34480-BCE5-4BB7-9F56-55BD202317C5")          // notify
    val INTERMEDIATE_CUFF = u("77AB1C51-2F6B-4A7B-81AF-5E301984BF13")    // notify (nieużywane przez apkę)
    val FEATURE = u("C3A2ED78-B3F1-4086-AB3B-BF3C5685A745")              // read (nieużywane)

    // Usługa sterująca Kaz
    val KAZ_SERVICE = u("BB647F01-D352-48DE-9015-D055B1355D7B")
    val ERROR = u("BC305904-03CD-4858-8AE0-B184F2A52898")                // notify
    val CLOCK = u("6114AC81-2A71-4ACC-ADA5-555B63E8C5E1")                // read/write
    val STORED_COUNTS = u("25775D68-EB3F-4EE5-961A-5312516CB0CA")        // read
    val USER_NAME = u("FCE1BE76-A487-4331-96B0-53C8097E306C")            // write/notify
    val READING_REQUEST = u("D4A0C8C3-6387-4ACA-BFAB-21AC412E5BE8")      // write
    val REQUESTED_READING = u("991DEE0F-75C1-4C7C-93ED-78FEF7F8E6DB")    // notify
    val PAIRING = u("DEFFE5DE-90B2-4D5C-9888-76BDAA950C78")              // write
    val DELETE_READINGS = u("2DF251D7-B858-450C-9779-32745E5E4727")      // write - KASUJE pamięć!
    val MEASUREMENT_CONTROL = u("53EBC2CE-344C-4C5D-9D65-4740AA4660CD")  // write
    val FACTORY_RESET = u("598040AF-4DE1-45F2-853F-9ABA929FCFD2")        // write - NIGDY nie używać

    // Standardowe
    val DEVICE_INFO_SERVICE = sig(0x180A)
    val MODEL_NUMBER = sig(0x2A24)
    val FIRMWARE_REV = sig(0x2A26)
    val BATTERY_SERVICE = sig(0x180F)
    val BATTERY_LEVEL = sig(0x2A19)
    val CCCD = sig(0x2902)
}

enum class PressureUnit { MMHG, KPA }

data class BpMeasurement(
    val systolic: Double,
    val diastolic: Double,
    val meanArterial: Double,
    val unit: PressureUnit,
    val pulse: Double?,
    /** Czas z zegara ciśnieniomierza (czas lokalny urządzenia, bez strefy). */
    val deviceTime: LocalDateTime?,
    /** Bit 7 bajtu miesiąca: zegar urządzenia nie był ustawiony (liczy od wartości domyślnej). */
    val clockNotSet: Boolean,
    /** 0 = użytkownik A, 1 = użytkownik B. */
    val userIndex: Int?,
    /** Surowe 16 bitów statusu, do własnej interpretacji. */
    val statusRaw: Int?,
    val raw: ByteArray,
) {
    /** Tak interpretuje bit 0 oficjalna aplikacja ("irregular pulse"). */
    val irregularHeartbeatBraunApp: Boolean get() = statusRaw?.let { it and 0x0001 != 0 } ?: false
    /** Interpretacja wg standardu Bluetooth 0x2A35 (bit 0 = ruch ciała, bit 2 = nieregularny puls). */
    val bodyMovementStandard: Boolean get() = statusRaw?.let { it and 0x0001 != 0 } ?: false
    val irregularPulseStandard: Boolean get() = statusRaw?.let { it and 0x0004 != 0 } ?: false

    override fun equals(other: Any?) = other is BpMeasurement && raw.contentEquals(other.raw)
    override fun hashCode() = raw.contentHashCode()
}

data class StoredCounts(val numUsers: Int, val maxPerUser: Int, val userA: Int, val userB: Int) {
    fun forUser(userIndex: Int) = if (userIndex == 0) userA else if (userIndex == 1) userB else 0
}

data class DeviceClock(val time: LocalDateTime?, val clockNotSet: Boolean) {
    /**
     * Na BUA6350 fw 1.0.14 zegar fabryczny to 2000-01-01 (tu 01:48:00) bez bitu 7 miesiąca.
     * Traktuj to tak samo jak [clockNotSet].
     */
    val looksUnset: Boolean get() = clockNotSet || (time?.year ?: 0) in 1..2000
}

/** Dane producenta z reklamy BLE (pole 0xFF). */
data class BraunAdvertisement(
    val modelCode: Int,        // 1 = BPW4500, 2 = BUA7200, 3 = BUA6350/BUA4500, 4 = BUA4075
    val numUsers: Int,
    val userAPairable: Boolean,
    val userBPairable: Boolean,
    val ledActive: Boolean,
    val userAHash: Long,       // 24 bity
    val userBHash: Long,
) {
    val isPairingMode get() = userAPairable || userBPairable
    /** Indeks użytkownika (0/1), do którego urządzenie przypisało nasz hash, albo null. */
    fun userIndexFor(ourHash: Long): Int? = when (ourHash) {
        0L -> null
        userAHash -> 0
        userBHash -> 1
        else -> null
    }
}

/**
 * Szyfrowanie warstwy aplikacji dla BUA6350 z firmware NOWSZYM niż 1.0.14.
 * Jeden blok AES-128 w trybie ECB, bez IV. Klucz to publicznie znany klucz
 * przykładowy z FIPS-197 / NIST SP 800-38A (2b7e1516...), stały w aplikacji.
 */
class BraunAes(private val key: ByteArray = DEFAULT_KEY) {
    init { require(key.size == 16) }

    fun encryptBlock(block16: ByteArray): ByteArray {
        require(block16.size == 16)
        return cipher(Cipher.ENCRYPT_MODE).doFinal(block16)
    }

    fun decryptBlock(block16: ByteArray): ByteArray {
        require(block16.size == 16)
        return cipher(Cipher.DECRYPT_MODE).doFinal(block16)
    }

    /** Komenda: dopełnij 0xFF do 16 B i zaszyfruj. */
    fun encryptCommand(payload: ByteArray): ByteArray = encryptBlock(padFF(payload, 16))

    /** Odszyfruj 16 B od [offset], resztę pakietu zostaw bez zmian. */
    fun decryptInPlaceCopy(packet: ByteArray, offset: Int): ByteArray {
        require(packet.size >= offset + 16) { "Pakiet za krótki na blok AES: ${packet.size}" }
        val out = packet.copyOf()
        decryptBlock(packet.copyOfRange(offset, offset + 16)).copyInto(out, offset)
        return out
    }

    private fun cipher(mode: Int) = Cipher.getInstance("AES/ECB/NoPadding").apply {
        init(mode, SecretKeySpec(key, "AES"))
    }

    companion object {
        val DEFAULT_KEY: ByteArray = hex("2b7e151628aed2a6abf7158809cf4f3c")
        fun padFF(data: ByteArray, size: Int) = ByteArray(size) { i -> if (i < data.size) data[i] else 0xFF.toByte() }
    }
}

object BpMeasurementParser {

    private const val FLAG_KPA = 0x01
    private const val FLAG_TIMESTAMP = 0x02
    private const val FLAG_PULSE = 0x04
    private const val FLAG_USER = 0x08
    private const val FLAG_STATUS = 0x10

    /**
     * Pakiet z 2DB34480 (pomiar na żywo) albo 991DEE0F (rekord z pamięci).
     * Układ jak w standardzie 0x2A35, tylko o stałych offsetach (pola nieobecne wg flag i tak zajmują miejsce
     * w implementacji Brauna - patrz PROTOKOL §5). Przy [aes] != null bajty 1..16 są zaszyfrowane.
     */
    fun parseMeasurement(packet: ByteArray, aes: BraunAes? = null): BpMeasurement {
        require(packet.size >= 7) { "Pakiet pomiaru za krótki: ${packet.size} B" }
        val p = if (aes != null) aes.decryptInPlaceCopy(packet, 1) else packet
        val flags = p.u8(0)

        var time: LocalDateTime? = null
        var clockNotSet = false
        if (flags and FLAG_TIMESTAMP != 0 && p.size >= 14) {
            val monthByte = p.u8(9)
            clockNotSet = monthByte and 0x80 != 0
            time = safeDate(p.u16(7), monthByte and 0x7F, p.u8(10), p.u8(11), p.u8(12), p.u8(13))
        }
        val pulse = if (flags and FLAG_PULSE != 0 && p.size >= 16) sfloat(p.u16(14)) else null
        val user = if (flags and FLAG_USER != 0 && p.size >= 17) p.u8(16) else null
        val status = if (flags and FLAG_STATUS != 0 && p.size >= 19) p.u16(17) else null

        return BpMeasurement(
            systolic = sfloat(p.u16(1)),
            diastolic = sfloat(p.u16(3)),
            meanArterial = sfloat(p.u16(5)),
            unit = if (flags and FLAG_KPA != 0) PressureUnit.KPA else PressureUnit.MMHG,
            pulse = pulse,
            deviceTime = time,
            clockNotSet = clockNotSet,
            userIndex = user,
            statusRaw = status,
            raw = packet.copyOf(),
        )
    }

    /** 25775D68: [liczba użytkowników, max rekordów/użytkownika, rekordy A, rekordy B]. */
    fun parseStoredCounts(value: ByteArray, aes: BraunAes? = null): StoredCounts {
        val v = if (aes != null) aes.decryptBlock(value.copyOfRange(0, 16)) else value
        require(v.size >= 4) { "Za krótka odpowiedź liczników: ${v.size} B" }
        return StoredCounts(v.u8(0), v.u8(1), v.u8(2), v.u8(3))
    }

    /** 6114AC81 (odczyt): [miesiąc|0x80?, dzień, rok LE (2), godz, min, sek, ...]. */
    fun parseClock(value: ByteArray): DeviceClock {
        require(value.size >= 7)
        val m = value.u8(0)
        return DeviceClock(safeDate(value.u16(2), m and 0x7F, value.u8(1), value.u8(4), value.u8(5), value.u8(6)), m and 0x80 != 0)
    }

    /**
     * Dane producenta. Android podaje je jako (klucz = pierwsze 2 bajty LE, wartość = reszta),
     * a Braun nie używa tam prawdziwego Company ID: bajt 0 = model, bajt 1 = flagi.
     */
    fun parseAdvertisement(companyIdKey: Int, value: ByteArray): BraunAdvertisement? {
        val model = companyIdKey and 0xFF
        val flags = (companyIdKey shr 8) and 0xFF
        if (model == 0 || value.size < 6) return null
        return BraunAdvertisement(
            modelCode = model,
            numUsers = flags and 0x0F,
            userAPairable = flags and 0x10 != 0,
            userBPairable = flags and 0x20 != 0,
            ledActive = flags and 0x40 != 0,
            userAHash = be24(value, 0),
            userBHash = be24(value, 3),
        )
    }

    /** true, gdy firmware (np. "1.0.15/A01.004") jest ŚCIŚLE nowszy niż 1.0.14 -> komendy/odczyty szyfrowane. */
    fun requiresAes(firmwareRevision: String, minExclusive: String = "1.0.14"): Boolean {
        val fw = firmwareRevision.substringBefore('/').trim().split('.').mapNotNull { it.toIntOrNull() }
        val min = minExclusive.split('.').mapNotNull { it.toIntOrNull() }
        if (fw.isEmpty()) return false
        for (i in min.indices) {
            val a = fw.getOrElse(i) { 0 }
            if (a != min[i]) return a > min[i]
        }
        return false
    }

    /** IEEE-11073 SFLOAT. Dla wartości Brauna wykładnik = 0, więc to po prostu uint16. */
    fun sfloat(raw: Int): Double {
        val mantissaRaw = raw and 0x0FFF
        if (mantissaRaw in 0x07FE..0x0802) return Double.NaN // NaN/NRes/+-INF
        val mantissa = if (mantissaRaw >= 0x0800) mantissaRaw - 0x1000 else mantissaRaw
        var exp = (raw shr 12) and 0x0F
        if (exp >= 0x08) exp -= 0x10
        return mantissa * Math.pow(10.0, exp.toDouble())
    }

    /**
     * Czy bajty 5–6 wyglądają na realne ciśnienie średnie (ściśle między rozkurczowym a skurczowym).
     * Na egzemplarzu fw 1.0.14 bywają 0 lub 1 i nie są MAP — wtedy nie zapisuj pola.
     */
    fun isPlausibleMap(sys: Double, dia: Double, map: Double): Boolean =
        map.isFinite() && dia.isFinite() && sys.isFinite() && map > dia && map < sys

    private fun safeDate(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int): LocalDateTime? =
        if (mo !in 1..12 || d !in 1..31 || h !in 0..23 || mi !in 0..59 || s !in 0..59) null
        else runCatching { LocalDateTime.of(y, mo, d, h, mi, s) }.getOrNull()
}

/** Budowanie komend (zapisów). Gdy [aes] != null, payload jest dopełniany 0xFF i szyfrowany. */
object BraunCommands {

    /** 6114AC81: [miesiąc, dzień, rok LE, godz, min, sek, 1 = format 12h / 0 = 24h]. */
    fun setClock(t: LocalDateTime, use12h: Boolean = false, aes: BraunAes? = null): ByteArray {
        val p = byteArrayOf(
            t.monthValue.toByte(), t.dayOfMonth.toByte(),
            (t.year and 0xFF).toByte(), (t.year shr 8).toByte(),
            t.hour.toByte(), t.minute.toByte(), t.second.toByte(),
            if (use12h) 1 else 0,
        )
        return aes?.encryptCommand(p) ?: p
    }

    /** DEFFE5DE: [user, hash 32-bit big-endian]; hash to 24 bity, więc bajt 1 = 0. */
    fun pairing(userIndex: Int, hash24: Long): ByteArray = byteArrayOf(
        userIndex.toByte(),
        ((hash24 shr 24) and 0xFF).toByte(), ((hash24 shr 16) and 0xFF).toByte(),
        ((hash24 shr 8) and 0xFF).toByte(), (hash24 and 0xFF).toByte(),
    ) // aplikacja Brauna nie szyfruje tej komendy

    /** D4A0C8C3: [user, indeks rekordu od 0]. */
    fun readingRequest(userIndex: Int, index: Int, aes: BraunAes? = null): ByteArray {
        val p = byteArrayOf(userIndex.toByte(), index.toByte())
        return aes?.encryptCommand(p) ?: p
    }

    /** 2DF251D7: [user, od=0, liczba]. USUWA rekordy z pamięci urządzenia. */
    fun deleteReadings(userIndex: Int, count: Int, aes: BraunAes? = null): ByteArray {
        val p = byteArrayOf(userIndex.toByte(), 0, count.toByte())
        return aes?.encryptCommand(p) ?: p
    }

    /** Losowy, niezerowy 24-bitowy identyfikator "telefonu" do zapisania w urządzeniu. */
    fun newPairingHash(random: java.security.SecureRandom = java.security.SecureRandom()): Long {
        var h: Long
        do { h = (random.nextInt() and 0xFFFFFF).toLong() } while (h == 0L)
        return h
    }
}

internal fun ByteArray.u8(i: Int) = this[i].toInt() and 0xFF
internal fun ByteArray.u16(i: Int) = u8(i) or (u8(i + 1) shl 8)
private fun be24(b: ByteArray, o: Int): Long = ((b.u8(o).toLong() shl 16) or (b.u8(o + 1).toLong() shl 8) or b.u8(o + 2).toLong())

fun hex(s: String): ByteArray {
    val c = s.replace(" ", "").replace(":", "")
    return ByteArray(c.length / 2) { c.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}

fun ByteArray.toHex(): String = joinToString(" ") { "%02x".format(it) }
