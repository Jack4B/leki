package pl.asystent.leki.core

import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Testy parsera protokołu Braun BUA6350, AES-128 i twardej blokady zapisów (WriteBlocklist).
 *
 * Źródła bajtów:
 *  - [PUBLICZNY ZRZUT] = surowe bajty z BUA6350 (fw 1.0.14) opublikowane w
 *    github.com/cedhuf/ha-braun-ble, docs/bua6350-support.md (2026-10-11).
 *  - [WEKTOR NIST] = oficjalny wektor testowy AES-128 z NIST SP 800-38A F.1.1.
 *  - [SYNTETYCZNE] = bajty ułożone ręcznie na podstawie opisu protokołu (zmyślone wartości i daty).
 */
class BpBleTest {

    @Test fun `PUBLICZNY ZRZUT - pomiar uzytkownika A 116 na 73 puls 91`() {
        val m = BpMeasurementParser.parseMeasurement(parseHex("1e 7400 4900 5a00 ea07 0a 0b 0f 0f 00 5b00 00 0100"))
        assertEquals(116.0, m.systolic); assertEquals(73.0, m.diastolic); assertEquals(90.0, m.meanArterial)
        assertEquals(91.0, m.pulse); assertEquals(PressureUnit.MMHG, m.unit)
        assertEquals(LocalDateTime.of(2026, 10, 11, 15, 15, 0), m.deviceTime)
        assertFalse(m.clockNotSet); assertEquals(0, m.userIndex); assertEquals(0x0001, m.statusRaw)
        assertTrue(m.irregularHeartbeat)
        assertTrue(m.irregularHeartbeatBraunApp)
        assertTrue(m.bodyMovementStandard)
        assertFalse(m.irregularPulseStandard)
    }

    @Test fun `PUBLICZNY ZRZUT - pomiar uzytkownika B 133 na 70`() {
        val m = BpMeasurementParser.parseMeasurement(parseHex("1e 8500 4600 5a00 ea07 0a 0b 0f 13 00 5a00 01 0000"))
        assertEquals(133.0, m.systolic); assertEquals(70.0, m.diastolic); assertEquals(90.0, m.pulse)
        assertEquals(1, m.userIndex); assertEquals(0, m.statusRaw)
        assertFalse(m.irregularHeartbeat)
        assertEquals(LocalDateTime.of(2026, 10, 11, 15, 19, 0), m.deviceTime)
    }

    @Test fun `PUBLICZNY ZRZUT - liczniki pamieci`() {
        val c = BpMeasurementParser.parseStoredCounts(parseHex("02 3c 00 06"))
        assertEquals(StoredCounts(2, 60, 0, 6), c); assertEquals(6, c.forUser(1))
    }

    @Test fun `PUBLICZNY ZRZUT - zegar urzadzenia`() {
        val c = BpMeasurementParser.parseClock(parseHex("0a 0b ea07 0f 30 06 2f"))
        assertEquals(LocalDateTime.of(2026, 10, 11, 15, 48, 6), c.time); assertFalse(c.clockNotSet)
    }

    @Test fun `PUBLICZNY ZRZUT - reklama BLE id 0x0203`() {
        val a = BpMeasurementParser.parseAdvertisement(0x0203, parseHex("4891c8fcff98"))!!
        assertEquals(3, a.modelCode); assertEquals(2, a.numUsers); assertFalse(a.isPairingMode)
        assertEquals(0x4891c8L, a.userAHash); assertEquals(0xfcff98L, a.userBHash)
        assertEquals(1, a.userIndexFor(0xfcff98L)); assertNull(a.userIndexFor(0x123456L))
    }

    @Test fun `SYNTETYCZNE - flagi tryb parowania uzytkownika B`() {
        val a = BpMeasurementParser.parseAdvertisement(0x2203, parseHex("000000000000"))!!
        assertTrue(a.userBPairable); assertFalse(a.userAPairable); assertTrue(a.isPairingMode)
    }

    @Test fun `SYNTETYCZNE - zegar nieustawiony bit 7 miesiaca, kPa, bez pulsu`() {
        //               flagi=0x0B (kPa|czas|user) sys=0x0010 dia=0x000B map=0x000D rok=2017 mies=0x81
        val m = BpMeasurementParser.parseMeasurement(parseHex("0b 1000 0b00 0d00 e107 81 01 00 05 00 0000 00"))
        assertEquals(PressureUnit.KPA, m.unit); assertEquals(16.0, m.systolic); assertNull(m.pulse)
        assertTrue(m.clockNotSet); assertEquals(LocalDateTime.of(2017, 1, 1, 0, 5, 0), m.deviceTime)
        assertNull(m.statusRaw)
        assertFalse(m.irregularHeartbeat)
    }

    @Test fun `SYNTETYCZNE - SFLOAT z wykladnikiem i NaN`() {
        assertEquals(12.0, BpMeasurementParser.sfloat(0xF078), 1e-9) // 120 * 10^-1
        assertTrue(BpMeasurementParser.sfloat(0x07FF).isNaN())
    }

    @Test fun `WEKTOR NIST - AES-128 ECB z kluczem 2b7e1516`() {
        val aes = BraunAes()
        val ct = aes.encryptBlock(parseHex("6bc1bee22e409f96e93d7e117393172a"))
        assertContentEquals(parseHex("3ad77bb40d7a3660a89ecaf32466ef97"), ct)
        assertContentEquals(parseHex("6bc1bee22e409f96e93d7e117393172a"), aes.decryptBlock(ct))
    }

    @Test fun `SYNTETYCZNE - zaszyfrowany pomiar (fw nowszy niz 1_0_14) daje te same wartosci`() {
        val aes = BraunAes()
        val plain = parseHex("1e 7400 4900 5a00 ea07 0a 0b 0f 0f 00 5b00 00 0100")
        val enc = plain.copyOf()
        aes.encryptBlock(plain.copyOfRange(1, 17)).copyInto(enc, 1) // szyfrowane bajty 1..16, flagi i status jawne
        val m = BpMeasurementParser.parseMeasurement(enc, aes)
        assertEquals(116.0, m.systolic); assertEquals(91.0, m.pulse); assertEquals(0, m.userIndex)
    }

    @Test fun `prog szyfrowania - tylko firmware scisle nowszy niz 1_0_14`() {
        assertFalse(BpMeasurementParser.requiresAes("1.0.14/A01.003"))
        assertTrue(BpMeasurementParser.requiresAes("1.0.15/A01.004"))
        assertTrue(BpMeasurementParser.requiresAes("1.1.0"))
        assertFalse(BpMeasurementParser.requiresAes("1.0.12"))
        assertFalse(BpMeasurementParser.requiresAes(""))
    }

    @Test fun `komendy - format bajtow`() {
        assertContentEquals(parseHex("00 00 12 34 56"), BraunCommands.pairing(0, 0x123456))
        assertContentEquals(parseHex("01 05"), BraunCommands.readingRequest(1, 5))
        assertContentEquals(parseHex("0b 1d ea 07 15 07 09 00"), BraunCommands.setClock(LocalDateTime.of(2026, 11, 29, 21, 7, 9)))
        val enc = BraunCommands.readingRequest(1, 5, BraunAes())
        assertEquals(16, enc.size)
        assertContentEquals(parseHex("01 05 ff ff ff ff ff ff ff ff ff ff ff ff ff ff"), BraunAes().decryptBlock(enc))
        val h = BraunCommands.newPairingHash(); assertTrue(h in 1..0xFFFFFF)
    }

    // ---------- Wektory strukturalne zgodne z egzemplarzem fw 1.0.14/A01.003 (wartości i daty syntetyczne) ----------

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - zegar fabryczny rok 2000 bez bitu 7`() {
        val c = BpMeasurementParser.parseClock(parseHex("01 01 d0 07 01 30 00 03"))
        assertEquals(LocalDateTime.of(2000, 1, 1, 1, 48, 0), c.time)
        assertFalse(c.clockNotSet) // bit 7 miesiąca NIE jest ustawiony
        assertTrue(c.looksUnset)
    }

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - zapis i odczyt zegara 24h`() {
        val at = LocalDateTime.of(2030, 1, 15, 8, 0, 5)
        assertContentEquals(parseHex("01 0f ee 07 08 00 05 00"), BraunCommands.setClock(at))
        val c = BpMeasurementParser.parseClock(parseHex("01 0f ee 07 08 00 05 00"))
        assertEquals(at, c.time)
        assertFalse(c.clockNotSet)
        assertFalse(c.looksUnset)
    }

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - liczniki pusta pamiec`() {
        val c = BpMeasurementParser.parseStoredCounts(parseHex("02 3c 00 00"))
        assertEquals(StoredCounts(2, 60, 0, 0), c)
        assertEquals(0, c.forUser(0))
    }

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - liczniki dwa rekordy uzytkownika A`() {
        val c = BpMeasurementParser.parseStoredCounts(parseHex("02 3c 02 00"))
        assertEquals(StoredCounts(2, 60, 2, 0), c)
        assertEquals(2, c.forUser(0)); assertEquals(0, c.forUser(1))
    }

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - AES na 4-bajtowych licznikach sie nie stosuje`() {
        try {
            BpMeasurementParser.parseStoredCounts(parseHex("02 3c 02 00"), BraunAes())
            throw AssertionError("oczekiwany wyjątek: payload liczników na fw 1.0.14 ma 4 B, nie 16 B")
        } catch (e: Exception) {
            assertTrue(e is IllegalArgumentException || e is IndexOutOfBoundsException, e.toString())
        }
        assertFalse(BpMeasurementParser.requiresAes("1.0.14/A01.003"))
    }

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - reklama niesparowana model 3`() {
        val a = BpMeasurementParser.parseAdvertisement(0x0203, parseHex("000000000000"))!!
        assertEquals(3, a.modelCode); assertEquals(2, a.numUsers)
        assertFalse(a.isPairingMode); assertEquals(0L, a.userAHash); assertEquals(0L, a.userBHash)
    }

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - rekord pamieci 0 starszy 150 na 95 puls 70`() {
        val m = BpMeasurementParser.parseMeasurement(parseHex("1e 96 00 5f 00 01 00 ee 07 01 0f 08 0a 00 46 00 00 01 00"))
        assertEquals(150.0, m.systolic); assertEquals(95.0, m.diastolic)
        assertEquals(1.0, m.meanArterial) // surowe bajty 5–6; to NIE jest realne MAP
        assertFalse(BpMeasurementParser.isPlausibleMap(m.systolic, m.diastolic, m.meanArterial))
        assertNull(m.plausibleMap)
        assertEquals(70.0, m.pulse); assertEquals(PressureUnit.MMHG, m.unit)
        assertEquals(LocalDateTime.of(2030, 1, 15, 8, 10, 0), m.deviceTime)
        assertFalse(m.clockNotSet); assertEquals(0, m.userIndex); assertEquals(0x0001, m.statusRaw)
        assertTrue(m.irregularHeartbeat)
        assertTrue(m.irregularHeartbeatBraunApp)
        assertTrue(m.bodyMovementStandard)
        assertFalse(m.irregularPulseStandard)
    }

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - rekord pamieci 1 nowszy 138 na 88 puls 71`() {
        val m = BpMeasurementParser.parseMeasurement(parseHex("1e 8a 00 58 00 00 00 ee 07 01 0f 08 0c 00 47 00 00 00 00"))
        assertEquals(138.0, m.systolic); assertEquals(88.0, m.diastolic)
        assertEquals(0.0, m.meanArterial)
        assertFalse(BpMeasurementParser.isPlausibleMap(m.systolic, m.diastolic, m.meanArterial))
        assertNull(m.plausibleMap)
        assertEquals(71.0, m.pulse)
        assertEquals(LocalDateTime.of(2030, 1, 15, 8, 12, 0), m.deviceTime)
        assertEquals(0, m.userIndex); assertEquals(0, m.statusRaw)
        assertFalse(m.irregularHeartbeat)
        assertFalse(m.irregularHeartbeatBraunApp)
    }

    @Test fun `PUBLICZNY ZRZUT HA - MAP 90 jest w przedziale dia-sys`() {
        val m = BpMeasurementParser.parseMeasurement(parseHex("1e 7400 4900 5a00 ea07 0a 0b 0f 0f 00 5b00 00 0100"))
        assertTrue(BpMeasurementParser.isPlausibleMap(m.systolic, m.diastolic, m.meanArterial))
        assertEquals(90.0, m.plausibleMap)
    }

    @Test fun `SYNTETYCZNE wg egzemplarza fw 1_0_14 - AES na jawnym rekordzie daje bzdury`() {
        val raw = parseHex("1e 96 00 5f 00 01 00 ee 07 01 0f 08 0a 00 46 00 00 01 00")
        val wrong = BpMeasurementParser.parseMeasurement(raw, BraunAes())
        assertTrue(wrong.systolic != 150.0)
    }

    // ---------- Twarda lista zakazanych zapisów (WriteBlocklist) ----------

    @Test fun `WriteBlocklist blokuje reset fabryczny, OAD, OTA, kasowanie pamieci i sterowanie pomiarem`() {
        val kaz = BraunUuids.KAZ_SERVICE
        val oad = UUID.fromString("F000FFC0-0451-4000-B000-000000000000")
        val ota1 = UUID.fromString("D874AEA1-2E6E-44B4-A2E7-BCE4D34886E6")
        val ota2 = UUID.fromString("BDF86A20-6851-4876-A17E-962F22142A13")
        val anyChar = UUID.fromString("00000001-0000-1000-8000-00805F9B34FB")

        val forbiddenPairs = listOf(
            kaz to UUID.fromString("598040AF-4DE1-45F2-853F-9ABA929FCFD2"), // FACTORY_RESET
            kaz to UUID.fromString("2DF251D7-B858-450C-9779-32745E5E4727"), // DELETE_READINGS
            kaz to UUID.fromString("53EBC2CE-344C-4C5D-9D65-4740AA4660CD"), // MEASUREMENT_CONTROL
            oad to UUID.fromString("F000FFC1-0451-4000-B000-000000000000"), // TI OAD image
            oad to UUID.fromString("F000FFC2-0451-4000-B000-000000000000"), // TI OAD block
            oad to anyChar,                                                 // cała usługa TI OAD
            ota1 to anyChar,                                                // usługa OTA 1
            ota2 to anyChar,                                                // usługa OTA 2
            kaz to UUID.fromString("825EE269-4BE8-488A-9176-F095D40256B8"), // OTA reset
            kaz to UUID.fromString("49E63A0C-366D-403D-A3D6-6D9E31FDCC58"), // OTA image
            kaz to UUID.fromString("7CC7A24C-EF5B-48BE-A265-2F1924CA2518"), // OTA block
            kaz to UUID.fromString("5C21B6DD-C8B8-4D4D-91D9-CF0076304AD0"), // OTA control
        )
        for ((svc, ch) in forbiddenPairs) {
            assertTrue(WriteBlocklist.isBlocked(svc, ch), "Powinno być zablokowane: $svc / $ch")
            assertFailsWith<IllegalStateException>("requireWritable powinno rzucić dla $svc / $ch") {
                WriteBlocklist.requireWritable(svc, ch)
            }
        }
    }

    @Test fun `WriteBlocklist przepuszcza dozwolone charakterystyki synchronizacji`() {
        val kaz = BraunUuids.KAZ_SERVICE
        val allowed = listOf(
            kaz to BraunUuids.CLOCK,
            kaz to BraunUuids.READING_REQUEST,
            kaz to BraunUuids.PAIRING,
            kaz to BraunUuids.USER_NAME,
        )
        for ((svc, ch) in allowed) {
            assertFalse(WriteBlocklist.isBlocked(svc, ch), "Nie powinno być zablokowane: $svc / $ch")
            WriteBlocklist.requireWritable(svc, ch)
        }
    }

    @Test fun `sfloat nie odrzuca poprawnych wartosci kPa z niezerowym wykladnikiem`() {
        // 0xE7FF: exp = -2, mantissa = 2047 (0x7FF) -> 20.47 kPa (nie jest NaN, bo exp != 0!)
        assertEquals(20.47, BpMeasurementParser.sfloat(0xE7FF), 1e-6)
        assertTrue(BpMeasurementParser.sfloat(0x07FF).isNaN())
        assertTrue(BpMeasurementParser.sfloat(0x0800).isNaN())
    }

    @Test fun `DeviceClock looksUnset obejmuje brak daty i rok 0`() {
        assertTrue(DeviceClock(time = null, clockNotSet = false).looksUnset)
        // Rok 0 z odpowiedzi zegara jest odrzucany przez safeDate -> time == null -> looksUnset == true
        val zeroYear = parseHex("01 01 00 00 08 00 00 00")
        val clock = BpMeasurementParser.parseClock(zeroYear)
        assertNull(clock.time)
        assertTrue(clock.looksUnset)
    }

    @Test fun `requiresAes obsluguje prefiks v oraz parseClock obsluguje AES`() {
        assertTrue(BpMeasurementParser.requiresAes("v1.0.15/A01.004"))
        assertFalse(BpMeasurementParser.requiresAes("v1.0.14/A01.003"))
        val aes = BraunAes()
        val rawClock = parseHex("0c 03 ea 07 10 00 05 00")
        val enc = aes.encryptCommand(rawClock)
        val parsed = BpMeasurementParser.parseClock(enc, aes)
        assertEquals(LocalDateTime.of(2026, 12, 3, 16, 0, 5), parsed.time)
        assertFalse(parsed.clockNotSet)
    }
}
