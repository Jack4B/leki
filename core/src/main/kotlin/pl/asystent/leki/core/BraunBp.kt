package pl.asystent.leki.core

import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Ciśnieniomierz Braun ExactFit 5 Connect (BUA6350) przez Bluetooth LE: dekodowanie danych i import do dziennika ciśnienia.
 *
 * Protokół opisano na podstawie zapisów komunikacji z własnym egzemplarzem (oprogramowanie 1.0.14), bez kodu producenta. Rekord pomiaru ma
 * układ charakterystyki Blood Pressure Measurement ze standardu Bluetooth (flagi, SFLOAT, znacznik czasu, tętno, użytkownik, stan), ale jest
 * w usłudze producenta. Aplikacja tylko czyta pamięć urządzenia: nie kasuje jej, nie resetuje urządzenia i nie zmienia jego oprogramowania
 * (zapis wolno wykonać wyłącznie na [WRITABLE]). Nowsze oprogramowanie może szyfrować rekordy; takiego urządzenia nie obsługujemy ([firmwareSupported]).
 * Logika bez Androida; połączenie Bluetooth jest w module `app`.
 */
object BraunBp {
    const val SRC = "braun"
    const val NAME = "BUA6350"
    /** Najwyższa sprawdzona wersja oprogramowania urządzenia (rekordy jawne). */
    const val MAX_FW = "1.0.14"
    /** Limit listy usuniętych pomiarów z urządzenia ([AppState.bpIgnored]); pamięć urządzenia ma 2 × 60 pomiarów. */
    const val MAX_IGNORED = 500

    const val SERVICE_MEASURE = "56484aae-a8eb-4a97-ac19-a8ea6373e05a"
    const val CHAR_CLOCK = "6114ac81-2a71-4acc-ada5-555b63e8c5e1"
    const val CHAR_COUNTS = "25775d68-eb3f-4ee5-961a-5312516cb0ca"
    const val CHAR_REQUEST = "d4a0c8c3-6387-4aca-bfab-21ac412e5be8"
    const val CHAR_RECORD = "991dee0f-75c1-4c7c-93ed-78fef7f8e6db"
    /** Standardowe: wersja oprogramowania (Device Information) i deskryptor włączania powiadomień. */
    const val CHAR_FW = "00002a26-0000-1000-8000-00805f9b34fb"
    const val DESC_CCCD = "00002902-0000-1000-8000-00805f9b34fb"

    /**
     * Jedyne charakterystyki, na które aplikacja może pisać: zegar i żądanie rekordu z pamięci. Wszystko inne (kasowanie pamięci,
     * reset fabryczny, parowanie, aktualizacja oprogramowania) jest poza listą i warstwa Bluetooth odmawia zapisu.
     */
    val WRITABLE: Set<String> = setOf(CHAR_CLOCK, CHAR_REQUEST)
    fun mayWrite(uuid: String): Boolean = uuid.lowercase() in WRITABLE

    // ---------- rekord pomiaru ----------

    /** Pomiar z pamięci urządzenia. [time]: czas według zegara urządzenia (null, gdy rekord go nie ma); [user]: 0 = pamięć A, 1 = pamięć B. */
    data class Reading(val sys: Int, val dia: Int, val pulse: Int?, val time: LocalDateTime?, val user: Int?, val status: Int?) {
        /** Bit 0 pola stanu: urządzenie zasygnalizowało nieregularny rytm serca (symbol na wyświetlaczu). */
        val irregular: Boolean get() = status != null && (status and 1) == 1
    }

    /** Wartość IEEE-11073 SFLOAT (16 bitów: wykładnik 4 bity, mantysa 12 bitów, oba ze znakiem); null dla wartości specjalnych (NaN, NRes, ±INF). */
    fun sfloat(lo: Int, hi: Int): Double? {
        val raw = (lo and 0xFF) or ((hi and 0xFF) shl 8)
        if (raw in setOf(0x07FF, 0x0800, 0x07FE, 0x0802, 0x0801)) return null
        var mantissa = raw and 0x0FFF
        if (mantissa >= 0x0800) mantissa -= 0x1000
        var exponent = raw shr 12
        if (exponent >= 0x8) exponent -= 0x10
        return mantissa * 10.0.pow(exponent)
    }

    private const val KPA_TO_MMHG = 7.50062

    /**
     * Dekoduje rekord pomiaru (19 bajtów przy pełnych flagach). Odrzuca (null) ramkę uciętą, z nieznanymi bitami flag, wartościami specjalnymi
     * albo spoza zakresów dziennika (skurczowe 30–300, rozkurczowe 20–200, jak przy wczytywaniu kopii). Ciśnienie w kPa jest przeliczane na mmHg.
     */
    fun parseRecord(b: ByteArray): Reading? {
        if (b.size < 7) return null
        val flags = b[0].toInt() and 0xFF
        if ((flags and 0xE0) != 0) return null // bity 5–7 zarezerwowane: inna ramka albo dane zaszyfrowane
        val kpa = (flags and 0x01) != 0
        val hasTime = (flags and 0x02) != 0
        val hasPulse = (flags and 0x04) != 0
        val hasUser = (flags and 0x08) != 0
        val hasStatus = (flags and 0x10) != 0
        val need = 7 + (if (hasTime) 7 else 0) + (if (hasPulse) 2 else 0) + (if (hasUser) 1 else 0) + (if (hasStatus) 2 else 0)
        if (b.size < need) return null
        fun u8(i: Int) = b[i].toInt() and 0xFF
        fun mmHg(i: Int): Int? = sfloat(u8(i), u8(i + 1))?.let { v -> (if (kpa) v * KPA_TO_MMHG else v).roundToInt() }
        val sys = mmHg(1) ?: return null
        val dia = mmHg(3) ?: return null
        // bajty 5–6 (ciśnienie średnie) w tym urządzeniu są niewiarygodne: nie używamy ich
        var i = 7
        var time: LocalDateTime? = null
        if (hasTime) {
            val year = u8(i) or (u8(i + 1) shl 8)
            time = if (year == 0 || u8(i + 2) == 0 || u8(i + 3) == 0) null
            else runCatching { LocalDateTime.of(year, u8(i + 2), u8(i + 3), u8(i + 4), u8(i + 5), u8(i + 6)) }.getOrNull()
            i += 7
        }
        var pulse: Int? = null
        if (hasPulse) { pulse = sfloat(u8(i), u8(i + 1))?.roundToInt()?.takeIf { it in 20..300 }; i += 2 }
        var user: Int? = null
        if (hasUser) { user = u8(i); i += 1 }
        val status = if (hasStatus) u8(i) or (u8(i + 1) shl 8) else null
        if (sys !in 30..300 || dia !in 20..200 || sys <= dia) return null
        return Reading(sys, dia, pulse, time, user, status)
    }

    // ---------- zegar, liczniki, żądanie ----------

    /** Zegar urządzenia. [time] null, gdy bajty nie tworzą daty; [looksUnset]: zegar nieustawiony (rok 2000 lub wcześniej po wymianie baterii, albo bit 7 miesiąca). */
    data class Clock(val time: LocalDateTime?, val unsetBit: Boolean) {
        val looksUnset: Boolean get() = unsetBit || time == null || time.year <= 2000
    }

    /** Charakterystyka zegara: [miesiąc (bit 7 = nieustawiony), dzień, rok LE (2 bajty), godzina, minuta, sekunda, flaga]. */
    fun parseClock(b: ByteArray): Clock? {
        if (b.size < 7) return null
        fun u8(i: Int) = b[i].toInt() and 0xFF
        val time = runCatching { LocalDateTime.of(u8(2) or (u8(3) shl 8), u8(0) and 0x7F, u8(1), u8(4), u8(5), u8(6)) }.getOrNull()
        return Clock(time, (u8(0) and 0x80) != 0)
    }

    fun encodeClock(t: LocalDateTime): ByteArray = byteArrayOf(
        t.monthValue.toByte(), t.dayOfMonth.toByte(), (t.year and 0xFF).toByte(), (t.year shr 8).toByte(),
        t.hour.toByte(), t.minute.toByte(), t.second.toByte(), 0,
    )

    /** Liczniki pamięci: liczba użytkowników, pojemność na użytkownika, liczba pomiarów w pamięci A i B. */
    data class Counts(val users: Int, val capacity: Int, val a: Int, val b: Int) {
        fun of(user: Int): Int = (if (user == 0) a else if (user == 1) b else 0).coerceIn(0, capacity.coerceAtLeast(1))
    }

    fun parseCounts(b: ByteArray): Counts? {
        if (b.size < 4) return null
        fun u8(i: Int) = b[i].toInt() and 0xFF
        val c = Counts(u8(0), u8(1), u8(2), u8(3))
        return c.takeIf { it.users in 1..4 && it.capacity in 1..250 && it.a <= it.capacity && it.b <= it.capacity }
    }

    /** Żądanie rekordu [index] (0 = najstarszy) z pamięci użytkownika [user]; odpowiedź przychodzi powiadomieniem na [CHAR_RECORD]. */
    fun request(user: Int, index: Int): ByteArray {
        require(user in 0..1 && index in 0..255)
        return byteArrayOf(user.toByte(), index.toByte())
    }

    /** Czy oprogramowanie urządzenia (np. „1.0.14/A01.003”) jest w sprawdzonej wersji (rekordy jawne). Nieznana lub nowsza wersja: nie. */
    fun firmwareSupported(fw: String?): Boolean {
        val v = fw?.substringBefore('/')?.trim()?.split('.')?.map { it.toIntOrNull() ?: return false } ?: return false
        if (v.isEmpty()) return false
        val max = MAX_FW.split('.').map { it.toInt() }
        for (k in 0 until maxOf(v.size, max.size)) {
            val a = v.getOrElse(k) { 0 }; val m = max.getOrElse(k) { 0 }
            if (a != m) return a < m
        }
        return true
    }

    /** Krótki, stały identyfikator urządzenia do kluczy pomiarów (skrót adresu; sam adres nie trafia do kopii zapasowej). */
    fun deviceKey(address: String): String =
        MessageDigest.getInstance("SHA-256").digest(address.uppercase().toByteArray()).take(4).joinToString("") { "%02x".format(it) }

    // ---------- import do dziennika ----------

    /** Wynik importu: [added] nowe pomiary, [duplicates] już w dzienniku (także usunięte przez osobę), [rejected] bez wiarygodnego czasu. */
    data class ImportResult(val state: AppState, val added: List<Bp>, val duplicates: Int, val rejected: Int, val corrected: Boolean)

    /** Klucz pomiaru niezależny od edycji wpisu: urządzenie, pamięć, czas z urządzenia i wartości. */
    fun originKey(device: String, r: Reading): String =
        listOf(device, r.user ?: 0, r.time?.truncatedTo(ChronoUnit.SECONDS) ?: "", r.sys, r.dia, r.pulse ?: "").joinToString("|")

    /**
     * Dodaje pomiary z pamięci urządzenia do dziennika. Pomija: pomiary już zaimportowane (ten sam [originKey]), usunięte wcześniej przez osobę
     * ([AppState.bpIgnored]) oraz zgodne z wpisem ręcznym (te same wartości, czas ±2 min). Gdy zegar urządzenia był nieustawiony
     * ([deviceClock] z [Clock.looksUnset]), czasy rekordów przesuwa o różnicę między zegarem telefonu ([now]) a urządzenia. Rekordy bez
     * czasu, z czasem sprzed 2015 r. albo z przyszłości (ponad 5 min) są odrzucane. Pora (rano/wieczór/inne) jak w formularzu.
     */
    fun import(s: AppState, readings: List<Reading>, device: String, deviceClock: Clock?, now: LocalDateTime, newId: () -> String): ImportResult {
        val shiftSec = if (deviceClock != null && deviceClock.looksUnset && deviceClock.time != null) ChronoUnit.SECONDS.between(deviceClock.time, now) else null
        val known = s.bp.mapNotNull { it.origin.takeIf { o -> o.isNotEmpty() } }.toHashSet() + s.bpIgnored
        val added = ArrayList<Bp>()
        var dup = 0; var rej = 0
        for (r in readings) {
            val key = originKey(device, r)
            if (key in known || added.any { it.origin == key }) { dup++; continue }
            val raw = r.time
            if (raw == null) { rej++; continue }
            val t = if (shiftSec != null) raw.plusSeconds(shiftSec) else raw
            if (t.year < 2015 || t.isAfter(now.plusMinutes(5))) { rej++; continue }
            val manual = s.bp.any { b ->
                b.origin.isEmpty() && b.sys == r.sys && b.dia == r.dia &&
                    abs(ChronoUnit.MINUTES.between(LocalDateTime.of(b.date, b.time), t)) <= 2
            }
            if (manual) { dup++; continue }
            val ctx = if (t.hour < 11) "rano" else if (t.hour >= 17) "wieczór" else "inne"
            added.add(Bp(newId(), t.toLocalDate(), t.toLocalTime().withSecond(0).withNano(0), r.sys, r.dia, r.pulse, ctx, "", SRC, key, r.status))
        }
        return ImportResult(if (added.isEmpty()) s else s.copy(bp = s.bp + added), added, dup, rej, shiftSec != null)
    }
}

/** Czy urządzenie zasygnalizowało przy tym pomiarze nieregularny rytm serca (tylko pomiary z ciśnieniomierza Braun). */
val Bp.deviceIrregular: Boolean get() = src == BraunBp.SRC && devStatus != null && (devStatus and 1) == 1

/** Adnotacja do raportów: komunikat urządzenia, nie rozpoznanie. Pusta, gdy nie dotyczy. */
fun Bp.deviceNote(): String = if (deviceIrregular) "urządzenie zasygnalizowało nieregularny rytm serca" else ""
