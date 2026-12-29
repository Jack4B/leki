package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().take(8)

/** Zmiany stanu aplikacji jako czyste funkcje (łatwe do przetestowania). */

// ---------- Dzień: odhaczanie dawek, woda, notatka ----------

fun nowMillis(now: LocalDateTime): Long = now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Od tylu minut po porze aplikacja pyta, czy dawka była wzięta o czasie, czy dopiero teraz (wcześniej to praktycznie ta sama godzina). */
const val ON_TIME_AFTER_MIN = 15

/** Czy przy odhaczaniu dawki z pory [slotTime] warto zaproponować „O czasie” obok „Teraz” (tylko dziś; dni minione i tak zapisują porę z planu). */
fun offerOnTime(d: LocalDate, slotTime: LocalTime, today: LocalDate, now: LocalTime): Boolean = d == today && now.minutes - slotTime.minutes >= ON_TIME_AFTER_MIN

/** Godzina przyjęcia do zapisu: pora z planu dla dni minionych i dla [onTime] (ale nie później niż teraz), inaczej bieżąca. */
private fun takenAt(d: LocalDate, slotTime: LocalTime, today: LocalDate, now: LocalDateTime, onTime: Boolean): LocalTime {
    val t = now.toLocalTime().withSecond(0).withNano(0)
    return if (d != today) slotTime else if (onTime) minOf(slotTime, t) else t
}

/**
 * Odhacza lub cofa dawkę. [onTime]: dawka była wzięta o porze z planu, tylko nie została wtedy zaznaczona. Dla dzisiejszej dawki leku ze stoperem
 * uruchamia odliczanie od godziny przyjęcia (gdy czas już minął, nie uruchamia). Przyszłych dni nie wolno odhaczać (sprawdza interfejs).
 */
fun AppState.toggleDose(d: LocalDate, key: String, today: LocalDate, now: LocalDateTime, onTime: Boolean = false): AppState {
    val item = scheduleFor(d).firstOrNull { it.key == key } ?: return this
    val r = day(d)
    if (key in r.taken) return updateDay(d) { it.copy(taken = it.taken - key, times = it.times - key) }
    val t = takenAt(d, item.slot.time, today, now, onTime)
    var next = updateDay(d) { it.copy(taken = it.taken + key, times = it.times + (key to t), skipped = it.skipped - key) }
    if (item.med.timerMin > 0 && d == today) {
        val end = nowMillis(if (onTime) d.atTime(t) else now) + item.med.timerMin * 60_000L
        if (end > nowMillis(now)) next = next.copy(timerEnd = end, timerMed = item.med.name, timerNote = item.med.note)
    }
    return next
}

/** Odhacza dawki dnia, które są już po porze i nie zostały świadomie pominięte (pominięcie z powodem zostaje, a dawki z późniejszych pór dziś nie są ruszane). Godzina przyjęcia to pora z planu: jedna bieżąca godzina dla dawek z całego dnia nic by nie znaczyła. */
fun AppState.markAll(d: LocalDate, today: LocalDate, now: LocalDateTime): AppState {
    var s = this
    for (x in scheduleFor(d)) if (x.key !in s.day(d).taken && x.key !in s.day(d).skipped && !(d == today && x.slot.time.minutes > now.hour * 60 + now.minute)) {
        if (s.med(x.med.id)?.emptyOn != null) continue   // poprzednia dawka zużyła resztę zapasu
        s = s.updateDay(d) { it.copy(taken = it.taken + x.key, times = it.times + (x.key to x.slot.time), skipped = it.skipped) }
    }
    return s
}

/** Dawki z pory [slotId] w dniu [d], które nie są ani odhaczone, ani pominięte (to, o czym przypomina powiadomienie). */
fun AppState.openDoses(d: LocalDate, slotId: String): List<Item> {
    val r = day(d)
    return scheduleFor(d).filter { it.slot.id == slotId && it.key !in r.taken && it.key !in r.skipped }
}

/**
 * Odhacza jednym ruchem wszystkie jeszcze otwarte dawki pory (przycisk „Wzięte” w powiadomieniu), tak jak ręczne odhaczenie: godzina przyjęcia to teraz
 * (dla dzisiaj) albo pora z planu (dni minione i [onTime]), a lek ze stoperem uruchamia odliczanie.
 */
fun AppState.markSlot(d: LocalDate, slotId: String, today: LocalDate, now: LocalDateTime, onTime: Boolean = false): AppState {
    var s = this
    for (x in openDoses(d, slotId)) s = s.toggleDose(d, x.key, today, now, onTime)
    return s
}

/** Cofa odhaczenie dawek o podanych kluczach (przycisk „Cofnij” po „Wzięte”): zdejmuje odhaczenie i godzinę; stoper zostaje zatrzymany przez [clearTimer] po stronie wywołującego. */
fun AppState.unmarkDoses(d: LocalDate, keys: Collection<String>): AppState =
    if (keys.isEmpty()) this else updateDay(d) { it.copy(taken = it.taken - keys.toSet(), times = it.times - keys.toSet()) }

fun AppState.setDoseTime(d: LocalDate, key: String, t: LocalTime): AppState = updateDay(d) { it.copy(times = it.times + (key to t)) }

fun AppState.skipDose(d: LocalDate, key: String, reason: String, note: String): AppState = updateDay(d) {
    it.copy(skipped = it.skipped + (key to Skipped(reason.ifEmpty { "Bez podania powodu" }, note.trim())), taken = it.taken - key, times = it.times - key)
}

fun AppState.clearSkip(d: LocalDate, key: String): AppState = updateDay(d) { it.copy(skipped = it.skipped - key) }

fun AppState.setWater(d: LocalDate, n: Int): AppState = updateDay(d) { it.copy(water = (if (it.water == n) n - 1 else n).coerceAtLeast(0)) }

/** Zmienia liczbę wypitych szklanek o [delta] (np. −1 / +1), w granicach 0..[maxGlasses]. */
fun AppState.stepWater(d: LocalDate, delta: Int, maxGlasses: Int = 40): AppState =
    updateDay(d) { it.copy(water = (it.water + delta).coerceIn(0, maxGlasses)) }

fun AppState.setDayNote(d: LocalDate, text: String): AppState = updateDay(d) { it.copy(note = text) }

fun AppState.resetDay(d: LocalDate): AppState = copy(days = days - d).syncEmptied()

/** Wynik wpisany w dniu kontroli trafia też do dziennika badań (id wyniku: "ev:<id kontroli>"). */
fun AppState.setEventResult(eventId: String, text: String): AppState {
    val e = event(eventId) ?: return this
    // wynik tego parametru z tego dnia jest już w dzienniku badań: to on jest źródłem, a kontrola tylko go pokazuje (zmiana wyniku: w Badaniach)
    if (hasOtherLab(e)) return this
    val t = text.trim()
    var s = updateDay(e.date) { it.copy(results = if (t.isEmpty()) it.results - eventId else it.results + (eventId to t)) }
    s = s.copy(labs = s.labs.filter { it.id != "ev:$eventId" })
    if (e.marker.isNotEmpty() && !s.hasOtherLab(e)) parseNum(t)?.let { n -> s = s.copy(labs = s.labs + Lab("ev:$eventId", e.date, e.marker, n, e.title)) }
    return s
}

/** Wynik tego parametru z dnia kontroli, który nie pochodzi z samej kontroli (z pliku, zdjęcia albo wpisany w Badaniach). */
fun AppState.eventLab(e: Event): Lab? =
    if (e.marker.isEmpty()) null else labs.firstOrNull { it.marker == e.marker && it.date == e.date && it.id != "ev:${e.id}" }

private fun AppState.hasOtherLab(e: Event): Boolean = eventLab(e) != null

/** Wynik kontroli: wpisany w polu kontroli albo, gdy parametr jest już w dzienniku badań z dnia kontroli, jego wartość. Null = kontrola czeka na wynik. */
fun AppState.eventResult(e: Event): String? =
    day(e.date).results[e.id]?.takeIf { it.isNotBlank() } ?: (eventLab(e) ?: labs.firstOrNull { it.id == "ev:${e.id}" })?.let { lnum(it.value) }

/**
 * Wynik z dziennika badań jest źródłem wyniku kontroli tego samego parametru i dnia: trafia do kontroli (nadpisując wpis ręczny, także nieliczbowy),
 * a wynik wpisany wcześniej w samej kontroli (`ev:<id>`) jest usuwany, żeby w dzienniku nie było dwóch wyników z jednego dnia.
 */
private fun AppState.linkLabToEvents(l: Lab): AppState {
    var s = this
    for (e in events) if (e.marker == l.marker && e.date == l.date) {
        s = s.copy(labs = s.labs.filter { it.id != "ev:${e.id}" || it.id == l.id })
        s = s.updateDay(e.date) { it.copy(results = it.results + (e.id to lnum(l.value))) }
    }
    return s
}

// ---------- Ciśnienie ----------

fun AppState.addBp(b: Bp): AppState = copy(bp = bp + b)

/** Dodaje nowy pomiar ciśnienia albo aktualizuje istniejący o tym samym [Bp.id] (zachowując originKey i pochodzenie z urządzenia). */
fun AppState.saveBp(b: Bp): AppState =
    if (bp.any { it.id == b.id }) {
        copy(bp = bp.map { old ->
            if (old.id != b.id) old
            else if (b.originKey.isEmpty() && old.originKey.isNotEmpty()) {
                val keepMap = old.map?.takeIf { BpMeasurementParser.isPlausibleMap(b.sys.toDouble(), b.dia.toDouble(), it.toDouble()) }
                b.copy(
                    source = old.source,
                    map = keepMap,
                    unit = old.unit,
                    deviceId = old.deviceId,
                    deviceUser = old.deviceUser,
                    statusRaw = old.statusRaw,
                    clockNotSet = old.clockNotSet,
                    zoneId = old.zoneId,
                    rawHex = old.rawHex,
                    originKey = old.originKey,
                )
            } else b
        })
    } else copy(bp = bp + b)

fun AppState.deleteBp(id: String): AppState = copy(bp = bp.filter { it.id != id })

/**
 * Importuje pomiary z ciśnieniomierza Braun z deduplikacją po stałym [Bp.originKey]
 * oraz (domyślnie) pominięciem prawdopodobnych duplikatów ręcznych w oknie ±2 min.
 */
fun AppState.importDeviceBp(
    measurements: List<BpMeasurement>,
    deviceId: String,
    phoneNow: LocalDateTime,
    zoneId: String = "",
    deviceClock: DeviceClock? = null,
    includeManualDuplicates: Boolean = false,
): BpImportResult {
    val prepared = BpImport.prepare(bp, measurements, deviceId, phoneNow, zoneId, deviceClock)
    val toAdd = mutableListOf<Bp>()
    var skippedOrigin = 0
    var skippedManual = 0
    var invalid = 0
    for (item in prepared) {
        val entry = item.bp
        when {
            entry == null -> invalid++
            item.duplicate == BpDupKind.ORIGIN_KEY -> skippedOrigin++
            item.duplicate == BpDupKind.MANUAL_MATCH && !includeManualDuplicates -> skippedManual++
            else -> toAdd.add(entry)
        }
    }
    return BpImportResult(
        state = if (toAdd.isEmpty()) this else copy(bp = bp + toAdd),
        added = toAdd,
        skippedOriginKey = skippedOrigin,
        skippedManualDup = skippedManual,
        invalid = invalid,
    )
}

// ---------- Badania ----------

fun AppState.saveLab(l: Lab): AppState {
    val exists = labs.any { it.id == l.id }
    var s = copy(labs = if (exists) labs.map { if (it.id == l.id) l else it } else labs + l)
    if (l.id.startsWith("ev:")) {
        val eid = l.id.removePrefix("ev:")
        s.event(eid)?.let { e -> s = s.updateDay(e.date) { it.copy(results = it.results + (eid to lnum(l.value))) } }
    } else s = s.linkLabToEvents(l)
    return s
}

fun AppState.deleteLab(id: String): AppState {
    val gone = labs.firstOrNull { it.id == id }
    var s = copy(labs = labs.filter { it.id != id })
    if (id.startsWith("ev:")) {
        val eid = id.removePrefix("ev:")
        s.event(eid)?.let { e -> s = s.updateDay(e.date) { it.copy(results = it.results - eid) } }
    } else if (gone != null) {
        // kontrola, której wynik przyszedł z usuniętego wyniku (wynik z Badań jest źródłem, więc ma tę samą wartość), znów czeka na wpis
        for (e in s.events) if (e.marker == gone.marker && e.date == gone.date && s.day(e.date).results[e.id] == lnum(gone.value) && s.labs.none { it.id == "ev:${e.id}" })
            s = s.updateDay(e.date) { it.copy(results = it.results - e.id) }
    }
    return s
}

fun AppState.markerUsed(id: String) = labs.any { it.marker == id } || events.any { it.marker == id }

fun AppState.saveMarker(m: Marker): AppState =
    if (markers.any { it.id == m.id }) copy(markers = markers.map { if (it.id == m.id) m else it }) else copy(markers = markers + m)

fun AppState.deleteMarker(id: String): AppState = copy(markers = markers.filter { it.id != id })

data class LabsMergePreview(
    val fresh: Int,
    val skipped: Int,
    val newMarkers: Int,
    val unitMismatches: List<String> = emptyList(),
)

private fun AppState.labUnitMismatchIds(f: Backup.LabsFile): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    for (m in f.markers) {
        val cur = marker(m.id) ?: continue
        if (cur.unit.isNotEmpty() && m.unit.isNotEmpty() && LabScan.normUnit(cur.unit) != LabScan.normUnit(m.unit)) {
            out[m.id] = "${cur.name} (w pliku: ${m.unit}, w aplikacji: ${cur.unit})"
        }
    }
    return out
}

fun AppState.previewLabsMerge(f: Backup.LabsFile): LabsMergePreview {
    val fileIds = f.markers.map { it.id }.toSet()
    val mismatches = labUnitMismatchIds(f)
    val fresh = f.labs.filter { l ->
        l.marker !in mismatches &&
            (marker(l.marker) != null || l.marker in fileIds) &&
            labs.none { it.marker == l.marker && it.date == l.date }
    }
    return LabsMergePreview(
        fresh = fresh.size,
        skipped = f.labs.size - fresh.size,
        newMarkers = f.markers.count { marker(it.id) == null },
        unitMismatches = mismatches.values.toList(),
    )
}

/**
 * Dołącza wyniki z pliku: zakresy odniesienia parametrów z pliku zastępują dotychczasowe, a wyniki z tym samym parametrem i dniem są pomijane.
 * Parametry o niezgodnej jednostce (np. mmol/l vs mg/dl) są pomijane, aby nie zniekształcić wykresu trendu.
 */
fun AppState.applyLabsMerge(f: Backup.LabsFile): AppState {
    var s = this
    val mismatches = labUnitMismatchIds(f)
    for (m in f.markers) {
        if (m.id in mismatches) continue
        val cur = s.marker(m.id)
        s = if (cur != null) s.saveMarker(cur.copy(lo = m.lo ?: cur.lo, hi = m.hi ?: cur.hi, unit = cur.unit.ifEmpty { m.unit }, grp = cur.grp.ifEmpty { m.grp }))
        else s.saveMarker(m)
    }
    val add = f.labs.filter { l -> l.marker !in mismatches && s.marker(l.marker) != null && s.labs.none { it.marker == l.marker && it.date == l.date } }
    return add.fold(s.copy(labs = s.labs + add)) { acc, l -> acc.linkLabToEvents(l) }
}

// ---------- Kontrole ----------

fun AppState.saveEvent(e: Event): AppState {
    val old = event(e.id)
    var s = if (old != null) copy(events = events.map { if (it.id == e.id) e else it }) else copy(events = events + e)
    // zmiana daty kontroli: wynik zapisany pod starą datą przechodzi razem z nią
    if (old != null && old.date != e.date) {
        val moved = s.day(old.date).results[e.id]
        if (moved != null) s = s.updateDay(old.date) { it.copy(results = it.results - e.id) }.updateDay(e.date) { it.copy(results = it.results + (e.id to moved)) }
    }
    // wynik wpisany wcześniej w dniu kontroli ma trafić do dziennika badań
    val res = s.day(e.date).results[e.id].orEmpty()
    var labs2 = s.labs.filter { it.id != "ev:${e.id}" }
    s = s.copy(labs = labs2)
    if (e.marker.isNotEmpty() && !s.hasOtherLab(e)) parseNum(res)?.let { n -> labs2 = labs2 + Lab("ev:${e.id}", e.date, e.marker, n, e.title) }
    s = s.copy(labs = labs2)
    // wynik tego parametru z dnia kontroli już jest w dzienniku badań: kontrola od razu go pokazuje
    return s.eventLab(e)?.let { s.linkLabToEvents(it) } ?: s
}

fun AppState.deleteEvent(id: String): AppState {
    val ev = event(id)
    val s = copy(events = events.filter { it.id != id })
    return if (ev != null && id in s.day(ev.date).results) s.updateDay(ev.date) { it.copy(results = it.results - id) } else s
}

// ---------- Pory dnia ----------

fun AppState.saveSlot(s: Slot): AppState =
    if (slots.any { it.id == s.id }) copy(slots = slots.map { if (it.id == s.id) s else it }) else copy(slots = slots + s)

fun AppState.slotUsage(id: String): Int = meds.count { m -> m.phases.any { (it.doses[id] ?: 0.0) > 0 } }

/**
 * Usuwa porę dnia: znika z planu dnia, przypomnień i prognozy zapasu. Dawki tej pory zostają w zapisanych zmianach dawkowania
 * (jako historia), więc wcześniejsze odhaczenia nadal zmniejszają zapas i są widoczne na wykresach (zob. [isPlannedDose]).
 * Edytor leku zapisuje tylko dawki istniejących pór. Zwraca null, gdy to ostatnia pora.
 */
fun AppState.deleteSlot(id: String): AppState? {
    if (slots.size <= 1) return null
    return copy(slots = slots.filter { it.id != id })
}

// ---------- Leki ----------

/** Zapisuje pojedyncze przyjęcie leku doraźnego („w razie potrzeby”). Dla dzisiejszego dnia uruchamia opcjonalny stoper. */
fun AppState.logPrnDose(
    d: LocalDate,
    medId: String,
    time: LocalTime,
    dose: Double,
    note: String = "",
    today: LocalDate = d,
    now: LocalDateTime = LocalDateTime.of(d, time),
): AppState {
    val m = med(medId) ?: return this
    if (!dose.isFinite() || dose <= 0.0 || dose > 100.0) return this
    val entry = PrnDose(id = newId(), medId = medId, time = time.withSecond(0).withNano(0), dose = dose, note = note.trim())
    var next = updateDay(d) { rec ->
        rec.copy(prn = (rec.prn + entry).sortedBy { it.time })
    }
    if (m.timerMin > 0 && d == today) {
        next = next.copy(timerEnd = nowMillis(now) + m.timerMin * 60_000L, timerMed = m.name, timerNote = m.note)
    }
    return next
}

/** Usuwa zapisane przyjęcie leku doraźnego z dnia [d]. */
fun AppState.deletePrnDose(d: LocalDate, prnId: String): AppState =
    updateDay(d) { rec -> rec.copy(prn = rec.prn.filter { it.id != prnId }) }

data class MedEdit(
    val id: String?, val name: String, val substance: String, val note: String, val unit: String,
    val timerMin: Int, val mmol: Double, val end: LocalDate?, val from: LocalDate,
    val doses: Map<String, Double>, val dow: List<Int>, val replaces: String? = null,
    /** Ile zostało w opakowaniu teraz (null = zapasu nie śledzimy). [stockEdited]: użytkownik zmienił tę liczbę (inaczej zostaje zapisany stan). */
    val stockLeft: Double? = null, val stockEdited: Boolean = false, val today: LocalDate = LocalDate.now(),
    val bpRelated: Boolean = false,
    val prn: Boolean = false,
    val prnDose: Double = 1.0,
    /** Termin ważności opakowania i ważność recepty (null = nie podano). */
    val expires: LocalDate? = null,
    val rxUntil: LocalDate? = null,
    /** Zakończ lek, gdy zapas policzy się do zera ([Med.stopEmpty]). */
    val stopEmpty: Boolean = false,
)

sealed class MedSave {
    data class Ok(val state: AppState, val message: String) : MedSave()
    data class Error(val message: String) : MedSave()
}

/**
 * Po zmianie pór dawkowania leku od [from] przenosi odhaczenia, godziny przyjęcia i pominięcia z dni [from]..[today]
 * z pór, które wypadły z planu, do pór, które do niego doszły (w kolejności pór dnia). Bez tego dzisiejsza dawka odhaczona
 * w starej porze zostaje w zapisie obok tej samej dawki odhaczonej w nowej porze. Gdy nowa pora jest już odhaczona
 * albo pominięta, stary wpis jest usuwany (to ta sama dawka). Zwraca stan i liczbę zmienionych dni.
 */
internal fun AppState.moveMarksToNewSlots(old: Med, new: Med, from: LocalDate, today: LocalDate): Pair<AppState, Int> {
    if (from > today) return this to 0
    val order = sortedSlots().map { it.id }
    fun planned(p: Phase?) = p?.doses.orEmpty().filterValues { it > 0 }.keys
    var out = this
    var n = 0
    for ((d, rec) in days) {
        if (d < from || d > today) continue
        val before = planned(old.phaseAt(d))
        val after = planned(new.phaseAt(d))
        val gone = order.filter { it in before && it !in after }
        val added = order.filter { it in after && it !in before }
        var r = rec
        for ((a, b) in gone.zip(added)) {
            val ka = Item.key(old.id, a)
            val kb = Item.key(new.id, b)
            if (ka !in r.taken && ka !in r.skipped) continue
            val bFree = kb !in r.taken && kb !in r.skipped
            var taken = r.taken - ka
            var times = r.times - ka
            var skipped = r.skipped - ka
            if (bFree) {
                if (ka in r.taken) { taken = taken + kb; r.times[ka]?.let { times = times + (kb to it) } }
                r.skipped[ka]?.let { skipped = skipped + (kb to it) }
            }
            r = r.copy(taken = taken, times = times, skipped = skipped)
        }
        if (r != rec) { out = out.copy(days = out.days + (d to r)); n++ }
    }
    return out to n
}

fun AppState.saveMed(e: MedEdit): MedSave {
    val existing = e.id?.let { med(it) }
    val name = e.name.trim()
    if (name.isEmpty()) return MedSave.Error("Wpisz nazwę leku.")
    val doses = if (e.prn) emptyMap() else e.doses.filter { (k, v) -> v > 0 && slot(k) != null }
    if (e.prn) {
        if (!e.prnDose.isFinite() || e.prnDose <= 0.0 || e.prnDose > 100.0) return MedSave.Error("Wpisz domyślną dawkę leku doraźnego (większą od 0).")
    } else {
        if (doses.isEmpty()) return MedSave.Error("Ustaw dawkę w przynajmniej jednej porze dnia.")
        if (e.dow.isEmpty()) return MedSave.Error("Wybierz przynajmniej jeden dzień tygodnia.")
    }
    val first = if (existing == null) e.from else minOf(existing.phases.first().from, e.from)
    if (e.end != null && e.end < first) return MedSave.Error("Ostatni dzień przyjmowania nie może być przed początkiem dawkowania.")
    var m = existing ?: Med(id = newId(), name = name, phases = emptyList())
    m = m.copy(
        name = name, substance = e.substance.trim(), note = e.note.trim(), unit = e.unit.trim().ifEmpty { "tabl." },
        timerMin = e.timerMin.coerceIn(0, 600), mmol = e.mmol.coerceIn(0.0, 1000.0), end = e.end,
        bpRelated = e.bpRelated, prn = e.prn, prnDose = if (e.prn) e.prnDose else 1.0,
        expires = e.expires, rxUntil = e.rxUntil, stopEmpty = e.stopEmpty && e.stockLeft != null,
    )
    m = m.upsertPhase(e.from, doses, if (e.prn) Defaults.allDow else e.dow.sorted())
    var s = if (existing == null) copy(meds = meds + m) else copy(meds = meds.map { if (it.id == m.id) m else it })
    var moved = 0
    if (existing != null) s.moveMarksToNewSlots(existing, m, e.from, e.today).let { (next, n) -> s = next; moved = n }
    // zapas: wpisana liczba oznacza stan „teraz”; bez zmiany liczby zostaje poprzedni zapis, a puste pole wyłącza śledzenie
    val stockMed = when {
        e.stockLeft == null -> m.withoutStock()
        e.stockEdited || m.stock == null -> m.withStockLeft(s, e.stockLeft, e.today)
        else -> m
    }
    if (stockMed != m) { m = stockMed; s = s.copy(meds = s.meds.map { if (it.id == m.id) m else it }) }
    s = s.syncEmptied()
    // powrót do leku po przerwie (zakończony albo skończył się zapas): dni przerwy są bez dawek, a nie z dawkami pominiętymi
    val wasUntil = existing?.lastDay
    if (wasUntil != null && wasUntil < e.today) s.med(m.id)?.takeIf { now -> !now.prn && now.lastDay.let { it == null || it >= e.today } }?.let { now ->
        val back = if (e.from > wasUntil) e.from else e.today
        val gap = wasUntil.plusDays(1)
        if (gap < back) {
            val kept = now.phases.filter { it.from < gap || it.from > back }
            m = now.copy(phases = (kept + Phase(gap, emptyMap(), Defaults.allDow) + Phase(back, doses, e.dow.sorted())).sortedBy { it.from })
            s = s.copy(meds = s.meds.map { if (it.id == m.id) m else it })
        }
    }
    var note = if (existing == null) "Dodano lek $name" else "Zapisano zmiany: $name"
    if (moved > 0) note += ". Odhaczenia przeniesione do nowej pory (dni: $moved)"
    if (e.replaces != null) {
        val old = s.med(e.replaces)
        val last = e.from.minusDays(1)
        if (old != null) {
            if (old.end == null || old.end > last) s = s.copy(meds = s.meds.map { if (it.id == old.id) it.copy(end = last) else it })
            note = "Dodano $name. ${old.name} zakończony ${plDate(last)}."
        }
    }
    return MedSave.Ok(s, note)
}

fun AppState.deletePhase(medId: String, from: LocalDate): AppState = copy(meds = meds.map { m ->
    if (m.id == medId && m.phases.size > 1) m.copy(phases = m.phases.filter { it.from != from }) else m
})

/** Usuwa lek razem z odhaczeniami i pominięciami tego leku. */
fun AppState.deleteMed(id: String): AppState {
    val prefix = "$id|"
    return copy(
        meds = meds.filter { it.id != id },
        days = days.mapValues { (_, r) ->
            r.copy(taken = r.taken.filterNot { it.startsWith(prefix) }.toSet(), times = r.times.filterKeys { !it.startsWith(prefix) }, skipped = r.skipped.filterKeys { !it.startsWith(prefix) })
        },
    )
}

// ---------- Inne ----------

/** Tekst przypomnienia o kopii zapasowej albo null, gdy nie trzeba. */
fun AppState.needBackup(today: LocalDate): String? {
    // dane do stracenia to nie tylko ciśnienie i odhaczenia, ale też leki, badania, EKG i analizy
    if (bp.isEmpty() && days.isEmpty() && meds.isEmpty() && labs.isEmpty() && ecgs.isEmpty() && studies.isEmpty() && analyses.isEmpty() && cykl.isEmpty) return null
    val lb = lastBackup ?: return if (daysBetween(created, today) >= 3) "nigdy" else null
    val n = daysBetween(lb, today)
    return if (n >= 7) "$n dni temu" else null
}

fun AppState.clearTimer(): AppState = copy(timerEnd = 0)

fun AppState.withBackupMark(today: LocalDate): AppState = copy(lastBackup = today)

// ---------- Analizy wklejone przez użytkownika ----------

fun AppState.saveAnalysis(a: Analysis): AppState =
    if (analyses.any { it.id == a.id }) copy(analyses = analyses.map { if (it.id == a.id) a else it }) else copy(analyses = analyses + a)

fun AppState.deleteAnalysis(id: String): AppState =
    copy(analyses = analyses.filter { it.id != id }, settings = if (settings.rp.analysisId == id) settings.copy(rp = settings.rp.copy(analysisId = "")) else settings)

/** Cofnięcie usunięcia analizy: wraca analiza, a jeśli była wybrana do raportu, także ten wybór. */
fun AppState.restoreAnalysis(a: Analysis, wasPicked: Boolean): AppState =
    saveAnalysis(a).let { if (wasPicked) it.copy(settings = it.settings.copy(rp = it.settings.rp.copy(analysisId = a.id))) else it }

// ---------- Badania opisowe i obrazowe ----------

/** Zapisuje badanie (pola przycięte do limitów, niepoprawne zdjęcia odrzucone); łączny limit zdjęć osoby pilnuje interfejs ([Studies.cannotAddImage]) i wczytywanie kopii. */
fun AppState.saveStudy(st: Study): AppState {
    val c = Studies.sanitize(st)
    return if (studies.any { it.id == c.id }) copy(studies = studies.map { if (it.id == c.id) c else it }) else copy(studies = studies + c)
}

/** Usuwa badanie razem z jego zdjęciami i z wyboru do raportów. */
fun AppState.deleteStudy(id: String): AppState =
    copy(studies = studies.filter { it.id != id }, settings = settings.rp.studyIds?.let { ids -> settings.copy(rp = settings.rp.copy(studyIds = ids - id)) } ?: settings)

/**
 * Cofnięcie usunięcia badania: wraca badanie, a jeśli było wybrane do raportów (wybór ręczny), także ten wybór. Null, gdy jego zdjęcia już się nie zmieszczą w limicie
 * (miejsce zajęły nowe zdjęcia; [otherPeople]: zdjęcia pozostałych osób) — wtedy interfejs mówi o tym, zamiast żeby zdjęcia zniknęły po cichu przy następnym wczytaniu.
 */
fun AppState.restoreStudy(st: Study, wasPicked: Boolean, otherPeople: Int = 0): AppState? {
    if (Studies.cannotGrow(studies, st.images.sumOf { it.data.length }, otherPeople) != null) return null
    return saveStudy(st).let { s -> if (wasPicked) s.settings.rp.studyIds?.let { ids -> s.copy(settings = s.settings.copy(rp = s.settings.rp.copy(studyIds = (ids + st.id).distinct()))) } ?: s else s }
}

// ---------- EKG z zegarka ----------

fun AppState.saveEcg(e: Ecg): AppState =
    if (ecgs.any { it.id == e.id }) copy(ecgs = ecgs.map { if (it.id == e.id) e else it }) else copy(ecgs = ecgs + e)

fun AppState.deleteEcg(id: String): AppState =
    copy(ecgs = ecgs.filter { it.id != id }, settings = settings.rp.ecgIds?.let { ids -> settings.copy(rp = settings.rp.copy(ecgIds = ids - id)) } ?: settings)
