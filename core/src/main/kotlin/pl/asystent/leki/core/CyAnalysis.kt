package pl.asystent.leki.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** Ocena jednego dnia: okres zapisany lub przewidywany, okno płodne, owulacja i test LH. */
data class CyDayInfo(
    val bleed: Boolean, val predBleed: Boolean, val fertility: Double, val window: Double, val level: CyLevel,
    /** Dzień z zakresu metody kalendarzowej (od 6 cykli). */
    val calendar: Boolean, val ovulation: Boolean, val lh: Boolean,
)

/** Dziennik policzony na dzień [today]. Obiekt jest niezmienny, więc ekrany liczą go raz na zmianę danych. */
class CyAnalysis(val db: CyDb, val today: LocalDate) {
    val hist = CyHistory.of(db.entries)
    val pred = CyPredict.predict(hist, db.entries, db.settings, today)
    private val lh = db.entries.filter { it.type == CyType.LH && it.result != "neg" }.map { it.date }.toHashSet()
    private val predBleed = pred.nextPeriods.flatMap { p -> (0L until hist.bleedLen).map { p.date.plusDays(it) } }.toHashSet()
    private val byDay = db.entries.groupBy { it.date }
    /** Dzień cyklu (1 = pierwszy dzień okresu); 0, gdy nie ma zapisanego początku okresu. */
    val cycleDay: Int = hist.lastStart?.let { dd(it, today) + 1 }?.takeIf { it >= 1 } ?: 0
    val figo = CyHealth.figo(hist, db.entries, db.settings, today, pred.overdueDays)
    val straw = CyHealth.straw(hist, today, db.settings.ageBand, pred.mode)
    val trend = CyHealth.trend(hist.cycles.map { it.days })

    /** Zapisy dnia; pusty [CyDay], gdy nic nie zapisano. */
    fun day(date: LocalDate): CyDay = byDay[date]?.let(CyLog::dayOf) ?: CyDay()

    fun info(date: LocalDate): CyDayInfo {
        val bleed = date in hist.bleed
        val q = minOf(1.0, pred.window[date] ?: 0.0)
        var level = CyPredict.level(q)
        // bez historii (mniej niż 3 cykle) i bez testu LH prognoza opiera się tylko na danych populacyjnych: szczyt nie jest wtedy „wysokim ryzykiem”
        if (level == CyLevel.High && hist.cycles.size < 3 && !pred.lhUsed && date >= today) level = CyLevel.Mid
        // dni z zakresu metody kalendarzowej są co najmniej „możliwe”: przy nieregularnych cyklach wytyczne nie pozwalają wskazać bezpiecznych dni
        val cal = pred.calendar; val last = hist.lastStart
        val inCal = cal != null && last != null && date >= last.plusDays(cal.from - 1L) && date <= last.plusDays(cal.to - 1L)
        if (inCal && level == CyLevel.Low && !bleed) level = CyLevel.Mid
        val lastBleed = hist.eps.lastOrNull()?.last
        return CyDayInfo(bleed, !bleed && date in predBleed && (lastBleed == null || date > lastBleed), pred.fertility[date] ?: 0.0, q, level, inCal, pred.expectedOvulation == date, date in lh)
    }

    val phase: String = run {
        val t = info(today); val since = maxOf(0, cycleDay - 1); val ov = pred.expectedOvulation
        when {
            hist.lastStart == null -> "Brak danych"
            pred.mode == CyMode.Pause -> "Prognozy wyłączone"
            t.bleed -> "Miesiączka"
            pred.overdueDays > 0 -> "Okres się spóźnia"
            pred.noForecast -> "Brak prognozy"
            pred.mode == CyMode.Hormonal -> "Antykoncepcja hormonalna"
            t.level == CyLevel.High -> "Okno płodne"
            t.level == CyLevel.Mid -> "Możliwe okno płodne"
            since >= pred.lengthMedian -> "Okres spodziewany"
            ov != null && today > ov.plusDays(1) -> "Po szacowanej owulacji"
            ov != null -> "Przed szacowaną owulacją"
            else -> "Faza cyklu niepewna"
        }
    }

    // ---------- zestawienia ----------

    /** „W oknie” = stosunek w dniu, w którym okno płodne jest co najmniej możliwe. */
    data class Intimacy(val sex: Int, val secured: Int, val pct: Int, val solo: Int, val inWindow: Int, val inWindowUnsecured: Int)
    fun intimacy(): Intimacy {
        fun days(vararg t: String) = db.entries.filter { it.type in t }.map { it.date }.distinct()
        val sex = days(CyType.SEX); val prot = days(CyType.PROT).toSet()
        val secured = sex.count { it in prot }
        val risk = sex.filter { info(it).level != CyLevel.Low }
        return Intimacy(sex.size, secured, if (sex.isEmpty()) 0 else Math.round(secured * 100.0 / sex.size).toInt(), days(CyType.SOLO, CyType.HIM).size, risk.size, risk.count { it !in prot })
    }

    data class Month(val month: YearMonth, val sex: Int, val solo: Int, val bleed: Int)
    fun months(): List<Month> {
        class Row { val sex = HashSet<LocalDate>(); val solo = HashSet<LocalDate>(); var bleed = 0 }
        val by = java.util.TreeMap<YearMonth, Row>()
        fun row(d: LocalDate) = by.getOrPut(YearMonth.from(d)) { Row() }
        for (e in db.entries) { val r = row(e.date); if (e.type == CyType.SEX) r.sex.add(e.date); if (e.type == CyType.SOLO || e.type == CyType.HIM) r.solo.add(e.date) }
        hist.bleed.forEach { row(it).bleed++ }
        return by.map { (m, r) -> Month(m, r.sex.size, r.solo.size, r.bleed) }
    }

    /** Jeden rząd na cykl: okres, okno płodne wyliczone wstecz (owulacja ≈ koniec − 14) i stosunki ([Event.day] liczony od 0). */
    data class Event(val day: Int, val prot: Boolean)
    data class Lane(val start: LocalDate, val length: Int, val open: Boolean, val bleed: Int, val win: IntRange?, val events: List<Event>, val solo: Int)
    fun lanes(): List<Lane> {
        val sex = db.entries.filter { it.type == CyType.SEX }.map { it.date }
        val prot = db.entries.filter { it.type == CyType.PROT }.map { it.date }.toSet()
        val solo = db.entries.filter { it.type == CyType.SOLO || it.type == CyType.HIM }.map { it.date }
        return hist.eps.mapNotNull { ep ->
            val length = if (ep.next != null) dd(ep.start, ep.next) else dd(ep.start, today) + 1
            if (length < 1) return@mapNotNull null            // początek okresu w przyszłości: bez rzędu
            val bleed = ep.days ?: hist.bleedLen
            val ov = length - 14; val from = maxOf(bleed, ov - 5)
            fun mine(d: LocalDate) = d >= ep.start && (ep.next == null || d < ep.next)
            Lane(ep.start, length, ep.next == null, bleed, if (ep.next != null && ov + 1 >= from) from..ov + 1 else null, sex.filter(::mine).map { Event(dd(ep.start, it), it in prot) }, solo.count(::mine))
        }
    }

    // ---------- raport tekstowy ----------

    /** Zaokrąglenie dziesiętne dokładnej wartości (jak `toFixed` w dawnym module), żeby tekst raportu się nie zmienił. */
    private fun fixed(v: Double, n: Int) = BigDecimal(v).setScale(n, RoundingMode.HALF_UP).toPlainString()

    /**
     * Tekst raportu dla lekarza lub AI. Wpisy intymne nigdy nie wpływają na treść, chyba że wybrano „Dołącz informacje o stosunkach”
     * ([withSex]; wtedy: liczba i daty stosunków oraz zabezpieczeń). Wpisów solo nie ma w raporcie nigdy.
     */
    fun brief(withSex: Boolean = false): String {
        val f = figo; val t = trend; val s = db.settings
        val l = ArrayList<String>()
        l += "# Brief cyklu (FIGO System 1 — objawy, nie przyczyny)"
        l += "Eksport: $today · wpisów: ${db.entries.count { it.type !in CyType.INTIMATE }} · startów: ${hist.starts.size}"
        l += "Wiek (pasmo): ${if (f.band == "51+") "powyżej 50" else f.band} lat · tryb prognoz: " + when (pred.mode) {
            CyMode.Normal -> "zwykły cykl"
            CyMode.Hormonal -> "antykoncepcja hormonalna (prognozy płodności wyłączone)"
            CyMode.Pause -> "ciąża, połóg lub karmienie (prognozy wyłączone)"
        }
        l += "To nie jest rozpoznanie. Normy: FIGO 2018 (częstość 24–38 d, czas ≤8 d, wahanie ≤7 d w wieku 26–41, ≤9 d w 18–25 i 42–45; po 45. roku życia regularność nie jest oceniana)."
        val health = listOf("conditions" to "Choroby", "meds" to "Leki", "tsh" to "Ostatnie TSH", "labs" to "Morfologia / ferrytyna").filter { s.health(it.first).isNotEmpty() }
        if (health.isNotEmpty()) {
            l += ""; l += "## Kontekst zdrowotny (wpisane ręcznie, rozpoznane przez lekarza)"
            health.forEach { (k, name) -> l += "- $name: ${s.health(k)}" }
        }
        l += ""; l += "## Do gabinetu"
        if (f.clinic.isEmpty()) l += "- brak czerwonych flag w dzienniku" else f.clinic.forEach { l += "- $it" }
        l += ""; l += "## Osie"
        l += "- Częstość: średnia ${f.avg} d — ${f.freq}"
        l += "- Regularność: ${f.mn}–${f.mx}, wahanie ${f.variation} d (${if (f.lim == null) "w tym wieku nie oceniana" else "próg ${f.lim}${if (f.enoughReg) "" else ", za mało cykli do oceny (od 6)"}"})"
        l += "- Czas trwania: ${if (f.bMin == null) "brak końców okresu" else "${f.bMin}–${f.bMax} d"}"
        l += "- Plamienie poza okresem: ${if (f.imb.isEmpty()) "brak powtarzających się wpisów" else f.imb.joinToString(", ")}"
        l += ""; l += "## Trend i faza przejściowa"
        l += when (t.direction) {
            CyDirection.Unknown -> "- za mało cykli na trend (od 6)"
            CyDirection.Stable -> "- bez wyraźnego trendu długości cykli"
            else -> "- Trend długości cykli (Theil–Sen): ${if (t.slope >= 0) "+" else ""}${fixed(t.slope, 1)} d na cykl; ostatnie 3 cykle średnio ${fixed(t.recent3!!, 0)} d${t.prev3?.let { ", poprzednie 3: ${fixed(it, 0)} d" } ?: ""}"
        }
        l += "- STRAW+10: ${straw.text}"
        l += ""; l += "## Cykle (start → następny start)"
        hist.cycles.forEach { c -> l += "- ${c.start} → ${c.end}: ${c.days} d${c.bleed?.let { ", krwawienie $it d" } ?: ""}" }
        if (withSex) {
            val i = intimacy()
            l += ""; l += "## Stosunki (dołączone na życzenie)"
            l += "- Liczba: ${i.sex}, z zabezpieczeniem: ${i.secured} (${i.pct}%)"
            db.entries.filter { it.type == CyType.SEX || it.type == CyType.PROT }.sortedWith(compareBy({ it.date }, { it.type }))
                .forEach { l += "- ${it.date}: ${if (it.type == CyType.SEX) "stosunek" else "zabezpieczenie"}" }
        }
        return l.joinToString("\n")
    }
}
