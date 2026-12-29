package pl.asystent.leki.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/**
 * Wczytywanie i zapis danych w formacie kopii zapasowej wersji 3 (taki sam jak w poprzednich wersjach aplikacji).
 * Wczytywanie jest tolerancyjne: błędne fragmenty są pomijane, brakujące pola dostają wartości domyślne.
 */
object Backup {
    val json = Json { prettyPrint = true; encodeDefaults = true }
    private val compact = Json { encodeDefaults = true }

    class FormatException(message: String) : Exception(message)

    /** Górny limit rozmiaru importowanego pliku kopii (zwykła kopia ma kilkaset KB; EKG może ją powiększyć do kilku MB). */
    const val MAX_IMPORT_BYTES = 20 * 1024 * 1024

    /**
     * Największa dawka jednorazowa wczytywana z kopii, w jednostce leku (tabletki, ml, mg…). Dawki bywają podawane w mg (np. 500 albo 850),
     * więc dawny limit 50 po cichu usuwał prawidłowe dawki; 1000 mieści typowe dawki w mg i odrzuca tylko oczywiste błędy (np. wynik
     * pomyłki w znaku dziesiętnym). Limit nie zależy od jednostki: taka walidacja wymagałaby listy jednostek i znajomości leku, a błędne
     * odrzucenie dawki jest groźniejsze niż przepuszczenie niezwykłej wartości (użytkownik widzi ją w aplikacji i może poprawić).
     */
    const val MAX_DOSE = 1000.0

    class TooLargeException : Exception("Plik jest za duży (limit ${MAX_IMPORT_BYTES / (1024 * 1024)} MB). To nie wygląda na kopię z tej aplikacji.")

    /** Zamienia bajty odczytane z limitem (najwyżej [MAX_IMPORT_BYTES] + 1) na tekst; za duży plik kończy się [TooLargeException]. */
    fun decodeImport(bytes: ByteArray): String {
        if (bytes.size > MAX_IMPORT_BYTES) throw TooLargeException()
        return String(bytes, Charsets.UTF_8)
    }

    // ---------- Pomocnicze odczyty ----------

    private val isoRe = Regex("""^\d{4}-\d\d-\d\d$""")
    private val timeRe = Regex("""^\d{2}:\d{2}$""")

    private fun JsonElement?.obj(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap())
    private fun JsonElement?.arr(): JsonArray? = this as? JsonArray
    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonElement?.strOr(def: String = ""): String =
        (this as? JsonPrimitive)?.let { if (it.isString) it.content else it.content } ?: def
    private fun JsonElement?.number(): Double? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
    private fun JsonElement?.date(): LocalDate? = str()?.takeIf { isoRe.matches(it) }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun JsonElement?.time(): LocalTime? = str()?.takeIf { timeRe.matches(it) }?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
    private fun JsonElement?.truthy(): Boolean = when (this) {
        null, JsonNull -> false
        is JsonPrimitive -> if (isString) content.isNotEmpty() else (booleanOrNull ?: ((doubleOrNull ?: 0.0) != 0.0))
        else -> true
    }

    /** Odpowiednik parseFloat z JavaScriptu: liczba z początku tekstu, przecinek jak kropka. */
    private val floatRe = Regex("""^\s*[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?""")
    private fun jsFloat(v: JsonElement?): Double? {
        val p = v as? JsonPrimitive ?: return null
        if (!p.isString) return p.doubleOrNull
        val m = floatRe.find(p.content.replace(',', '.')) ?: return null
        return m.value.trim().toDoubleOrNull()
    }

    private fun numOr(v: JsonElement?, def: Double, min: Double, max: Double): Double {
        val n = jsFloat(v) ?: return def
        return n.coerceIn(min, max)
    }

    private fun intOr(v: JsonElement?, def: Int, min: Int, max: Int): Int =
        Math.round(numOr(v, def.toDouble(), min.toDouble(), max.toDouble())).toInt()

    private fun newId() = UUID.randomUUID().toString().take(8)

    // ---------- Wczytywanie ----------

    /** Czy [o] to plik stanu aplikacji (a nie zaszyfrowana kopia czy plik wyników)? */
    fun parseEnvelope(text: String): JsonElement = try {
        Json.parseToJsonElement(text)
    } catch (e: Exception) {
        throw FormatException("json")
    } catch (e: StackOverflowError) {
        // plik z bardzo głębokim zagnieżdżeniem nawiasów
        throw FormatException("json")
    }

    fun kindOf(o: JsonElement): String = when (o.obj()["app"].str()) {
        "asystent-lekow-enc" -> "enc"
        "asystent-lekow-wyniki" -> "labs"
        else -> "state"
    }

    /** Wczytuje stan z pliku kopii (z obwolutą `{app, version, data}` albo samym obiektem danych). */
    fun parseState(o: JsonElement): AppState {
        val root = o.obj()
        val d = if (root["data"] is JsonObject) root["data"].obj() else root
        if (d["days"] !is JsonObject) throw FormatException("format")
        val ver = d["v"].number() ?: root["version"].number()
        if (ver != 3.0) throw FormatException("version")
        return normalize(d)
    }

    fun parseState(text: String): AppState = parseState(parseEnvelope(text))

    fun normalize(d: JsonObject): AppState {
        val st = d["settings"].obj()
        val rpIn = st["rp"].obj()
        val aiIn = st["ai"].obj()
        val rmIn = st["remind"].obj()
        val rpD = ReportParts()
        val rp = ReportParts(
            bp = rpIn["bp"].bool(rpD.bp), labs = rpIn["labs"].bool(rpD.labs), labsPeriod = rpIn["labsPeriod"].bool(rpD.labsPeriod),
            meds = rpIn["meds"].bool(rpD.meds), plan = rpIn["plan"].bool(rpD.plan), events = rpIn["events"].bool(rpD.events),
            analysis = rpIn["analysis"].bool(rpD.analysis), analysisId = rpIn["analysisId"].str() ?: "", ecg = rpIn["ecg"].bool(rpD.ecg), cykl = rpIn["cykl"].bool(rpD.cykl),
            ecgIds = rpIn["ecgIds"].arr()?.mapNotNull { it.str() },
            studies = rpIn["studies"].bool(rpD.studies), studyIds = rpIn["studyIds"].arr()?.mapNotNull { it.str() }, studyParts = StudyParts.of(rpIn["studyParts"].str()),
            summary = rpIn["summary"].bool(rpD.summary), compact = rpIn["compact"].bool(rpD.compact),
        )
        val aD = AiParts()
        val ai = AiParts(
            meds = aiIn["meds"].bool(aD.meds), history = aiIn["history"].bool(aD.history), adherence = aiIn["adherence"].bool(aD.adherence),
            bp = aiIn["bp"].bool(aD.bp), labs = aiIn["labs"].bool(aD.labs), events = aiIn["events"].bool(aD.events),
            notes = aiIn["notes"].bool(aD.notes), ecg = aiIn["ecg"].bool(aD.ecg), cykl = aiIn["cykl"].bool(aD.cykl), name = aiIn["name"].bool(aD.name), profile = aiIn["profile"].bool(aD.profile), studies = aiIn["studies"].bool(aD.studies),
            context = aiIn["context"].str()?.take(2000) ?: "",
            detail = intOr(aiIn["detail"], aD.detail, 0, 1),
        )
        val D = Settings()
        val settings = Settings(
            rp = rp, ai = ai,
            lateMin = intOr(st["lateMin"], D.lateMin, 0, 600),
            waterGoal = intOr(st["waterGoal"], D.waterGoal, 0, 20),
            glassMl = intOr(st["glassMl"], D.glassMl, 50, 1000),
            hiSys = intOr(st["hiSys"], D.hiSys, 100, 250), hiDia = intOr(st["hiDia"], D.hiDia, 50, 150),
            loSys = intOr(st["loSys"], D.loSys, 60, 130), loDia = intOr(st["loDia"], D.loDia, 30, 100),
            theme = ThemeMode.values().firstOrNull { it.id == st["theme"].str() } ?: ThemeMode.Auto,
            reportNote = st["reportNote"].str() ?: "",
            remindOn = rmIn["on"].bool(false),
            remindLead = intOr(rmIn["lead"], 0, 0, 120),
            stockWarnDays = intOr(rmIn["stock"], D.stockWarnDays, 0, 60),
            backupRemindDays = intOr(rmIn["backup"], D.backupRemindDays, 0, 365),
            expiryWarnDays = intOr(rmIn["expiry"], D.expiryWarnDays, 0, 90),
            printBw = st["printBw"].bool(false),
            dynamicColor = st["dynamicColor"].bool(false),
            accent = Accent.entries.firstOrNull { it.id == st["accent"].str() } ?: Accent.Kobalt,
            glassClear = intOr(st["glassClear"], D.glassClear, 0, Look.CLEAR_MAX),
            glassBlur = intOr(st["glassBlur"], D.glassBlur, Look.BLUR_MIN, Look.BLUR_MAX),
            cyklOn = st["cyklOn"].bool(false),
            cyklFrom = st["cyklFrom"].str()?.takeIf { Regex("p\\d{1,2}|#\\d").matches(it) } ?: "",
            bpOn = st["bpOn"].bool(true),
            bpBleOn = st["bpBleOn"].bool(false),
            hrOn = st["hrOn"].bool(false),
            labsOn = st["labsOn"].bool(true),
            birthYear = intOr(st["birthYear"], 0, 0, 9999).takeIf { it == 0 || it >= BodyInfo.MIN_YEAR } ?: 0,
            weightKg = st["weightKg"].number()?.let { Math.round(it * 10) / 10.0 }?.takeIf { it in BodyInfo.WEIGHT_KG } ?: 0.0,
            heightCm = intOr(st["heightCm"], 0, 0, 999).takeIf { it in BodyInfo.HEIGHT_CM } ?: 0,
        )

        val slots = d["slots"].arr().orEmpty().mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val id = o["id"].str()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val name = o["name"].str() ?: return@mapNotNull null
            val time = o["time"].time() ?: return@mapNotNull null
            Slot(id, name, time)
        }.ifEmpty { Defaults.slots() }

        val meds = d["meds"].arr().orEmpty().mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val id = o["id"].str() ?: return@mapNotNull null
            val name = o["name"].str() ?: return@mapNotNull null
            val phasesIn = o["phases"].arr() ?: return@mapNotNull null
            val phases = phasesIn.mapNotNull { pe ->
                val p = pe as? JsonObject ?: return@mapNotNull null
                val from = p["from"].date() ?: return@mapNotNull null
                val dosesIn = p["doses"] as? JsonObject ?: return@mapNotNull null
                val doses = LinkedHashMap<String, Double>()
                dosesIn.forEach { (k, v) -> val n = jsFloat(v) ?: 0.0; if (n > 0 && n <= MAX_DOSE) doses[k] = n }
                val dow = (p["dow"].arr()?.mapNotNull { it.number() } ?: Defaults.allDow.map { it.toDouble() })
                    .filter { it in 0.0..6.0 && it % 1.0 == 0.0 }.map { it.toInt() }
                Phase(from, doses, dow.ifEmpty { Defaults.allDow })
            }.sortedBy { it.from }
            if (phases.isEmpty()) return@mapNotNull null
            Med(
                id = id, name = name, substance = o["substance"].strOr(), note = o["note"].strOr(),
                unit = o["unit"].strOr("tabl.").ifEmpty { "tabl." },
                timerMin = intOr(o["timerMin"], 0, 0, 600), mmol = numOr(o["mmol"], 0.0, 0.0, 1000.0),
                end = o["end"].date(), phases = phases,
                stock = o["stock"].number()?.takeIf { it in 0.0..100000.0 }, stockDate = o["stockDate"].date(),
                bpRelated = o["bpRelated"].bool(false),
                prn = o["prn"].bool(false),
                prnDose = (o["prnDose"].number()?.takeIf { it > 0.0 && it <= MAX_DOSE } ?: 1.0),
                expires = o["expires"].date(), rxUntil = o["rxUntil"].date(),
                stopEmpty = o["stopEmpty"].bool(false), emptyOn = o["emptyOn"].date(),
            ).let { if (it.stock == null || it.stockDate == null) it.copy(stock = null, stockDate = null, emptyOn = null) else if (!it.stopEmpty) it.copy(emptyOn = null) else it }
        }

        val markers = d["markers"].arr().orEmpty().mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val id = o["id"].str()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val name = o["name"].str()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            Marker(id, name, o["unit"].strOr(), jsFloatOrNull(o["lo"]), jsFloatOrNull(o["hi"]), (o["grp"].str()?.takeIf { it.isNotEmpty() } ?: Defaults.groupOf[id] ?: "").trim(), o["pin"].bool(false))
        }.ifEmpty { Defaults.markers() }
        val markerIds = markers.map { it.id }.toSet()

        val labs = d["labs"].arr().orEmpty().mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val id = o["id"].str() ?: return@mapNotNull null
            val date = o["date"].date() ?: return@mapNotNull null
            val marker = o["marker"].str()?.takeIf { it in markerIds } ?: return@mapNotNull null
            val value = o["value"].number()?.takeIf { it.isFinite() } ?: return@mapNotNull null
            Lab(id, date, marker, value, o["note"].strOr(), jsFloatOrNull(o["lo"]), jsFloatOrNull(o["hi"]))
        }.toMutableList()

        val events = d["events"].arr().orEmpty().mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val id = o["id"].str() ?: return@mapNotNull null
            val date = o["date"].date() ?: return@mapNotNull null
            val title = o["title"].str() ?: return@mapNotNull null
            val marker = (o["marker"].str() ?: "").let { if (it in markerIds) it else "" }
            Event(id, date, title, o["note"].strOr(), o["field"].strOr(), marker)
        }

        val days = LinkedHashMap<LocalDate, DayRec>()
        (d["days"] as? JsonObject)?.forEach { (k, v) ->
            val date = JsonPrimitive(k).date() ?: return@forEach
            val r = v.obj()
            val taken = r["taken"].obj().filter { it.value.truthy() }.keys
            val times = r["times"].obj().mapNotNull { (key, tv) -> tv.time()?.let { key to it } }.toMap()
            val skipped = r["skipped"].obj().mapValues { (_, sv) ->
                val s = sv.obj()
                Skipped(s["reason"].strOr("Bez podania powodu").ifEmpty { "Bez podania powodu" }, s["note"].strOr())
            }
            val results = r["results"].obj().mapValues { it.value.strOr() }
            val prn = r["prn"].arr().orEmpty().mapNotNull { px ->
                val po = px as? JsonObject ?: return@mapNotNull null
                val pid = po["id"].str()?.takeIf { it.isNotEmpty() } ?: newId()
                val mid = po["med"].str()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val time = po["time"].time() ?: return@mapNotNull null
                val dose = (po["dose"].number()?.takeIf { it > 0.0 && it <= MAX_DOSE } ?: 1.0)
                PrnDose(pid, mid, time, dose, po["note"].strOr())
            }.sortedBy { it.time }
            days[date] = DayRec(taken, times, skipped, intOr(r["water"], 0, 0, 100), r["note"].str() ?: "", results, prn)
        }

        val bp = d["bp"].arr().orEmpty().mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val sys = o["sys"].number() ?: return@mapNotNull null
            val dia = o["dia"].number() ?: return@mapNotNull null
            val date = o["date"].date() ?: return@mapNotNull null
            val time = o["time"].time() ?: return@mapNotNull null
            // wartości spoza rozsądnych granic to błąd pliku (a ogromne liczby psuły wykresy i raporty)
            if (sys !in 30.0..300.0 || dia !in 20.0..200.0) return@mapNotNull null
            val sysI = Math.round(sys).toInt()
            val diaI = Math.round(dia).toInt()
            if (sysI <= diaI) return@mapNotNull null
            val pulse = o["pulse"].number()?.takeIf { it != 0.0 && it in 20.0..300.0 }?.let { Math.round(it).toInt() }
            val source = o["source"].str()?.takeIf { it.isNotEmpty() } ?: "ręczny"
            val map = o["map"].number()
                ?.takeIf { BpMeasurementParser.isPlausibleMap(sysI.toDouble(), diaI.toDouble(), it) }
                ?.let { Math.round(it).toInt() }
                ?.takeIf { it > diaI && it < sysI }
            val unit = o["unit"].str()?.takeIf { it.isNotEmpty() } ?: "mmHg"
            val deviceId = o["deviceId"].strOr()
            val deviceUser = o["deviceUser"].number()?.let { Math.round(it) }?.takeIf { it in 0L..1L }?.toInt()
            val statusRaw = o["statusRaw"].number()?.let { Math.round(it) }?.takeIf { it in 0L..0xFFFFL }?.toInt()
            val clockNotSet = o["clockNotSet"].bool(false)
            val zoneId = o["zoneId"].strOr()
            val rawHex = o["rawHex"].strOr()
            val originKey = o["originKey"].strOr()
            Bp(
                id = o["id"].str()?.takeIf { it.isNotEmpty() } ?: newId(),
                date = date,
                time = time,
                sys = sysI,
                dia = diaI,
                pulse = pulse,
                ctx = o["ctx"].strOr("inne").ifEmpty { "inne" },
                note = o["note"].strOr(),
                source = source,
                map = map,
                unit = unit,
                deviceId = deviceId,
                deviceUser = deviceUser,
                statusRaw = statusRaw,
                clockNotSet = clockNotSet,
                zoneId = zoneId,
                rawHex = rawHex,
                originKey = originKey,
            )
        }

        val analyses = d["analyses"].arr().orEmpty().mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val id = o["id"].str()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val text = o["text"].str() ?: return@mapNotNull null
            val date = o["date"].date() ?: return@mapNotNull null
            Analysis(id, date, o["title"].strOr("Analiza"), text, o["excluded"].arr().orEmpty().mapNotNull { it.str() })
        }

        val ecgs = d["ecgs"].arr().orEmpty().mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val id = o["id"].str()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val date = o["date"].date() ?: return@mapNotNull null
            val time = o["time"].time() ?: return@mapNotNull null
            val fs = o["fs"].number()?.let { Math.round(it) }?.takeIf { it in 50L..1000L }?.toInt() ?: return@mapNotNull null
            // nowy zapis zwarty (cmvz) albo starszy, jako lista liczb (cmv)
            val vec = o["cmvp"].str(); val packed = o["cmvz"].str()
            // uszkodzony zapis jednego EKG nie może przerwać wczytywania całej kopii
            val raw = runCatching {
                if (vec != null) EcgVector.unpack(vec)
                else if (packed != null) EcgPacking.unpack(packed)
                else o["cmv"].arr().orEmpty().take(200_000).mapNotNull { v -> v.number()?.let { Math.round(it).toInt().coerceIn(-1000, 1000) } }
            }.getOrNull() ?: return@mapNotNull null
            // przebieg w pamięci ma być dokładnie tym, co zapisze się do pliku (patrz EcgVector.normalize)
            val cmv = runCatching { EcgVector.normalize(raw) }.getOrNull() ?: return@mapNotNull null
            if (cmv.size < fs) return@mapNotNull null
            // ręczne znaczniki QT tylko razem i w sensownych granicach (inaczej wraca propozycja aplikacji)
            val qOn = o["qtOn"].number()?.let { Math.round(it).toInt() }?.takeIf { it in -150..0 }
            val qEnd = o["qtEnd"].number()?.let { Math.round(it).toInt() }?.takeIf { it in 150..700 }
            val both = qOn != null && qEnd != null
            Ecg(id, date, time, o["source"].strOr("zegarek"), intOr(o["watchHr"], 0, 0, 300), o["watchNote"].strOr().take(200), fs, cmv, o["note"].strOr().take(500),
                qtOnMs = if (both) qOn else null, qtEndMs = if (both) qEnd else null)
        }

        // badania opisowe i obrazowe: uszkodzony wpis jest pomijany, pola i zdjęcia przechodzą przez te same limity co przy zapisie
        val studies = Studies.capTotal(d["studies"].arr().orEmpty().take(500).mapNotNull { x ->
            val o = x as? JsonObject ?: return@mapNotNull null
            val id = o["id"].str()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val date = o["date"].date() ?: return@mapNotNull null
            val images = o["images"].arr().orEmpty().take(Studies.MAX_IMAGES * 2).mapNotNull { im ->
                val io = im as? JsonObject ?: return@mapNotNull null
                val data = io["data"].str() ?: return@mapNotNull null
                StudyImage(io["id"].str()?.takeIf { it.isNotEmpty() } ?: newId(), data, io["caption"].strOr())
            }
            Studies.sanitize(Study(id, date, StudyKind.of(o["kind"].str()), o["title"].strOr(), o["place"].strOr(), o["description"].strOr(), o["conclusions"].strOr(), images))
        })

        // Wyniki wpisane przy kontrolach (pole wyniku) trafiają do dziennika badań
        for (e in events) {
            if (e.marker.isEmpty()) continue
            val n = parseNum(days[e.date]?.results?.get(e.id)) ?: continue
            val id = "ev:" + e.id
            if (labs.none { it.id == id || (it.marker == e.marker && it.date == e.date) }) labs.add(Lab(id, e.date, e.marker, n, e.title))
        }

        return AppState(
            patient = d["patient"].str()?.trim() ?: "",
            created = d["created"].date() ?: LocalDate.now(),
            lastBackup = d["lastBackup"].date(),
            settings = settings,
            rules = d["rules"].str() ?: "",
            slots = slots, meds = meds, events = events, markers = markers, labs = labs, days = days, bp = bp, analyses = analyses, ecgs = ecgs, studies = studies,
            timerEnd = d["timerEnd"].number()?.toLong() ?: 0L,
            timerMed = d["timerMed"].strOr(), timerNote = d["timerNote"].strOr(),
            cykl = Cykl.fromJson(d["cykl"]),
            hr = d["hr"].arr().orEmpty().mapNotNull { x ->
                val o = x as? JsonObject ?: return@mapNotNull null
                val date = o["d"].date() ?: return@mapNotNull null
                fun bpm(k: String) = o[k].number()?.let { Math.round(it).toInt() }?.takeIf { it in HeartRate.VALID }
                val min = bpm("min") ?: return@mapNotNull null
                val avg = bpm("avg") ?: return@mapNotNull null
                val max = bpm("max") ?: return@mapNotNull null
                if (min > avg || avg > max) return@mapNotNull null
                HrDay(date, o["src"].strOr().take(120), min, avg, max, (o["n"].number()?.toInt() ?: 0).coerceIn(0, 100_000), bpm("rest"))
            }.distinctBy { it.date to it.source }.let { HeartRate.merge(emptyList(), it) },
            vitals = d["vitals"].arr().orEmpty().mapNotNull { x ->
                val o = x as? JsonObject ?: return@mapNotNull null
                val kind = VitalKind.of(o["k"].str()) ?: return@mapNotNull null
                val date = o["d"].date() ?: return@mapNotNull null
                fun v(k: String) = o[k].number()?.takeIf { it in kind.valid }
                val min = v("min") ?: return@mapNotNull null
                val avg = v("avg") ?: return@mapNotNull null
                val max = v("max") ?: return@mapNotNull null
                if (min > avg || avg > max) return@mapNotNull null
                val n = (o["n"].number()?.toInt() ?: 0).coerceIn(0, 100_000)
                VitalDay(kind, date, o["src"].strOr().take(120), min, avg, max, n, (o["low"].number()?.toInt() ?: 0).coerceIn(0, n))
            }.distinctBy { Triple(it.kind, it.date, it.source) }.let { Vitals.merge(emptyList(), it) },
            watchIgnored = d["watchIgnored"].arr().orEmpty().mapNotNull { it.str()?.take(120)?.takeIf { s -> s.isNotEmpty() } }.distinct().take(50),
        )
    }

    private fun JsonElement?.bool(def: Boolean): Boolean = (this as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: def
    private fun jsFloatOrNull(v: JsonElement?): Double? {
        if (v == null || v is JsonNull) return null
        val p = v as? JsonPrimitive ?: return null
        if (p.isString && p.content.isBlank()) return null
        return jsFloat(v)?.takeIf { it.isFinite() }
    }

    // ---------- Zapis ----------

    fun toJson(s: AppState): JsonObject = buildJsonObject {
        put("v", 3)
        put("patient", s.patient)
        put("created", s.created.toString())
        if (s.lastBackup != null) put("lastBackup", s.lastBackup.toString()) else put("lastBackup", JsonNull)
        putJsonObject("settings") {
            val c = s.settings
            putJsonObject("rp") {
                put("bp", c.rp.bp); put("labs", c.rp.labs); put("labsPeriod", c.rp.labsPeriod)
                put("meds", c.rp.meds); put("plan", c.rp.plan); put("events", c.rp.events)
                put("analysis", c.rp.analysis); put("analysisId", c.rp.analysisId); put("ecg", c.rp.ecg); if (c.rp.cykl) put("cykl", true)
                if (c.rp.studies) put("studies", true)
                if (!c.rp.summary) put("summary", false)
                if (!c.rp.compact) put("compact", false)
                if (c.rp.studyParts != StudyParts.All) put("studyParts", c.rp.studyParts.id)
                c.rp.studyIds?.let { ids -> putJsonArray("studyIds") { ids.forEach { add(JsonPrimitive(it)) } } }
                c.rp.ecgIds?.let { ids -> putJsonArray("ecgIds") { ids.forEach { add(JsonPrimitive(it)) } } }
            }
            putJsonObject("ai") {
                put("meds", c.ai.meds); put("history", c.ai.history); put("adherence", c.ai.adherence)
                put("bp", c.ai.bp); put("labs", c.ai.labs); put("events", c.ai.events)
                put("notes", c.ai.notes); put("ecg", c.ai.ecg); if (c.ai.cykl) put("cykl", true); put("name", c.ai.name); if (!c.ai.profile) put("profile", false); if (c.ai.studies) put("studies", true); put("context", c.ai.context); put("detail", c.ai.detail)
            }
            put("lateMin", c.lateMin); put("waterGoal", c.waterGoal); put("glassMl", c.glassMl)
            put("hiSys", c.hiSys); put("hiDia", c.hiDia); put("loSys", c.loSys); put("loDia", c.loDia)
            put("theme", c.theme.id); put("reportNote", c.reportNote)
            putJsonObject("remind") { put("on", c.remindOn); put("lead", c.remindLead); put("stock", c.stockWarnDays); put("backup", c.backupRemindDays); if (c.expiryWarnDays != Settings().expiryWarnDays) put("expiry", c.expiryWarnDays) }
            if (c.printBw) put("printBw", true)
            if (c.dynamicColor) put("dynamicColor", true)
            if (c.accent != Accent.Kobalt) put("accent", c.accent.id)
            if (c.glassClear != Look.CLEAR_DEFAULT) put("glassClear", c.glassClear)
            if (c.glassBlur != Look.BLUR_DEFAULT) put("glassBlur", c.glassBlur)
            if (c.cyklOn) put("cyklOn", true)
            if (c.cyklFrom.isNotEmpty()) put("cyklFrom", c.cyklFrom)
            if (!c.bpOn) put("bpOn", false)
            if (c.bpBleOn) put("bpBleOn", true)
            if (c.hrOn) put("hrOn", true)
            if (!c.labsOn) put("labsOn", false)
            if (c.birthYear != 0) put("birthYear", c.birthYear)
            if (c.weightKg != 0.0) put("weightKg", numberOrInt(c.weightKg))
            if (c.heightCm != 0) put("heightCm", c.heightCm)
        }
        put("rules", s.rules)
        putJsonArray("slots") { s.slots.forEach { add(buildJsonObject { put("id", it.id); put("name", it.name); put("time", it.time.hhmm()) }) } }
        putJsonArray("meds") {
            s.meds.forEach { m ->
                add(buildJsonObject {
                    put("id", m.id); put("name", m.name); put("substance", m.substance); put("note", m.note); put("unit", m.unit)
                    put("timerMin", m.timerMin); put("mmol", numberOrInt(m.mmol))
                    if (m.end != null) put("end", m.end.toString()) else put("end", JsonNull)
                    if (m.stock != null && m.stockDate != null) { put("stock", numberOrInt(m.stock)); put("stockDate", m.stockDate.toString()) }
                    if (m.bpRelated) put("bpRelated", true)
                    if (m.prn) {
                        put("prn", true)
                        if (m.prnDose != 1.0) put("prnDose", numberOrInt(m.prnDose))
                    }
                    if (m.expires != null) put("expires", m.expires.toString())
                    if (m.rxUntil != null) put("rxUntil", m.rxUntil.toString())
                    if (m.stopEmpty) put("stopEmpty", true)
                    if (m.emptyOn != null) put("emptyOn", m.emptyOn.toString())
                    putJsonArray("phases") {
                        m.phases.forEach { p ->
                            add(buildJsonObject {
                                put("from", p.from.toString())
                                putJsonObject("doses") { p.doses.forEach { (k, v) -> put(k, numberOrInt(v)) } }
                                putJsonArray("dow") { p.dow.forEach { add(JsonPrimitive(it)) } }
                            })
                        }
                    }
                })
            }
        }
        putJsonArray("events") {
            s.events.forEach { e ->
                add(buildJsonObject { put("id", e.id); put("date", e.date.toString()); put("title", e.title); put("note", e.note); put("field", e.field); put("marker", e.marker) })
            }
        }
        putJsonArray("markers") {
            s.markers.forEach { m ->
                add(buildJsonObject {
                    put("id", m.id); put("name", m.name); put("unit", m.unit)
                    if (m.lo != null) put("lo", numberOrInt(m.lo)) else put("lo", JsonNull)
                    if (m.hi != null) put("hi", numberOrInt(m.hi)) else put("hi", JsonNull)
                    put("grp", m.grp)
                    if (m.pin) put("pin", true)
                })
            }
        }
        putJsonArray("labs") {
            s.labs.forEach { l -> add(buildJsonObject { put("id", l.id); put("date", l.date.toString()); put("marker", l.marker); put("value", numberOrInt(l.value)); put("note", l.note); if (l.lo != null) put("lo", numberOrInt(l.lo)); if (l.hi != null) put("hi", numberOrInt(l.hi)) }) }
        }
        putJsonObject("days") {
            s.days.toSortedMap().forEach { (date, r) ->
                putJsonObject(date.toString()) {
                    putJsonObject("taken") { r.taken.forEach { put(it, 1) } }
                    putJsonObject("times") { r.times.forEach { (k, v) -> put(k, v.hhmm()) } }
                    putJsonObject("skipped") { r.skipped.forEach { (k, v) -> putJsonObject(k) { put("reason", v.reason); put("note", v.note) } } }
                    put("water", r.water); put("note", r.note)
                    putJsonObject("results") { r.results.forEach { (k, v) -> put(k, v) } }
                    if (r.prn.isNotEmpty()) {
                        putJsonArray("prn") {
                            r.prn.forEach { p ->
                                add(buildJsonObject {
                                    put("id", p.id); put("med", p.medId); put("time", p.time.hhmm())
                                    if (p.dose != 1.0) put("dose", numberOrInt(p.dose))
                                    if (p.note.isNotEmpty()) put("note", p.note)
                                })
                            }
                        }
                    }
                }
            }
        }
        putJsonArray("bp") {
            s.bp.forEach { b ->
                add(buildJsonObject {
                    put("id", b.id); put("date", b.date.toString()); put("time", b.time.hhmm()); put("sys", b.sys); put("dia", b.dia)
                    if (b.pulse != null) put("pulse", b.pulse) else put("pulse", JsonNull)
                    put("ctx", b.ctx); put("note", b.note)
                    if (b.source != "ręczny") put("source", b.source)
                    if (b.map != null && BpMeasurementParser.isPlausibleMap(b.sys.toDouble(), b.dia.toDouble(), b.map.toDouble())) put("map", b.map)
                    if (b.unit != "mmHg") put("unit", b.unit)
                    if (b.deviceId.isNotEmpty()) put("deviceId", b.deviceId)
                    if (b.deviceUser != null) put("deviceUser", b.deviceUser)
                    if (b.statusRaw != null) put("statusRaw", b.statusRaw)
                    if (b.clockNotSet) put("clockNotSet", true)
                    if (b.zoneId.isNotEmpty()) put("zoneId", b.zoneId)
                    if (b.rawHex.isNotEmpty()) put("rawHex", b.rawHex)
                    if (b.originKey.isNotEmpty()) put("originKey", b.originKey)
                })
            }
        }
        // tętno z zegarka tylko, gdy jest (stare kopie i osoby bez zegarka bez zmian w pliku)
        if (s.hr.isNotEmpty()) putJsonArray("hr") {
            s.hr.forEach { h ->
                add(buildJsonObject {
                    put("d", h.date.toString()); put("src", h.source); put("min", h.min); put("avg", h.avg); put("max", h.max); put("n", h.n)
                    if (h.resting != null) put("rest", h.resting)
                })
            }
        }
        if (s.watchIgnored.isNotEmpty()) putJsonArray("watchIgnored") { s.watchIgnored.forEach { add(JsonPrimitive(it)) } }
        if (s.vitals.isNotEmpty()) putJsonArray("vitals") {
            s.vitals.forEach { v ->
                add(buildJsonObject {
                    put("k", v.kind.id); put("d", v.date.toString()); put("src", v.source)
                    put("min", v.min); put("avg", v.avg); put("max", v.max); put("n", v.n)
                    if (v.low > 0) put("low", v.low)
                })
            }
        }
        putJsonArray("analyses") {
            s.analyses.forEach { a ->
                add(buildJsonObject {
                    put("id", a.id); put("date", a.date.toString()); put("title", a.title); put("text", a.text)
                    putJsonArray("excluded") { a.excluded.forEach { add(JsonPrimitive(it)) } }
                })
            }
        }
        putJsonArray("ecgs") {
            s.ecgs.forEach { e ->
                add(buildJsonObject {
                    put("id", e.id); put("date", e.date.toString()); put("time", e.time.hhmm()); put("source", e.source)
                    put("watchHr", e.watchHr); put("watchNote", e.watchNote); put("fs", e.fs); put("note", e.note)
                    put("cmvp", EcgVector.pack(e.cmv))
                    if (e.qtOnMs != null && e.qtEndMs != null) { put("qtOn", e.qtOnMs); put("qtEnd", e.qtEndMs) }
                })
            }
        }
        if (s.studies.isNotEmpty()) putJsonArray("studies") {
            s.studies.forEach { st ->
                add(buildJsonObject {
                    put("id", st.id); put("date", st.date.toString()); put("kind", st.kind.id); put("title", st.title)
                    // pola opcjonalne tylko, gdy niepuste (zasada kopii v3: wartości domyślne nie są zapisywane)
                    if (st.place.isNotEmpty()) put("place", st.place)
                    if (st.description.isNotEmpty()) put("description", st.description)
                    if (st.conclusions.isNotEmpty()) put("conclusions", st.conclusions)
                    if (st.images.isNotEmpty()) putJsonArray("images") { st.images.forEach { im -> add(buildJsonObject { put("id", im.id); put("data", im.data); if (im.caption.isNotEmpty()) put("caption", im.caption) }) } }
                })
            }
        }
        put("timerEnd", s.timerEnd); put("timerMed", s.timerMed); put("timerNote", s.timerNote)
        // sekcja tylko, gdy moduł ma dane: kopie osób, które go nie używają, wyglądają jak dotąd
        if (!s.cykl.isEmpty) put("cykl", Cykl.toJson(s.cykl))
    }

    private fun numberOrInt(d: Double): JsonPrimitive = if (d % 1.0 == 0.0 && Math.abs(d) < 1e15) JsonPrimitive(d.toLong()) else JsonPrimitive(d)

    /** Plik kopii z obwolutą, jak w poprzednich wersjach aplikacji (jedna osoba). */
    fun export(s: AppState, now: Instant = Instant.now()): String = exportAll(listOf(s), now)

    /**
     * Kopia wszystkich osób w aplikacji. `data` to pierwsza osoba (starsze wersje aplikacji wczytają tylko ją, jak dotąd),
     * a pozostałe są w `profiles`. Przy jednej osobie plik jest identyczny z dawnym.
     */
    fun exportAll(states: List<AppState>, now: Instant = Instant.now()): String = json.encodeToString(
        JsonElement.serializer(),
        buildJsonObject {
            put("app", "asystent-lekow"); put("version", 3); put("exportedAt", now.toString()); put("data", toJson(states.first()))
            if (states.size > 1) putJsonArray("profiles") { states.drop(1).forEach { add(buildJsonObject { put("data", toJson(it)) }) } }
        },
    )

    /** Wszystkie osoby z pliku kopii: pierwsza z `data`, kolejne z `profiles` (uszkodzone wpisy pomijane). */
    fun parseAll(o: JsonElement): List<AppState> {
        val first = parseState(o)
        val more = (o.obj()["profiles"].arr() ?: JsonArray(emptyList())).mapNotNull { x ->
            val d = x.obj()["data"]
            if (d is JsonObject && d["days"] is JsonObject && (d["v"].number() ?: 3.0) == 3.0) normalize(d) else null
        }.take(MAX_PROFILES - 1)
        var leftAll = Studies.MAX_ALL_CHARS
        return (listOf(first) + more).map { st ->
            val capped = Studies.capTotal(st.studies, minOf(Studies.MAX_TOTAL_CHARS, leftAll))
            leftAll = (leftAll - Studies.imageChars(capped)).coerceAtLeast(0)
            if (capped == st.studies) st else st.copy(studies = capped)
        }
    }

    fun parseAll(text: String): List<AppState> = parseAll(parseEnvelope(text))

    const val MAX_PROFILES = 8

    /**
     * Osoby do kopii: [states] to (identyfikator, stan) w kolejności aplikacji, [only] = null oznacza wszystkich, a zbiór bez żadnej
     * znanej osoby jest błędem (kopia nigdy po cichu nie rozszerza się na wszystkich). [ownerOf] zwraca właściciela dziennika cyklu osoby.
     * Powiązanie „osoba korzysta z cudzego dziennika” jest zapisywane jako „#numer” (w wynikowej liście); gdy właściciela nie ma w kopii,
     * dziennik niesie pierwsza wybrana osoba, która go używa, a pozostałe wskazują na nią (dziennik właściciela jest w pliku raz).
     */
    fun selectForExport(states: List<Pair<String, AppState>>, only: Set<String>?, ownerOf: (String) -> String, today: LocalDate): List<AppState> {
        val chosen = states.filter { only == null || it.first in only }
        require(chosen.isNotEmpty()) { "Zakres kopii nie zawiera żadnej osoby." }
        val ids = chosen.map { it.first }
        val carrier = HashMap<String, Int>()
        return chosen.mapIndexed { i, (id, st) ->
            val owner = ownerOf(id)
            var cykl = st.cykl
            var link = ""
            if (owner != id) {
                if (owner in ids) link = "#" + ids.indexOf(owner)
                else {
                    val j = carrier[owner]
                    if (j != null) link = "#$j" else { carrier[owner] = i; cykl = states.first { it.first == owner }.second.cykl }
                }
            }
            st.copy(lastBackup = today, cykl = cykl, settings = st.settings.copy(cyklFrom = link))
        }
    }

    /** Imię dla osoby dopisywanej z pliku: powtórzone (bez względu na wielkość liter) dostaje dopisek „(z pliku)”, a kolejne „(z pliku 3)” itd. */
    fun uniqueName(name: String, taken: Set<String>): String {
        val n = name.trim()
        if (n.isEmpty() || n.lowercase() !in taken) return n
        var k = 1
        var candidate = n
        while (candidate.lowercase() in taken) { k++; candidate = if (k == 2) "$n (z pliku)" else "$n (z pliku $k)" }
        return candidate
    }

    /** Stan zapisywany w pamięci aplikacji (bez obwoluty, zwarty). */
    fun serialize(s: AppState): String = compact.encodeToString(JsonElement.serializer(), toJson(s))

    // ---------- Plik z wynikami badań ----------

    data class LabsFile(val markers: List<Marker>, val labs: List<Lab>)

    fun parseLabsFile(o: JsonElement): LabsFile {
        val root = o.obj()
        val markers = root["markers"].arr().orEmpty().mapNotNull { x ->
            val m = x as? JsonObject ?: return@mapNotNull null
            val id = m["id"].str()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val name = m["name"].str()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            Marker(id, name, m["unit"].strOr(), jsFloatOrNull(m["lo"]), jsFloatOrNull(m["hi"]), (m["grp"].str()?.takeIf { it.isNotEmpty() } ?: Defaults.groupOf[id] ?: "").trim())
        }
        val labs = root["labs"].arr().orEmpty().mapNotNull { x ->
            val l = x as? JsonObject ?: return@mapNotNull null
            val marker = l["marker"].str() ?: return@mapNotNull null
            val date = l["date"].date() ?: return@mapNotNull null
            val value = l["value"].number()?.takeIf { it.isFinite() } ?: return@mapNotNull null
            Lab("i" + newId(), date, marker, value, l["note"].strOr())
        }
        return LabsFile(markers, labs)
    }
}

