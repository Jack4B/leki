package pl.asystent.leki.core

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

enum class BpDupKind { NONE, ORIGIN_KEY, MANUAL_MATCH }

/** Pojedynczy rekord przygotowany do podglądu lub importu z ciśnieniomierza. */
data class BpImportItem(
    val measurement: BpMeasurement,
    val bp: Bp?,
    val duplicate: BpDupKind,
    val invalidReason: String? = null,
)

/** Wynik hurtowego importu pomiarów z urządzenia do [AppState]. */
data class BpImportResult(
    val state: AppState,
    val added: List<Bp>,
    val skippedOriginKey: Int,
    val skippedManualDup: Int,
    val invalid: Int,
) {
    val skippedTotal: Int get() = skippedOriginKey + skippedManualDup
}

/**
 * Mapowanie pomiarów [BpMeasurement] (Braun BUA6350) na wpisy dziennika [Bp],
 * korekta nieustawionego zegara, budowa stałego [Bp.originKey] i deduplikacja.
 */
object BpImport {
    const val KPA_TO_MMHG = 7.5006157584566
    const val CLOCK_DRIFT_WARN_MIN = 10L
    const val MANUAL_DUP_WINDOW_MIN = 2L
    const val IRREGULAR_HEARTBEAT_LABEL = "wykryto nieregularny rytm serca (sygnalizacja urządzenia, nie diagnoza)"

    /** Pora pomiaru wyznaczona z godziny — spójna z formularzem ręcznym w BpScreen. */
    fun ctxForTime(time: LocalTime): String = when {
        time.hour < 11 -> "rano"
        time.hour >= 17 -> "wieczór"
        else -> "inne"
    }

    /** Bezwzględna różnica między zegarem urządzenia a telefonem w pełnych minutach, lub null gdy brak czasu. */
    fun clockDriftMinutes(deviceClock: DeviceClock?, phoneNow: LocalDateTime): Long? {
        val t = deviceClock?.time ?: return null
        return Duration.between(t, phoneNow).abs().toMinutes()
    }

    /** Czy zegar urządzenia wymaga ostrzeżenia/ustawienia (fabryczny/nieustawiony albo rozbieżność > 10 min). */
    fun isClockDriftWarning(deviceClock: DeviceClock?, phoneNow: LocalDateTime): Boolean {
        if (deviceClock == null) return false
        if (deviceClock.looksUnset) return true
        val drift = clockDriftMinutes(deviceClock, phoneNow) ?: return true
        return drift > CLOCK_DRIFT_WARN_MIN
    }

    /**
     * Wyznacza czas pomiaru w lokalnym czasie telefonu.
     * Gdy zegar urządzenia był nieustawiony (bit 7 miesiąca lub rok ≤ 2000), przelicza względem bieżącego zegara urządzenia:
     * `czas = teraz_telefon − (zegar_urządzenia − czas_rekordu)`.
     */
    fun resolveMeasurementTime(
        m: BpMeasurement,
        deviceClock: DeviceClock?,
        phoneNow: LocalDateTime,
    ): Pair<LocalDateTime, Boolean> {
        val rawTime = m.deviceTime ?: return phoneNow to true
        val unset = m.clockNotSet || rawTime.year <= 2000
        if (!unset) return rawTime to false

        // Korekta względna ma sens wyłącznie, gdy zegar urządzenia nadal jest w tej samej nieustawionej epoce.
        val devNow = deviceClock?.takeIf { it.looksUnset }?.time ?: return phoneNow to true
        val elapsed = Duration.between(rawTime, devNow)
        val corrected = when {
            elapsed.isNegative && elapsed.abs().toSeconds() <= 60 -> phoneNow
            elapsed.isNegative || elapsed.toDays() > 365 -> phoneNow
            else -> phoneNow.minus(elapsed)
        }
        return corrected to true
    }

    /**
     * Stały klucz pochodzenia pomiaru: `deviceId|deviceUser|dateTime(s)|sys|dia|pulse`.
     * Bazuje na surowym znaczniku czasu z rekordu urządzenia (a przy braku daty na surowych bajtach),
     * dzięki czemu pozostaje niezmienny po ustawieniu zegara urządzenia oraz po ręcznej edycji wpisu w dzienniku.
     */
    fun buildOriginKey(
        deviceId: String,
        deviceUser: Int?,
        rawTime: LocalDateTime?,
        sys: Int,
        dia: Int,
        pulse: Int?,
        rawHexFallback: String = "",
    ): String {
        val ts = rawTime?.withNano(0)?.toString() ?: if (rawHexFallback.isNotEmpty()) "unset:$rawHexFallback" else ""
        return "$deviceId|${deviceUser ?: ""}|$ts|$sys|$dia|${pulse ?: ""}"
    }

    /** Ile kolejnych już zapisanych pomiarów (czytanych od najnowszego) kończy szybkie pobieranie przyrostowe. */
    const val INCREMENTAL_STOP_AFTER_KNOWN = 3

    /**
     * Czy rekord [m] z [deviceId] jest już w [knownOriginKeys] z pewnym czasem urządzenia,
     * więc może przybliżyć wczesne zakończenie szybkiej synchronizacji (czytanej od najnowszego).
     * Gdy zegar urządzenia był nieustawiony ([deviceClock]?.looksUnset == true lub [m].clockNotSet),
     * zwraca false — wtedy pobierana jest cała pamięć, bo czasy rekordów są względne.
     */
    fun isKnownForIncrementalStop(
        m: BpMeasurement,
        deviceId: String,
        phoneNow: LocalDateTime,
        deviceClock: DeviceClock?,
        knownOriginKeys: Set<String>,
    ): Boolean {
        if (knownOriginKeys.isEmpty() || m.clockNotSet || deviceClock?.looksUnset == true) return false
        val rawTime = m.deviceTime ?: return false
        if (rawTime.year <= 2000) return false
        val key = toBp(m, deviceId, phoneNow, "", deviceClock)?.originKey.orEmpty()
        return key.isNotEmpty() && key in knownOriginKeys
    }

    /** Konwertuje surowy pomiar z urządzenia na wpis [Bp] lub zwraca null, gdy wartości są poza zakresem. */
    fun toBp(
        m: BpMeasurement,
        deviceId: String,
        phoneNow: LocalDateTime,
        zoneId: String = "",
        deviceClock: DeviceClock? = null,
        id: String = newId(),
    ): Bp? = validateAndConvert(m, deviceId, phoneNow, zoneId, deviceClock, id).first

    private fun validateAndConvert(
        m: BpMeasurement,
        deviceId: String,
        phoneNow: LocalDateTime,
        zoneId: String,
        deviceClock: DeviceClock?,
        id: String,
    ): Pair<Bp?, String?> {
        val scale = if (m.unit == PressureUnit.KPA) KPA_TO_MMHG else 1.0
        val sysD = m.systolic * scale
        val diaD = m.diastolic * scale
        val mapD = m.meanArterial * scale
        if (!sysD.isFinite() || !diaD.isFinite()) return null to "Nieprawidłowa wartość ciśnienia (NaN)."

        val sysL = Math.round(sysD)
        val diaL = Math.round(diaD)
        if (sysL !in 30L..300L || diaL !in 20L..200L) return null to "Wartości poza zakresem (SYS 30–300, DIA 20–200)."
        val sys = sysL.toInt()
        val dia = diaL.toInt()
        if (sys <= dia) return null to "Skurczowe musi być większe od rozkurczowego."

        val pulse: Int? = when (val p = m.pulse) {
            null -> null
            else -> if (!p.isFinite() || p == 0.0) null else {
                val piL = Math.round(p)
                if (piL !in 20L..300L) return null to "Tętno poza zakresem (20–300)."
                piL.toInt()
            }
        }

        // Bajty 5–6 zapisujemy jako MAP wyłącznie gdy są wiarygodne (ściśle między DIA a SYS).
        val plausibleMap = mapD
            .takeIf { BpMeasurementParser.isPlausibleMap(sysD, diaD, it) }
            ?.let { Math.round(it) }
            ?.takeIf { it > dia && it < sys }
            ?.toInt()

        val (resolvedDt, wasUnset) = resolveMeasurementTime(m, deviceClock, phoneNow)
        val entryTime = resolvedDt.toLocalTime().withSecond(0).withNano(0)
        val rawHex = m.raw.toHex()
        val originKey = buildOriginKey(
            deviceId = deviceId,
            deviceUser = m.userIndex?.takeIf { it in 0..1 },
            rawTime = m.deviceTime,
            sys = sys,
            dia = dia,
            pulse = pulse,
            rawHexFallback = rawHex,
        )

        val bp = Bp(
            id = id,
            date = resolvedDt.toLocalDate(),
            time = entryTime,
            sys = sys,
            dia = dia,
            pulse = pulse,
            ctx = ctxForTime(entryTime),
            note = "",
            source = "braun",
            map = plausibleMap,
            unit = "mmHg",
            deviceId = deviceId,
            deviceUser = m.userIndex?.takeIf { it in 0..1 },
            statusRaw = m.statusRaw,
            clockNotSet = wasUnset,
            zoneId = zoneId,
            rawHex = m.raw.toHex(),
            originKey = originKey,
        )
        return bp to null
    }

    /** Heurystyka duplikatu ręcznego: te same wartości SYS/DIA/(puls) w oknie ±2 min dla wpisu bez originKey. */
    fun isManualDuplicate(candidate: Bp, existing: Bp): Boolean {
        if (existing.originKey.isNotEmpty()) return false
        if (existing.sys != candidate.sys || existing.dia != candidate.dia) return false
        if (existing.pulse != null && candidate.pulse != null && existing.pulse != candidate.pulse) return false
        val dtA = LocalDateTime.of(candidate.date, candidate.time)
        val dtB = LocalDateTime.of(existing.date, existing.time)
        return Duration.between(dtA, dtB).abs() <= Duration.ofMinutes(MANUAL_DUP_WINDOW_MIN)
    }

    /** Przygotowuje listę rekordów do podglądu lub bezpośredniego importu z oznaczeniem duplikatów i błędów. */
    fun prepare(
        existingBp: List<Bp>,
        measurements: List<BpMeasurement>,
        deviceId: String,
        phoneNow: LocalDateTime,
        zoneId: String = "",
        deviceClock: DeviceClock? = null,
    ): List<BpImportItem> {
        val knownOriginKeys = existingBp.mapNotNull { it.originKey.takeIf(String::isNotEmpty) }.toMutableSet()
        return measurements.map { m ->
            val (bp, err) = validateAndConvert(m, deviceId, phoneNow, zoneId, deviceClock, newId())
            if (bp == null) {
                BpImportItem(m, null, BpDupKind.NONE, err)
            } else if (bp.originKey in knownOriginKeys) {
                BpImportItem(m, bp, BpDupKind.ORIGIN_KEY)
            } else {
                knownOriginKeys.add(bp.originKey)
                val dup = if (existingBp.any { isManualDuplicate(bp, it) }) BpDupKind.MANUAL_MATCH else BpDupKind.NONE
                BpImportItem(bp = bp, measurement = m, duplicate = dup)
            }
        }
    }

    /**
     * Ocenia, czy wśród pobranych pomiarów z ostatnich 24 h jest wynik wymagający powiadomienia bezpieczeństwa
     * (≥ 180/110 albo < 90/50). Priorytet ma wynik bardzo wysoki.
     */
    fun safetyAlertForSync(bps: List<Bp>, phoneNow: LocalDateTime): BpSyncAlertKind {
        val cutoff = phoneNow.minusHours(24)
        val recent = bps.filter { !LocalDateTime.of(it.date, it.time).isBefore(cutoff) }
        return when {
            recent.any { bpVeryHigh(it) } -> BpSyncAlertKind.VERY_HIGH
            recent.any { bpVeryLow(it) } -> BpSyncAlertKind.VERY_LOW
            else -> BpSyncAlertKind.NONE
        }
    }
}

enum class BpSyncAlertKind { NONE, VERY_HIGH, VERY_LOW }

