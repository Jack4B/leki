package pl.asystent.leki.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import pl.asystent.leki.core.HeartRate
import pl.asystent.leki.core.HrDay
import pl.asystent.leki.core.VitalDay
import pl.asystent.leki.core.VitalKind
import pl.asystent.leki.core.Vitals
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Odczyt tętna z Health Connect (tylko odczyt, lokalnie na telefonie). Dane zapisują tam aplikacje zegarków (np. OHealth dla OnePlus Watch,
 * Garmin Connect); z odczytów powstają dzienne podsumowania ([HeartRate.Accumulator]), surowe próbki nie są przechowywane.
 */
object HealthHr {
    private const val PROVIDER = "com.google.android.apps.healthdata"
    val READ_HR: String = HealthPermission.getReadPermission(HeartRateRecord::class)
    val READ_RESTING: String = HealthPermission.getReadPermission(RestingHeartRateRecord::class)
    val READ_SPO2: String = HealthPermission.getReadPermission(OxygenSaturationRecord::class)
    val READ_HRV: String = HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class)
    val READ_RESP: String = HealthPermission.getReadPermission(RespiratoryRateRecord::class)
    /** Bez zgody na historię Health Connect udostępnia dane z 30 dni przed pierwszą zgodą; z nią pobieramy do roku wstecz. */
    const val DAYS_DEFAULT = 30
    const val DAYS_HISTORY = 365

    enum class Availability { Available, NeedsInstall, Unavailable }

    fun availability(ctx: Context): Availability = when (HealthConnectClient.getSdkStatus(ctx)) {
        HealthConnectClient.SDK_AVAILABLE -> Availability.Available
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Availability.NeedsInstall
        else -> Availability.Unavailable
    }

    fun client(ctx: Context): HealthConnectClient = HealthConnectClient.getOrCreate(ctx)

    /** Uprawnienia, o które prosimy: tętno, tętno spoczynkowe i (gdy telefon to obsługuje) historia starsza niż 30 dni. */
    fun permissionsToRequest(client: HealthConnectClient): Set<String> {
        val history = runCatching {
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)
        return setOf(READ_HR, READ_RESTING, READ_SPO2, READ_HRV, READ_RESP) + (if (history) setOf(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY) else emptySet())
    }

    suspend fun granted(client: HealthConnectClient): Set<String> = client.permissionController.getGrantedPermissions()

    /** Ile dni wstecz pobrać przy pierwszym odczycie (zależnie od zgody na historię). */
    fun maxDays(granted: Set<String>): Int = if (HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted) DAYS_HISTORY else DAYS_DEFAULT

    /** Odczytuje tętno od początku dnia [from] do teraz i zwraca dzienne podsumowania (dzień i aplikacja źródłowa). */
    suspend fun read(client: HealthConnectClient, from: LocalDate, granted: Set<String>, zone: ZoneId = ZoneId.systemDefault()): List<HrDay> {
        val range = TimeRangeFilter.between(from.atStartOfDay(zone).toInstant(), Instant.now())
        val acc = HeartRate.Accumulator()
        var token: String? = null
        var pages = 0
        do {
            val resp = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range, pageSize = 1000, pageToken = token))
            resp.records.forEach { r ->
                val src = r.metadata.dataOrigin.packageName
                r.samples.forEach { smp -> acc.add(LocalDateTime.ofInstant(smp.time, zone), smp.beatsPerMinute.toInt(), src) }
            }
            token = resp.pageToken
            pages++
        } while (!token.isNullOrEmpty() && pages < 500)
        if (READ_RESTING in granted) {
            token = null; pages = 0
            do {
                val resp = client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, range, pageSize = 1000, pageToken = token))
                resp.records.forEach { r -> acc.addResting(LocalDateTime.ofInstant(r.time, zone), r.beatsPerMinute.toInt(), r.metadata.dataOrigin.packageName) }
                token = resp.pageToken
                pages++
            } while (!token.isNullOrEmpty() && pages < 100)
        }
        return acc.days()
    }

    /** Czytanie wszystkich stron rekordów danego typu z zakresu (limit stron chroni przed zapętleniem). */
    private suspend fun <T : Record> readAll(client: HealthConnectClient, type: kotlin.reflect.KClass<T>, range: TimeRangeFilter, maxPages: Int, each: (T) -> Unit) {
        var token: String? = null
        var pages = 0
        do {
            val resp = client.readRecords(ReadRecordsRequest(type, range, pageSize = 1000, pageToken = token))
            resp.records.forEach(each)
            token = resp.pageToken
            pages++
        } while (!token.isNullOrEmpty() && pages < maxPages)
    }

    /**
     * Saturacja, HRV (RMSSD) i częstość oddechu od początku dnia [from], tylko te, na które jest zgoda; dzienne podsumowania. Informacji o bezdechu
     * Health Connect nie udostępnia (nie ma takiego typu danych), więc zostaje ona w aplikacji zegarka.
     */
    suspend fun readVitals(client: HealthConnectClient, from: LocalDate, granted: Set<String>, zone: ZoneId = ZoneId.systemDefault()): List<VitalDay> {
        val range = TimeRangeFilter.between(from.atStartOfDay(zone).toInstant(), Instant.now())
        val acc = Vitals.Accumulator()
        fun t(i: Instant) = LocalDateTime.ofInstant(i, zone)
        if (READ_SPO2 in granted) readAll(client, OxygenSaturationRecord::class, range, 200) { r -> acc.add(VitalKind.Spo2, t(r.time), r.percentage.value, r.metadata.dataOrigin.packageName) }
        if (READ_HRV in granted) readAll(client, HeartRateVariabilityRmssdRecord::class, range, 200) { r -> acc.add(VitalKind.Hrv, t(r.time), r.heartRateVariabilityMillis, r.metadata.dataOrigin.packageName) }
        if (READ_RESP in granted) readAll(client, RespiratoryRateRecord::class, range, 200) { r -> acc.add(VitalKind.Resp, t(r.time), r.rate, r.metadata.dataOrigin.packageName) }
        return acc.days()
    }

    /**
     * Surowe odczyty tętna z okresu [from]..[to] (czas lokalny), do wykresu doby. Odczytywane na żywo i nie zapisywane w danych osoby.
     * [maxSamples] chroni pamięć przy bardzo gęstych danych.
     */
    suspend fun readSamples(client: HealthConnectClient, from: LocalDateTime, to: LocalDateTime, zone: ZoneId = ZoneId.systemDefault(), maxSamples: Int = 200_000): List<pl.asystent.leki.core.HrSample> {
        val range = TimeRangeFilter.between(from.atZone(zone).toInstant(), to.atZone(zone).toInstant())
        val out = ArrayList<pl.asystent.leki.core.HrSample>()
        readAll(client, HeartRateRecord::class, range, 300) { r ->
            val src = r.metadata.dataOrigin.packageName
            r.samples.forEach { smp -> if (out.size < maxSamples) out.add(pl.asystent.leki.core.HrSample(LocalDateTime.ofInstant(smp.time, zone), smp.beatsPerMinute.toInt(), src)) }
        }
        return out
    }

    /**
     * Najnowszy odczyt tętna w Health Connect z ostatnich [WatchTimeline.LATEST_DAYS] dni (czas i aplikacja źródłowa), z pominięciem źródeł [ignored];
     * null, gdy nie ma żadnego. Pokazuje, czy aplikacja zegarka przekazała już nowe dane (robi to partiami, z opóźnieniem).
     */
    suspend fun latestSample(client: HealthConnectClient, ignored: Collection<String>, zone: ZoneId = ZoneId.systemDefault()): Pair<LocalDateTime, String>? {
        val now = Instant.now()
        val range = TimeRangeFilter.between(now.minus(java.time.Duration.ofDays(pl.asystent.leki.core.WatchTimeline.LATEST_DAYS.toLong())), now)
        // jedna strona od najnowszych rekordów (bez stronicowania: kolejność i token strony nie zawsze idą w parze); rekord obejmuje zwykle
        // od kilku minut do godziny odczytów, więc 200 najnowszych wystarcza
        val resp = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range, ascendingOrder = false, pageSize = 200))
        val best = resp.records.filter { it.metadata.dataOrigin.packageName !in ignored }
            .flatMap { r -> r.samples.map { it.time to r.metadata.dataOrigin.packageName } }
            .maxByOrNull { it.first } ?: return null
        return LocalDateTime.ofInstant(best.first, zone) to best.second
    }

    /** Otwiera Health Connect (uprawnienia i źródła danych); false, gdy się nie da. */
    fun openSettings(ctx: Context): Boolean =
        runCatching { ctx.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)

    /** Otwiera sklep z Health Connect (instalacja lub aktualizacja na Androidzie 13 i starszym). */
    fun openInstall(ctx: Context): Boolean = runCatching {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding"))
                .setPackage("com.android.vending").putExtra("overlay", true).putExtra("callerId", ctx.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        ); true
    }.getOrDefault(false)
}
