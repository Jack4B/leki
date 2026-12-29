package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime

/** Zmiana dawkowania widoczna w raporcie: [text] to opis z dawką („także wieczorem 1 tabl.”), [short] do podpisu na wykresie. */
data class DoseChange(val date: LocalDate, val med: Med, val text: String, val short: String)

/** Liczby i zdania wspólne dla strony „w skrócie” ([ReportSummary]) i układu oszczędnego ([ReportCompact]). Same fakty z danych, bez ocen klinicznych. */
object ReportFacts {
    /** Ile dni po zmianie dawki pomijamy przy porównaniu średnich (dni przejściowe); w zdaniu zawsze jest podana data, od której liczona jest średnia. */
    const val SETTLE_DAYS = 4L
    /** Najmniejsza liczba pomiarów po każdej stronie zmiany, żeby w ogóle podać średnie. */
    const val MIN_READINGS = 3

    class Doses(val plan: Int, val taken: Int, val skipped: Int, val missing: Int, val late: Int) {
        /** Procent przyjętych dawek; 100% tylko wtedy, gdy przyjęto wszystkie. */
        val pct: Int get() = if (plan == 0) 0 else Math.round(taken * 100.0 / plan).toInt().let { if (taken < plan && it >= 100) 99 else it }
    }

    fun doses(s: AppState, per: Period, today: LocalDate, now: LocalDateTime): Doses {
        val r = s.adherence(per.from, per.to, today, now.toLocalTime().minutes)
        return Doses(r.sumOf { it.plan }, r.sumOf { it.taken }, r.sumOf { it.skipped }, r.sumOf { it.missing }, r.sumOf { it.late })
    }

    fun bpIn(s: AppState, per: Period): List<Bp> = s.bp.filter { it.date >= per.from && it.date <= per.to }.sortedWith(bpOrder)

    /** Pomiar na progu z ustawień lub powyżej (albo bardzo wysoki, niezależnie od ustawień). */
    fun high(c: Settings, r: Bp): Boolean = r.sys >= c.hiSys || r.dia >= c.hiDia || bpVeryHigh(r)
    fun low(c: Settings, r: Bp): Boolean = !high(c, r) && (r.sys < c.loSys || r.dia < c.loDia || bpVeryLow(r))

    fun pct(a: Int, b: Int): Int = if (b <= 0) 0 else Math.round(a * 100.0 / b).toInt().let { if (a in 1 until b) it.coerceIn(1, 99) else it }

    /** „1–30 listopada 2030”, „15 października – 14 listopada 2030” albo z oboma latami. */
    fun periodText(per: Period): String {
        val a = per.from; val b = per.to
        fun dm(d: LocalDate) = "${d.dayOfMonth} ${Pl.months[d.monthValue - 1]}"
        return when {
            a == b -> "${dm(a)} ${a.year}"
            a.year == b.year && a.month == b.month -> "${a.dayOfMonth}–${dm(b)} ${b.year}"
            a.year == b.year -> "${dm(a)} – ${dm(b)} ${b.year}"
            else -> "${dm(a)} ${a.year} – ${dm(b)} ${b.year}"
        }
    }

    /** Pora dnia w zdaniu: znane nazwy odmieniamy, własne zostają w cudzysłowie. */
    fun atSlot(name: String): String = when (name.trim().lowercase()) {
        "rano" -> "rano"
        "przedpołudnie" -> "przed południem"
        "południe" -> "w południe"
        "popołudnie" -> "po południu"
        "wieczór" -> "wieczorem"
        "noc" -> "w nocy"
        "na noc" -> "na noc"
        else -> "o porze „${name.trim()}”"
    }

    /** Zmiany dawkowania, nowe i zakończone leki w okresie (do [today]), od najstarszej. */
    fun changes(s: AppState, per: Period, today: LocalDate): List<DoseChange> {
        val to = minOf(per.to, today)
        val out = ArrayList<DoseChange>()
        // leki wpisane przy zakładaniu aplikacji nie są „nowe”: nowy jest tylko lek dodany później niż pierwszy
        val firstEver = s.meds.mapNotNull { it.phases.firstOrNull()?.from }.minOrNull()
        for (m in s.meds) {
            val end = m.lastDay
            m.phases.forEachIndexed { i, p ->
                if (p.from < per.from || p.from > to || (end != null && p.from > end)) return@forEachIndexed
                if (i == 0) {
                    if (firstEver != null && p.from > firstEver) out.add(DoseChange(p.from, m, "nowy lek, " + s.phaseText(m, p), "nowy lek"))
                } else if (!m.prn) change(s, m, m.phases[i - 1], p)?.let { (t, sh) -> out.add(DoseChange(p.from, m, t, sh)) }
            }
            if (end != null && end >= per.from && end <= to && m.phases.isNotEmpty())
                out.add(DoseChange(end.plusDays(1), m, "zakończony, ostatni dzień ${shortDate(end)}", "koniec"))
        }
        return out.sortedBy { it.date }
    }

    /** Ile ostatnich dni ze zmianą leków jest podpisanych na wykresie ciśnienia. */
    const val MAX_CHANGES = 3

    /** Zmiany leków jako podpisy pionowych linii na wykresie ciśnienia; kilka zmian z jednego dnia to jeden podpis. */
    fun changeMarks(s: AppState, per: Period, today: LocalDate): List<Pair<LocalDate, String>> =
        changes(s, per, today).filter { it.date <= per.to }.groupBy { it.date }.toSortedMap().entries.toList().takeLast(MAX_CHANGES).map { (d, l) ->
            d to shortDate(d) + " " + if (l.size == 1) l[0].med.name.let { if (it.length > 22) it.take(21).trim() + "…" else it } + " " + l[0].short else "${l.size} ${plN(l.size, "zmiana", "zmiany", "zmian")} leków"
        }

    private fun change(s: AppState, m: Med, a: Phase, b: Phase): Pair<String, String>? {
        val long = ArrayList<String>(); val short = ArrayList<String>()
        for (sl in s.sortedSlots()) {
            val x = a.doses[sl.id] ?: 0.0; val y = b.doses[sl.id] ?: 0.0
            if (x == y) continue
            val at = atSlot(sl.name)
            when {
                x <= 0 -> { long.add("także $at ${num(y)} ${m.unit}"); short.add("także $at") }
                y <= 0 -> { long.add("bez dawki $at"); short.add("bez dawki $at") }
                else -> { long.add("$at ${num(y)} ${m.unit} zamiast ${num(x)}"); short.add("$at ${num(y)} zamiast ${num(x)}") }
            }
        }
        if (a.dow.toSet() != b.dow.toSet()) {
            val t = if (b.dow.toSet().size == 7) "codziennie" else "tylko " + Defaults.dowOrder.filter { it in b.dow }.joinToString(", ") { Pl.dowShort[it] }
            long.add(t); short.add(t)
        }
        if (long.isEmpty()) return null
        return long.joinToString(", ") to (short.singleOrNull() ?: "zmiana dawki")
    }

    /**
     * Średnie ciśnienie przed zmianą z dnia [date] i po niej, w granicach okresu i między sąsiednimi zmianami, żeby jedna zmiana nie mieszała się z drugą.
     * null, gdy po którejś stronie jest mniej niż [MIN_READINGS] pomiarów.
     */
    fun aroundChange(bp: List<Bp>, date: LocalDate, all: List<LocalDate>): String? {
        val prev = all.filter { it < date }.maxOrNull(); val next = all.filter { it > date }.minOrNull()
        val start = date.plusDays(SETTLE_DAYS)
        val before = bp.filter { it.date < date && (prev == null || it.date >= prev) }
        val after = bp.filter { it.date >= start && (next == null || it.date < next) }
        if (before.size < MIN_READINGS || after.size < MIN_READINGS) return null
        val a = bpStats(before); val b = bpStats(after)
        return "ciśnienie średnio ${a.s}/${a.d} przed zmianą, ${b.s}/${b.d} od ${shortDate(start)}"
    }

    class LabLast(val marker: Marker, val last: Lab, val all: List<Lab>) {
        val flag get() = labFlag(last, marker)
        val out get() = flag.isNotEmpty()
        val up get() = flag == "powyżej zakresu"
    }

    /** Ostatni wynik każdego badania do końca okresu (albo tylko z okresu, gdy tak wybrano); najpierw poza zakresem, dalej w kolejności parametrów. */
    fun labs(s: AppState, per: Period, onlyPeriod: Boolean): List<LabLast> = s.markers.mapNotNull { m ->
        val all = s.labsOf(m.id, per.to).filter { !onlyPeriod || it.date >= per.from }
        all.lastOrNull()?.let { LabLast(m, it, all) }
    }

    private val nth = listOf("", "", "drugi", "trzeci", "czwarty", "piąty")

    /** Zdanie o wyniku poza zakresem: wartość, data, zakres i to, czy powtarza się, a gdy nie, poprzedni wynik. */
    fun labFact(x: LabLast): String {
        val m = x.marker; val l = x.last
        val run = x.all.reversed().takeWhile { labFlag(it, m) == x.flag }.size
        val range = rangeText(l, m)
        val more = (if (run >= 2) ", ${nth.getOrNull(run)?.ifEmpty { null } ?: "$run."} raz z rzędu" else "") +
            (x.all.getOrNull(x.all.size - 2)?.let { ", poprzednio ${lnum(it.value)}" + if (run >= 2) "" else " (${plDate(it.date)})" } ?: "")
        return "<b>${esc(m.name)} ${lnum(l.value)}${if (m.unit.isNotEmpty()) " " + esc(m.unit) else ""}</b> (${plDate(l.date)}), ${x.flag}${if (range.isNotEmpty()) " " + esc(range) else ""}$more"
    }

    /** Mały trójkąt: poza zakresem albo na progu; kierunek mówi, w którą stronę. Czytelny także w druku czarno-białym. */
    fun tri(up: Boolean): String =
        "<svg class=\"tri\" viewBox=\"0 0 10 10\" role=\"img\" aria-label=\"${if (up) "powyżej" else "poniżej"}\"><path d=\"${if (up) "M5 1L9.5 9H.5Z" else "M5 9L9.5 1H.5Z"}\"/></svg>"

    fun lateText(min: Int): String = if (min == 60) "ponad godzinę po porze" else "ponad $min min po porze"
}

/**
 * Strona „w skrócie” (etap 5, makieta A „liczby na górze”): jedna kartka A4 dla lekarza, który ma minutę. Cztery liczby z poprzednim okresem,
 * lista najważniejszych faktów, wykres średnich dziennych ze zmianami dawek, leki i miejsce na notatki. Uwzględnia tylko sekcje wybrane do raportu.
 */
object ReportSummary {
    /** Najwięcej punktów na liście „Najważniejsze”; reszta jest dalej w raporcie. */
    const val MAX_FACTS = 8
    private const val MAX_LAB_FACTS = 4
    /** Od tylu leków wykres i wiersze tabeli są niższe, żeby strona zmieściła się na jednej kartce. */
    private const val DENSE_MEDS = 7
    /** Wysokość strony do dyspozycji i jej stałe części, w pikselach CSS (A4 z marginesami raportu, z zapasem na inną czcionkę). */
    private const val PAGE = 975
    private const val CHART = 206f
    private const val CHART_LOW = 160f

    class Tile(val value: String, val label: String, val sub: String)

    internal fun header(s: AppState, per: Period, today: LocalDate, now: LocalDateTime, part: String): String {
        val name = s.patient.ifBlank { "Raport dla lekarza" }
        return "<header class=\"sk-head\"><div><h1>${esc(name)}</h1><div>${if (s.patient.isBlank()) "" else "Raport dla lekarza, "}${esc(ReportFacts.periodText(per))}</div>" +
            (if (s.settings.reportNote.isNotBlank()) "<div>${esc(s.settings.reportNote)}</div>" else "") +
            "</div><div class=\"sk-gen\">wygenerowano ${plDate(today)}, ${now.toLocalTime().hhmm()}<br>$part</div></header>"
    }

    fun tiles(s: AppState, per: Period, today: LocalDate, now: LocalDateTime, p: ReportParts = s.settings.effectiveRp()): List<Tile> {
        val c = s.settings
        val prev = AiFacts.previous(per)
        val out = ArrayList<Tile>()
        if (p.bp) {
            val cur = ReportFacts.bpIn(s, per); val old = ReportFacts.bpIn(s, prev)
            if (cur.isNotEmpty()) {
                val st = bpStats(cur); val ps = bpStats(old)
                fun hi(l: List<Bp>) = ReportFacts.pct(l.count { ReportFacts.high(c, it) }, l.size)
                out.add(Tile("${st.s}/${st.d}", "średnie ciśnienie, mmHg", if (old.isNotEmpty()) "poprzednio ${ps.s}/${ps.d}" else "z ${st.n} ${plN(st.n, "pomiaru", "pomiarów", "pomiarów")}"))
                out.add(Tile("${hi(cur)}%", "pomiarów na progu ${c.hiSys}/${c.hiDia} lub wyżej", if (old.isNotEmpty()) "poprzednio ${hi(old)}%" else "${cur.count { ReportFacts.high(c, it) }} z ${cur.size}"))
            }
        }
        if (p.meds) {
            val d = ReportFacts.doses(s, per, today, now)
            if (d.plan > 0) {
                val o = ReportFacts.doses(s, prev, today, now)
                out.add(Tile("${d.pct}%", "przyjętych dawek", if (o.plan > 0) "poprzednio ${o.pct}%" else "${d.taken} z ${d.plan}"))
            }
        }
        if (p.labs) {
            val labs = ReportFacts.labs(s, per, p.labsPeriod)
            if (labs.isNotEmpty()) out.add(Tile("${labs.count { it.out }} z ${labs.size}", "badań poza zakresem", "ostatnie z ${plDate(labs.maxOf { it.last.date })}"))
        }
        return out
    }

    /** Punkty „Najważniejsze w tym okresie”: para (znacznik, gotowy HTML), od najpilniejszych. */
    fun facts(s: AppState, per: Period, today: LocalDate, now: LocalDateTime, p: ReportParts = s.settings.effectiveRp()): List<Pair<String, String>> {
        val c = s.settings
        val dot = "•"
        val out = ArrayList<Pair<String, String>>()
        val bp = if (p.bp) ReportFacts.bpIn(s, per) else emptyList()
        bp.filter { bpVeryHigh(it) }.let { l ->
            if (l.isNotEmpty()) l.maxWith(compareBy({ it.sys }, { it.dia })).let { m ->
                out.add(ReportFacts.tri(true) to "<b>Bardzo wysokie ciśnienie (od 180/110):</b> ${l.size} ${plN(l.size, "pomiar", "pomiary", "pomiarów")}, najwyższy ${m.sys}/${m.dia} (${shortDate(m.date)}, ${m.time.hhmm()})")
            }
        }
        bp.filter { bpVeryLow(it) && !bpVeryHigh(it) }.let { l ->
            if (l.isNotEmpty()) l.minWith(compareBy({ it.sys }, { it.dia })).let { m ->
                out.add(ReportFacts.tri(false) to "<b>Bardzo niskie ciśnienie (poniżej 90/50):</b> ${l.size} ${plN(l.size, "pomiar", "pomiary", "pomiarów")}, najniższy ${m.sys}/${m.dia} (${shortDate(m.date)}, ${m.time.hhmm()})")
            }
        }
        bp.count { it.irregularHeartbeat }.let { n -> if (n > 0) out.add(dot to "<b>${esc(BpImport.IRREGULAR_HEARTBEAT_LABEL.replaceFirstChar { it.uppercase() })}:</b> $n z ${bp.size} pomiarów") }
        if (p.labs) {
            val bad = ReportFacts.labs(s, per, p.labsPeriod).filter { it.out }.sortedByDescending { it.last.date }
            // miejsce w limicie: gdy wyników jest za dużo, ostatni wiersz mówi, ile zostało
            val shown = if (bad.size > MAX_LAB_FACTS) bad.take(MAX_LAB_FACTS - 1) else bad
            shown.forEach { out.add(ReportFacts.tri(it.up) to ReportFacts.labFact(it)) }
            if (bad.size > shown.size) out.add(dot to "Poza zakresem także: " + esc(bad.drop(shown.size).joinToString(", ") { it.marker.name }))
        }
        if (p.meds || p.plan) {
            val ch = ReportFacts.changes(s, per, today).groupBy { it.date }.toSortedMap()
            ch.entries.toList().takeLast(ReportFacts.MAX_CHANGES).forEach { (d, l) ->
                val cmp = if (d > per.to) null else ReportFacts.aroundChange(bp, d, ch.keys.toList())
                val ended = l.all { it.short == "koniec" }
                val what = l.joinToString("; ") { "<b>${esc(it.med.name)}</b>${if (it.short == "koniec") "" else " od " + shortDate(it.date)} ${esc(it.text)}" }
                out.add(dot to what + (cmp?.let { ": $it".replace("przed zmianą", if (ended) "przed odstawieniem" else "przed zmianą") } ?: ""))
            }
        }
        // zapas i terminy dotyczą dzisiejszego stanu, więc w raporcie za dawny okres nie mają sensu
        if (p.plan && per.to >= today) {
            s.lowStock(today).forEach { (m, f) -> out.add(dot to "<b>${esc(m.name)}:</b> ${esc(stockText(f, m.unit))}") }
            s.expiryAlerts(today).forEach { out.add(dot to "<b>${esc(it.med.name)}:</b> ${esc(expiryText(it))}") }
        }
        if (p.meds) {
            val d = ReportFacts.doses(s, per, today, now)
            if (d.plan > 0) {
                val parts = ArrayList<String>()
                if (d.skipped > 0) parts.add("${d.skipped} ${plN(d.skipped, "pominięta", "pominięte", "pominiętych")}")
                if (d.missing > 0) parts.add("${d.missing} bez odhaczenia")
                if (d.late > 0) parts.add("${d.late} ${plN(d.late, "przyjęta", "przyjęte", "przyjętych")} ${ReportFacts.lateText(c.lateMin)}")
                out.add(dot to "<b>Dawki:</b> " + if (parts.isEmpty()) "wszystkie zaplanowane odhaczone (${d.plan})" else parts.joinToString(", ") + " (z ${d.plan})")
            }
        }
        return if (out.size <= MAX_FACTS) out else out.take(MAX_FACTS - 1) + (dot to "i jeszcze ${out.size - MAX_FACTS + 1}: szczegóły na dalszych stronach")
    }

    internal fun tilesHtml(t: List<Tile>): String = if (t.isEmpty()) "" else
        "<div class=\"sk-tiles n${t.size}\">" + t.joinToString("") { "<div><b>${it.value}</b><span>${esc(it.label)}</span><i>${esc(it.sub)}</i></div>" } + "</div>"

    /** Leki obowiązujące w dniu [on]: kolumna na każdą używaną porę dnia (do czterech), dalej uwagi. */
    internal fun medsTable(s: AppState, per: Period, on: LocalDate, today: LocalDate, max: Int = Int.MAX_VALUE, brief: Boolean = false): String {
        val ms = s.meds.filter { it.isActive(on) }
        if (ms.isEmpty()) return ""
        val shown = ms.take(max)
        val slots = s.sortedSlots().filter { sl -> shown.any { m -> !m.prn && (m.phaseAt(on)?.doses?.get(sl.id) ?: 0.0) > 0 } }
        val wide = slots.size > 4
        val low = if (on >= today) s.lowStock(today).associate { it.first.id to it.second } else emptyMap()
        val changes = ReportFacts.changes(s, per, today).filter { it.short != "koniec" }.groupBy { it.med.id }
        val prn = dayList(per.from, per.to).flatMap { s.day(it).prn }.groupingBy { it.medId }.eachCount()
        val h = StringBuilder("<table class=\"sk-t${if (ms.size >= DENSE_MEDS) " dense" else ""}\"><thead><tr><th style=\"width:${if (brief) 34 else 28}%\">Lek</th>")
        if (wide) h.append("<th>Dawkowanie</th>") else slots.forEach { h.append("<th>${esc(it.name)} ${it.time.hour}:${"%02d".format(java.util.Locale.ROOT, it.time.minute)}</th>") }
        h.append("<th style=\"width:30%\">Uwagi</th></tr></thead><tbody>")
        for (m in shown) {
            val ph = m.phaseAt(on) ?: continue
            val notes = ArrayList<String>()
            if (m.prn) notes.add("doraźnie${if (wide) "" else " ${num(m.prnDose)} ${m.unit}"}" + (prn[m.id]?.let { ", $it ${plN(it, "raz", "razy", "razy")} w okresie" } ?: ", w okresie nieprzyjęty"))
            if (!m.prn && ph.dow.toSet().size < 7) notes.add("tylko " + Defaults.dowOrder.filter { it in ph.dow }.joinToString(", ") { Pl.dowShort[it] })
            changes[m.id]?.lastOrNull()?.let { notes.add("od ${shortDate(it.date)} ${it.short}") }
            low[m.id]?.daysLeft?.let { notes.add(if (it == 0) "zapas się skończył" else "zapas na około $it ${plN(it, "dzień", "dni", "dni")}") }
            h.append("<tr><th scope=\"row\">${esc(m.name)}${if (m.substance.isNotEmpty() && !brief) " <span>${esc(m.substance)}</span>" else ""}</th>")
            if (wide) h.append("<td>${esc(if (m.prn) "${num(m.prnDose)} ${m.unit} w razie potrzeby" else s.phaseText(m, ph).substringBefore(" ("))}</td>")
            else slots.forEach { sl ->
                val v = if (m.prn) null else ph.doses[sl.id]?.takeIf { it > 0 }
                h.append("<td>").append(if (v != null) "${num(v)} ${esc(m.unit)}" else "–").append("</td>")
            }
            h.append("<td>${esc(notes.joinToString("; "))}</td></tr>")
        }
        h.append("</tbody></table>")
        if (ms.size > shown.size) h.append("<p class=\"sk-note\">Oraz ${ms.size - shown.size} ${plN(ms.size - shown.size, "kolejny lek", "kolejne leki", "kolejnych leków")}: pełna lista na dalszych stronach.</p>")
        return h.toString()
    }

    /** Dzień, na który pokazujemy leki: koniec okresu, ale nie przyszłość. */
    internal fun medsDay(per: Period, today: LocalDate): LocalDate = maxOf(per.from, minOf(per.to, today))

    private fun dense(s: AppState, on: LocalDate) = s.meds.count { it.isActive(on) } >= DENSE_MEDS

    /**
     * Ile leków zmieści się w tabeli, żeby strona została jedną kartką z miejscem na notatki: szacunek z liczby wierszy tekstu.
     * Reszta jest na dalszych stronach (tabela mówi, ile), nic nie znika.
     */
    internal fun medsFit(s: AppState, per: Period, today: LocalDate, now: LocalDateTime): Int {
        val p = s.settings.effectiveRp(); val on = medsDay(per, today); val dense = dense(s, on)
        fun lines(chars: Int, perLine: Int) = (chars + perLine - 1) / perLine.coerceAtLeast(1)
        val facts = facts(s, per, today, now, p)
        val gap = 14; var left = PAGE - 58 - (96 + gap) - (32 + gap) - 44 // nagłówek, notatki, stopka, tytuł i nagłówek tabeli
        if (s.settings.reportNote.isNotBlank()) left -= 18 * lines(s.settings.reportNote.length, 75)
        if (tiles(s, per, today, now, p).isNotEmpty()) left -= 95 + gap
        if (facts.isNotEmpty()) left -= 24 + gap + facts.sumOf { 3 + 18 * lines(it.second.replace(Regex("<[^>]*>"), "").length, 98) }
        if (p.bp) left -= (if (dense) CHART_LOW else CHART).toInt() + 66 + gap
        var n = 0
        for (m in s.meds.filter { it.isActive(on) }) {
            val name = if (dense) lines(m.name.length, 32) else lines(m.name.length + 1 + m.substance.length, 27)
            left -= 16 * maxOf(name, 1) + if (dense) 6 else 10
            if (left < 0) break
            n++
        }
        return maxOf(n, 3)
    }

    /** Czy tabela leków na stronie „w skrócie” nie zmieściła wszystkich (wtedy pełna jest dalej). */
    internal fun medsCut(s: AppState, per: Period, today: LocalDate, now: LocalDateTime): Boolean =
        s.meds.count { it.isActive(medsDay(per, today)) } > medsFit(s, per, today, now)

    fun html(s: AppState, per: Period, today: LocalDate, now: LocalDateTime): String {
        val c = s.settings; val p = c.effectiveRp()
        val on = medsDay(per, today)
        val h = StringBuilder("<section class=\"pg1\">").append(header(s, per, today, now, "w skrócie"))
        h.append(tilesHtml(tiles(s, per, today, now, p)))
        val f = facts(s, per, today, now, p)
        if (f.isNotEmpty()) h.append("<div><h2>Najważniejsze w tym okresie</h2><ul class=\"sk-facts\">").append(f.joinToString("") { "<li><i>${it.first}</i><span>${it.second}</span></li>" }).append("</ul></div>")
        val dense = p.plan && dense(s, on)
        if (p.bp) {
            val list = ReportFacts.bpIn(s, per)
            h.append("<div class=\"fig\"><h2>Ciśnienie</h2>")
            val g = Trend.build(list, per.from, per.to, 690f, c.hiSys, c.hiDia, if (dense) CHART_LOW else CHART, fit = true, aggregate = true)
            if (g == null) h.append("<p class=\"muted\">Brak pomiarów w wybranym okresie.</p>") else {
                val marks = if (p.meds || p.plan) ReportFacts.changeMarks(s, per, today) else emptyList()
                h.append(Trend.svg(g, per.from, marks))
                h.append("<p class=\"sk-note\">Linie: średnia dnia (rozkurczowe przerywaną), pasek: zakres dnia, puste kółko: na progu ${c.hiSys}/${c.hiDia} lub wyżej.")
                if (g.gaps.isNotEmpty()) h.append(" Szare tło: brak pomiarów.")
                if (marks.isNotEmpty()) h.append(" Pionowa linia: zmiana leków.")
                h.append("</p>")
            }
            h.append("</div>")
        }
        if (p.plan) medsTable(s, per, on, today, medsFit(s, per, today, now), brief = dense).let { if (it.isNotEmpty()) h.append("<div><h2>Leki, stan na ${plDate(on)}</h2>").append(it).append("</div>") }
        h.append("<div class=\"sk-notes\"><h2>Notatki lekarza</h2><div>").append("<hr>".repeat(34)).append("</div></div>")
        val prev = AiFacts.previous(per)
        h.append("<p class=\"sk-foot\">Dane wpisał pacjent. Raport nie zawiera oceny klinicznej. „Poprzednio” to okres ${plDate(prev.from)}–${plDate(prev.to)}. Szczegóły dalej.</p>")
        return h.append("</section>").toString()
    }
}
