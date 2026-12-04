package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BpImportTest {

    private val syncNow = LocalDateTime.of(2030, 1, 15, 10, 0, 0)
    private val deviceId = "AA:BB:CC:DD:EE:FF"

    private fun sampleRec0() = BpMeasurementParser.parseMeasurement(
        parseHex("1e 96 00 5f 00 01 00 ee 07 01 0f 08 0a 00 46 00 00 01 00"), // 150/95, MAP=1 (nieplausybilne), 2030-01-15 08:10, puls 70, user A, status 1
    )

    private fun sampleRec1() = BpMeasurementParser.parseMeasurement(
        parseHex("1e 8a 00 58 00 00 00 ee 07 01 0f 08 0c 00 47 00 00 00 00"), // 138/88, MAP=0 (nieplausybilne), 2030-01-15 08:12, puls 71, user A, status 0
    )

    @Test fun `konwersja rekordu mmHg odrzuca nieplausybilne MAP i zachowuje statusRaw oraz rytm`() {
        val bp = BpImport.toBp(sampleRec0(), deviceId, syncNow, zoneId = "Europe/Warsaw", id = "bp1")!!
        assertEquals("bp1", bp.id)
        assertEquals(LocalDate.of(2030, 1, 15), bp.date)
        assertEquals(LocalTime.of(8, 10), bp.time)
        assertEquals(150, bp.sys)
        assertEquals(95, bp.dia)
        assertEquals(70, bp.pulse)
        assertEquals("rano", bp.ctx)
        assertEquals("braun", bp.source)
        assertNull(bp.map) // bajty 5-6 = 1 nie są wiarygodnym MAP
        assertEquals("mmHg", bp.unit)
        assertEquals(deviceId, bp.deviceId)
        assertEquals(0, bp.deviceUser)
        assertEquals(0x0001, bp.statusRaw)
        assertTrue(bp.irregularHeartbeat)
        assertFalse(bp.clockNotSet)
        assertEquals("Europe/Warsaw", bp.zoneId)
        assertTrue(bp.rawHex.isNotEmpty())
        assertEquals("$deviceId|0|2030-01-15T08:10|150|95|70", bp.originKey)
    }

    @Test fun `wiarygodne MAP z publicznego zrzutu jest zapisywane`() {
        val m = BpMeasurementParser.parseMeasurement(parseHex("1e 7400 4900 5a00 ea07 0a 0b 0f 0f 00 5b00 00 0100"))
        val bp = BpImport.toBp(m, deviceId, syncNow)!!
        assertEquals(116, bp.sys)
        assertEquals(73, bp.dia)
        assertEquals(90, bp.map)
        assertEquals("inne", bp.ctx) // 15:15 -> inne
    }

    @Test fun `przeliczenie kPa na mmHg i przypisanie pory wieczor`() {
        // 16.0 kPa -> 120 mmHg, 11.0 kPa -> 83 mmHg, 13.0 kPa -> 98 mmHg (wiarygodne MAP), 19:30 -> wieczór
        val m = BpMeasurement(
            systolic = 16.0, diastolic = 11.0, meanArterial = 13.0,
            unit = PressureUnit.KPA, pulse = 68.0,
            deviceTime = LocalDateTime.of(2030, 1, 15, 19, 30, 0),
            clockNotSet = false, userIndex = 1, statusRaw = 0,
            raw = parseHex("1f 1000 0b00 0d00 ee07 01 0f 13 1e 00 4400 01 0000"),
        )
        val bp = BpImport.toBp(m, deviceId, syncNow)!!
        assertEquals(120, bp.sys)
        assertEquals(83, bp.dia)
        assertEquals(98, bp.map)
        assertEquals("mmHg", bp.unit)
        assertEquals("wieczór", bp.ctx)
        assertEquals(1, bp.deviceUser)
    }

    @Test fun `walidacja odrzuca NaN oraz wartosci poza zakresem`() {
        val base = sampleRec1()
        assertNull(BpImport.toBp(base.copy(systolic = Double.NaN), deviceId, syncNow))
        assertNull(BpImport.toBp(base.copy(systolic = 25.0), deviceId, syncNow))
        assertNull(BpImport.toBp(base.copy(systolic = 320.0), deviceId, syncNow))
        assertNull(BpImport.toBp(base.copy(diastolic = 15.0), deviceId, syncNow))
        assertNull(BpImport.toBp(base.copy(systolic = 90.0, diastolic = 95.0), deviceId, syncNow)) // sys <= dia
        assertNull(BpImport.toBp(base.copy(pulse = 10.0), deviceId, syncNow))
        assertNull(BpImport.toBp(base.copy(pulse = 350.0), deviceId, syncNow))
        // brak pulsu (null) jest poprawny
        assertNotNull(BpImport.toBp(base.copy(pulse = null), deviceId, syncNow))
    }

    @Test fun `korekta czasu przy fabrycznym zegarze (looksUnset) i detekcja rozbieznosci`() {
        // Zegar fabryczny urządzenia wskazuje 2000-01-01 01:48:00, pomiar był 15 minut wcześniej (01:33:00).
        val clock = DeviceClock(LocalDateTime.of(2000, 1, 1, 1, 48, 0), clockNotSet = false)
        assertTrue(clock.looksUnset)
        assertTrue(BpImport.isClockDriftWarning(clock, syncNow))

        val m = sampleRec0().copy(deviceTime = LocalDateTime.of(2000, 1, 1, 1, 33, 0))
        val bp = BpImport.toBp(m, deviceId, syncNow, deviceClock = clock)!!
        assertEquals(LocalDate.of(2030, 1, 15), bp.date)
        assertEquals(LocalTime.of(9, 45), bp.time) // 10:00 - 15 min
        assertTrue(bp.clockNotSet)
        // originKey nadal bazuje na surowym czasie rekordu (stabilny po ponownym ustawieniu zegara)
        assertEquals("$deviceId|0|2000-01-01T01:33|150|95|70", bp.originKey)
    }

    @Test fun `rozbieznosc zegara powyzej 10 minut daje ostrzezenie, do 10 minut nie`() {
        val okClock = DeviceClock(syncNow.minusMinutes(10), clockNotSet = false)
        assertFalse(BpImport.isClockDriftWarning(okClock, syncNow))
        assertEquals(10L, BpImport.clockDriftMinutes(okClock, syncNow))

        val driftedClock = DeviceClock(syncNow.minusMinutes(11), clockNotSet = false)
        assertTrue(BpImport.isClockDriftWarning(driftedClock, syncNow))
        assertEquals(11L, BpImport.clockDriftMinutes(driftedClock, syncNow))
    }

    @Test fun `drugi import tych samych rekordow dodaje 0 wpisow`() {
        val s0 = AppState(created = LocalDate.of(2030, 1, 1))
        val r1 = s0.importDeviceBp(listOf(sampleRec0(), sampleRec1()), deviceId, syncNow, zoneId = "Europe/Warsaw")
        assertEquals(2, r1.added.size)
        assertEquals(0, r1.skippedOriginKey)
        assertEquals(2, r1.state.bp.size)

        val r2 = r1.state.importDeviceBp(listOf(sampleRec0(), sampleRec1()), deviceId, syncNow.plusMinutes(5), zoneId = "Europe/Warsaw")
        assertEquals(0, r2.added.size)
        assertEquals(2, r2.skippedOriginKey)
        assertEquals(2, r2.state.bp.size)
    }

    @Test fun `reczna edycja pomiaru z urzadzenia zachowuje originKey i blokuje duplikat przy kolejnej synchronizacji`() {
        val s0 = AppState(created = LocalDate.of(2030, 1, 1))
        val r1 = s0.importDeviceBp(listOf(sampleRec0()), deviceId, syncNow)
        val saved = r1.added.single()
        val originalKey = saved.originKey

        // Symulacja formularza edycji (konstruktor tylko z polami edytowalnymi, jak w BpScreen)
        val edited = Bp(saved.id, saved.date, saved.time, 145, 92, 70, saved.ctx, "po odpoczynku")
        val sEdited = r1.state.saveBp(edited)
        val stored = sEdited.bp.single()
        assertEquals(145, stored.sys)
        assertEquals("po odpoczynku", stored.note)
        assertEquals(originalKey, stored.originKey)
        assertEquals("braun", stored.source)
        assertEquals(0x0001, stored.statusRaw)

        // Ponowna synchronizacja nie wskrzesza 150/95 ani nie dubluje wpisu
        val r2 = sEdited.importDeviceBp(listOf(sampleRec0()), deviceId, syncNow.plusMinutes(10))
        assertEquals(0, r2.added.size)
        assertEquals(1, r2.skippedOriginKey)
        assertEquals(1, r2.state.bp.size)
        assertEquals(145, r2.state.bp.single().sys)
    }

    @Test fun `heurystyka duplikatu recznego w oknie plus minus 2 minuty`() {
        val manual = Bp("m1", LocalDate.of(2030, 1, 15), LocalTime.of(8, 12), 150, 95, 70, "rano") // +2 min od 08:10
        val s0 = AppState(created = LocalDate.of(2030, 1, 1), bp = listOf(manual))

        val preview = BpImport.prepare(s0.bp, listOf(sampleRec0(), sampleRec1()), deviceId, syncNow)
        assertEquals(BpDupKind.MANUAL_MATCH, preview[0].duplicate) // 150/95/70 @ 08:10 vs ręczny 08:12
        assertEquals(BpDupKind.NONE, preview[1].duplicate)         // 138/88/71 @ 08:12 nie pasuje wartościami

        val r = s0.importDeviceBp(listOf(sampleRec0(), sampleRec1()), deviceId, syncNow)
        assertEquals(1, r.added.size)
        assertEquals(1, r.skippedManualDup)
        assertEquals(2, r.state.bp.size)

        // Poza oknem (3 min różnicy) nie jest duplikatem ręcznym
        val manualFar = Bp("m2", LocalDate.of(2030, 1, 15), LocalTime.of(8, 13), 150, 95, 70, "rano")
        val sFar = AppState(created = LocalDate.of(2030, 1, 1), bp = listOf(manualFar))
        val previewFar = BpImport.prepare(sFar.bp, listOf(sampleRec0()), deviceId, syncNow)
        assertEquals(BpDupKind.NONE, previewFar[0].duplicate)
    }

    @Test fun `duplikat w ramach jednej paczki (np live plus historia) jest dodawany tylko raz`() {
        val s0 = AppState(created = LocalDate.of(2030, 1, 1))
        val r = s0.importDeviceBp(listOf(sampleRec0(), sampleRec0()), deviceId, syncNow)
        assertEquals(1, r.added.size)
        assertEquals(1, r.skippedOriginKey)
        assertEquals(1, r.state.bp.size)
    }

    @Test fun `reset zegara urzadzenia do roku 2000 nie psuje starych rekordow z poprawna data`() {
        val validOld = sampleRec0() // 2030-01-15 08:10, clockNotSet=false
        val resetClock = DeviceClock(LocalDateTime.of(2000, 1, 1, 0, 5, 0), clockNotSet = false)
        val bp = BpImport.toBp(validOld, deviceId, syncNow, deviceClock = resetClock)!!
        assertEquals(LocalDate.of(2030, 1, 15), bp.date)
        assertEquals(LocalTime.of(8, 10), bp.time)
        assertFalse(bp.clockNotSet)
    }

    @Test fun `rekord bez daty ma stabilny originKey miedzy kolejnymi synchronizacjami`() {
        val noDatePkt = parseHex("14 8c 00 5a 00 00 00 44 00 00 00 00") // flags=0x14 (pulse+status bez timestamp)
        val noDateMeas = BpMeasurement(
            systolic = 140.0,
            diastolic = 90.0,
            meanArterial = 0.0,
            unit = PressureUnit.MMHG,
            pulse = 72.0,
            deviceTime = null,
            clockNotSet = true,
            userIndex = 0,
            statusRaw = 0,
            raw = noDatePkt,
        )
        val first = AppState(created = LocalDate.of(2030, 1, 1))
            .importDeviceBp(listOf(noDateMeas), deviceId, syncNow)
        assertEquals(1, first.added.size)

        // Kolejna synchronizacja 2 godziny później nie tworzy duplikatu
        val second = first.state.importDeviceBp(listOf(noDateMeas), deviceId, syncNow.plusHours(2))
        assertEquals(0, second.added.size)
        assertEquals(1, second.skippedOriginKey)
    }

    @Test fun `szybka synchronizacja przyrostowa rozpoznaje znany rekord i nie zatrzymuje sie przy nieustawionym zegarze`() {
        val rec0 = sampleRec0()
        val rec1 = sampleRec1()
        val first = AppState(created = LocalDate.of(2030, 1, 1)).importDeviceBp(listOf(rec0), deviceId, syncNow)
        val known = first.state.bp.map { it.originKey }.toSet()
        val validClock = DeviceClock(syncNow, clockNotSet = false)
        val unsetClock = DeviceClock(LocalDateTime.of(2000, 1, 1, 1, 0, 0), clockNotSet = true)

        assertTrue(BpImport.isKnownForIncrementalStop(rec0, deviceId, syncNow, validClock, known))
        assertFalse(BpImport.isKnownForIncrementalStop(rec1, deviceId, syncNow, validClock, known))
        assertFalse(BpImport.isKnownForIncrementalStop(rec0, deviceId, syncNow, unsetClock, known))
        assertFalse(BpImport.isKnownForIncrementalStop(rec0, deviceId, syncNow, validClock, emptySet()))
    }
}
