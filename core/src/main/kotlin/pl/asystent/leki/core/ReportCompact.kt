package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Układ oszczędny raportu (etap 5): te same dane co w pełnym, ale jeden wiersz na dzień w dwóch kolumnach, same odstępstwa od planu
 * i jedna tabela badań z małym przebiegiem. Miesiąc mieści się na jednej stronie. Opisy badań, EKG, cykl i analiza idą dalej jak w układzie pełnym.
 */
object ReportCompact {
    /** Od tylu pozycji pominięte i nieodhaczone dawki są liczone na lek, zamiast wymieniania dat. */
    const val MAX_LISTED = 15
    /** Ile ostatnich terminów badań mieści się w tabeli obok siebie. */
    const val MAX_LAB_DATES = 5

    private class Doses(val taken: Int, val due: Int)

    /** Dawki dnia liczone tak samo jak w [adherence]: dzisiejsze, których pora nie minęła, nie są brakiem. */
    private fun doses(s: AppState, d: LocalDate, today: LocalDate, nowMin: Int): Doses {
        if (d > today) return Doses(0, 0)
        val r = s.day(d)
        val items = s.scheduleFor(d).filter { !(d == today && it.slot.time.minutes > nowMin && it.key !in r.taken) }
        return Doses(items.count { it.key in r.taken }, items.size)
    }

    private fun dosesCell(x: Doses): String = when {
        x.due == 0 -> "–"
        x.taken < x.due -> "<b>${x.taken}/${x.due}</b>"
        else -> "${x.taken}/${x.due}"
    }

    fun html(s: AppState, per: Period, today: LocalDate, now: LocalDateTime): String {
        val c = s.settings; val p = c.effectiveRp()
        val h = StringBuilder()
        if (p.summary) h.append("<header class=\"sk-head small\"><b>${esc(s.patient.ifBlank { "Raport dla lekarza" })}, ${esc(ReportFacts.periodText(per))}</b><span>szczegóły</span></header>")
        else {
            h.append(ReportSummary.header(s, per, today, now, "układ oszczędny"))
            h.append(ReportSummary.tilesHtml(ReportSummary.tiles(s, per, today, now, p)))
        }
        if (!p.any) h.append("<p class=\"muted\">Nie wybrano żadnych sekcji. Zaznacz, co ma się znaleźć w raporcie.</p>")
        val long = daysBetween(per.from, per.to) + 1 > Trend.DETAIL_MAX_DAYS
        val bp = if (p.bp) ReportFacts.bpIn(s, per) else emptyList()
        if (p.bp) {
            h.append("<h2>${if (p.meds) "Ciśnienie i dawki" else "Ciśnienie"} ${if (!long) "dzień po dniu" else if (monthly(per)) "miesiąc po miesiącu" else "tydzień po tygodniu"}</h2>")
            if (bp.isEmpty()) h.append("<p class=\"muted\">Brak pomiarów w wybranym okresie.</p>")
            else h.append(if (long) periodTable(s, per, bp, p.meds, today, now) else dayTable(s, per, bp, p.meds, today, now))
        }
        if (p.bp) h.append(watch(s, per))
        val ex = deviations(s, per, bp, p, today, now)
        if (ex.isNotEmpty()) h.append("<h2>Odstępstwa, zmiany i notatki</h2><table class=\"sk-t kv\"><tbody>")
            .append(ex.joinToString("") { "<tr><th scope=\"row\">${it.first}</th><td>${it.second}</td></tr>" }).append("</tbody></table>")
        if (p.labs) h.append(labs(s, per, p.labsPeriod))
        if (p.plan) {
            val on = ReportSummary.medsDay(per, today)
            // na stronie „w skrócie” są już leki; tu tylko wtedy, gdy tamtej strony nie ma albo lista się nie zmieściła
            if (!p.summary || ReportSummary.medsCut(s, per, today, now))
                ReportSummary.medsTable(s, per, on, today).let { if (it.isNotEmpty()) h.append("<h2>Leki, stan na ${plDate(on)}</h2>").append(it) }
        }
        h.append(DoctorReport.extras(s, per, today, p))
        h.append("<p class=\"sk-note\" style=\"margin-top:12px\">Dane wpisał pacjent, raport nie zawiera oceny klinicznej. Pełna lista pomiarów z godzinami jest w aplikacji.</p>")
        return h.toString()
    }

    private fun monthly(per: Period) = daysBetween(per.from, per.to) + 1 > 190

    /** Komórka z porą dnia: jeden pomiar albo średnia z kilku („×2”); trójkąt, gdy którykolwiek był na progu lub powyżej. */
    private fun bpCell(c: Settings, l: List<Bp>): String {
        if (l.isEmpty()) return "<td>–</td>"
        val st = bpStats(l)
        val hi = l.any { ReportFacts.high(c, it) }; val lo = !hi && l.any { ReportFacts.low(c, it) }
        val v = "${st.s}/${st.d}" + if (l.size > 1) "<small> ×${l.size}</small>" else ""
        return "<td>" + (if (hi || lo) "<b>$v</b> ${ReportFacts.tri(hi)}" else v) + "</td>"
    }

    private fun dayTable(s: AppState, per: Period, bp: List<Bp>, meds: Boolean, today: LocalDate, now: LocalDateTime): String {
        val c = s.settings; val nowMin = now.toLocalTime().minutes
        val days = dayList(per.from, per.to)
        val other = bp.any { it.ctx != "rano" && it.ctx != "wieczór" }
        val pulse = bp.any { it.pulse != null }
        val by = bp.groupBy { it.date }
        fun table(z: List<LocalDate>): String {
            val t = StringBuilder("<table class=\"sk-t dd\"><thead><tr><th>Dzień</th><th>Rano</th><th>Wieczór</th>")
            if (other) t.append("<th>Inne</th>")
            if (pulse) t.append("<th>Tętno</th>")
            if (meds) t.append("<th>Leki</th>")
            t.append("</tr></thead><tbody>")
            for (d in z) {
                val l = by[d].orEmpty()
                t.append("<tr><td>${shortDate(d)}</td>").append(bpCell(c, l.filter { it.ctx == "rano" })).append(bpCell(c, l.filter { it.ctx == "wieczór" }))
                if (other) t.append(bpCell(c, l.filter { it.ctx != "rano" && it.ctx != "wieczór" }))
                if (pulse) t.append("<td>${bpStats(l).p ?: "–"}</td>")
                if (meds) t.append("<td>${dosesCell(doses(s, d, today, nowMin))}</td>")
                t.append("</tr>")
            }
            return t.append("</tbody></table>").toString()
        }
        val half = (days.size + 1) / 2
        val h = StringBuilder(if (days.size < 8) table(days) else "<div class=\"sk-two\">${table(days.take(half))}${table(days.drop(half))}</div>")
        h.append("<p class=\"sk-note\">Trójkąt: na progu ${c.hiSys}/${c.hiDia} lub wyżej (w dół: poniżej ${c.loSys}/${c.loDia}).")
        if (by.values.any { l -> l.groupBy { if (it.ctx == "rano" || it.ctx == "wieczór") it.ctx else "" }.values.any { it.size > 1 } }) h.append(" ×2: średnia z dwóch pomiarów, trójkąt dotyczy któregokolwiek z nich.")
        if (pulse) h.append(" Tętno: średnia dnia.")
        if (meds) h.append(" Leki: dawki przyjęte z zaplanowanych.")
        return h.append("</p>").toString()
    }

    private fun periodTable(s: AppState, per: Period, bp: List<Bp>, meds: Boolean, today: LocalDate, now: LocalDateTime): String {
        val c = s.settings; val monthly = monthly(per); val nowMin = now.toLocalTime().minutes
        fun key(d: LocalDate): LocalDate = if (monthly) d.withDayOfMonth(1) else d.minusDays((d.dayOfWeek.value - 1).toLong())
        val rows = bpPeriods(bp, monthly, c).associateBy { it.from }
        val adh = HashMap<LocalDate, Doses>()
        if (meds) for (d in dayList(per.from, minOf(per.to, today))) { val x = doses(s, d, today, nowMin); val o = adh[key(d)]; adh[key(d)] = Doses(x.taken + (o?.taken ?: 0), x.due + (o?.due ?: 0)) }
        val keys = (rows.keys + adh.filterValues { it.due > 0 }.keys).sorted()
        val head = listOf(if (monthly) "Miesiąc" else "Tydzień od", "Pomiarów", "Średnie", "Skurczowe", "Rozkurczowe", "Tętno", "Na progu", "Niskie") + if (meds) listOf("Dawki") else emptyList()
        val body = keys.joinToString("") { k ->
            val r = rows[k]
            "<tr><td>${if (monthly) "%02d.%04d".format(java.util.Locale.ROOT, k.monthValue, k.year) else plDate(k)}</td>" +
                (if (r == null) "<td>0</td>" + "<td>–</td>".repeat(6) else "<td>${r.n}</td><td><b>${r.sys}/${r.dia}</b>${if (r.sys >= c.hiSys || r.dia >= c.hiDia) " " + ReportFacts.tri(true) else ""}</td><td>${r.sysMin}–${r.sysMax}</td><td>${r.diaMin}–${r.diaMax}</td><td>${r.pulse ?: "–"}</td><td>${if (r.high > 0) "<b>${r.high}</b>" else "0"}</td><td>${r.low}</td>") +
                (if (meds) "<td>${(adh[k] ?: Doses(0, 0)).let { if (it.due == 0) "–" else "${it.taken}/${it.due}" }}</td>" else "") + "</tr>"
        }
        return "<table class=\"sk-t dd wide\"><thead><tr>${head.joinToString("") { "<th>$it</th>" }}</tr></thead><tbody>$body</tbody></table>" +
            "<p class=\"sk-note\">Okres dłuższy niż ${Trend.DETAIL_MAX_DAYS} dni: zestawienie ${if (monthly) "miesięczne" else "tygodniowe"}. Skurczowe i rozkurczowe: najniższe–najwyższe. Na progu: liczba pomiarów od ${c.hiSys}/${c.hiDia}, niskie: poniżej ${c.loSys}/${c.loDia}.${if (meds) " Dawki: przyjęte z zaplanowanych." else ""}</p>"
    }

    /** Dane z zegarka bez tabel i wykresów: średnie z okresu, inne parametry i spostrzeżenia. */
    private fun watch(s: AppState, per: Period): String {
        val rows = ArrayList<String>()
        HeartRate.summary(HeartRate.inPeriod(s, per)).forEach { x ->
            rows.add("<tr><th scope=\"row\">Tętno, ${esc(HeartRate.sourceLabel(x.source))}</th><td>średnio ${x.avg}/min (${x.min}–${x.max})${x.restingAvg?.let { ", spoczynkowe $it/min" } ?: ""}; ${x.days} ${plN(x.days, "dzień", "dni", "dni")}</td></tr>")
        }
        Vitals.summary(Vitals.inPeriod(s, per)).forEach { x -> rows.add("<tr><th scope=\"row\">${esc(x.kind.label)}, ${esc(HeartRate.sourceLabel(x.source))}</th><td>${esc(Vitals.line(x))}</td></tr>") }
        if (rows.isEmpty()) return ""
        WatchAnalysis.findings(s, per.to).filter { it.note }.forEach { rows.add("<tr><th scope=\"row\">${esc(it.title)}</th><td>${esc(it.text)}</td></tr>") }
        return "<h2>Z zegarka</h2><table class=\"sk-t kv\"><tbody>${rows.joinToString("")}</tbody></table><p class=\"sk-note\">Dane orientacyjne z czujnika na nadgarstku.</p>"
    }

    private class Miss(val d: LocalDate, val med: Med, val slot: Slot, val reason: String, val note: String)

    /** Wiersze (nagłówek, gotowy HTML) sekcji „Odstępstwa, zmiany i notatki”; tylko to, co odbiega od planu. */
    private fun deviations(s: AppState, per: Period, bp: List<Bp>, p: ReportParts, today: LocalDate, now: LocalDateTime): List<Pair<String, String>> {
        val c = s.settings; val out = ArrayList<Pair<String, String>>()
        fun point(r: Bp) = "${shortDate(r.date)} ${r.time.hhmm()} <b>${r.sys}/${r.dia}</b>"
        fun points(l: List<Bp>) = l.take(12).joinToString(", ") { point(it) } + if (l.size > 12) " i jeszcze ${l.size - 12}" else ""
        bp.filter { bpVeryHigh(it) }.let { if (it.isNotEmpty()) out.add("Bardzo wysokie (od 180/110)" to points(it)) }
        bp.filter { bpVeryLow(it) && !bpVeryHigh(it) }.let { if (it.isNotEmpty()) out.add("Bardzo niskie (poniżej 90/50)" to points(it)) }
        bp.filter { it.irregularHeartbeat }.let { if (it.isNotEmpty()) out.add(esc(BpImport.IRREGULAR_HEARTBEAT_LABEL.replaceFirstChar { it.uppercase() }) to points(it)) }
        val days = dayList(per.from, minOf(per.to, today))
        if (p.meds) {
            val nowMin = now.toLocalTime().minutes
            val skipped = ArrayList<Miss>(); val missing = ArrayList<Miss>(); val late = ArrayList<Miss>()
            for (d in days) {
                val r = s.day(d)
                for (x in s.scheduleFor(d)) {
                    val on = x.key in r.taken
                    if (d == today && x.slot.time.minutes > nowMin && !on) continue
                    val sk = r.skipped[x.key]
                    if (on) r.times[x.key]?.let { if (c.lateMin > 0 && doseOffset(it.minutes, x.slot.time.minutes) > c.lateMin) late.add(Miss(d, x.med, x.slot, it.hhmm(), "")) }
                    else if (sk != null) skipped.add(Miss(d, x.med, x.slot, sk.reason, sk.note))
                    else missing.add(Miss(d, x.med, x.slot, "", ""))
                }
            }
            fun counts(l: List<Miss>) = l.groupBy { it.med.id }.values.sortedByDescending { it.size }.joinToString(", ") { "${esc(it[0].med.name)} ${it.size} ${plN(it.size, "raz", "razy", "razy")}" }
            fun list(l: List<Miss>): String = if (l.size > MAX_LISTED) l.groupBy { it.med.id }.values.sortedByDescending { it.size }.joinToString("; ") { g ->
                val why = g.filter { it.reason.isNotEmpty() }.groupingBy { it.reason }.eachCount().entries.sortedByDescending { it.value }
                "${esc(g[0].med.name)}: ${g.size} ${plN(g.size, "raz", "razy", "razy")}" + if (why.isNotEmpty()) " (" + why.joinToString(", ") { esc(it.key) + " " + it.value } + ")" else ""
            } else l.groupBy { it.reason }.entries.joinToString("; ") { (why, g) ->
                (if (why.isNotBlank()) esc(why) + ": " else "") + g.joinToString(", ") { m -> "${shortDate(m.d)} ${esc(m.med.name)} (${esc(m.slot.name.lowercase() + if (m.note.isNotBlank()) ", " + m.note else "")})" }
            }
            if (skipped.isNotEmpty()) out.add("Pominięte (${skipped.size})" to list(skipped))
            if (missing.isNotEmpty()) out.add("Bez odhaczenia (${missing.size})" to list(missing))
            if (late.isNotEmpty()) out.add("${ReportFacts.lateText(c.lateMin).replaceFirstChar { it.uppercase() }} (${late.size})" to counts(late))
            val prn = days.flatMap { d -> s.day(d).prn.map { d to it } }.groupBy { it.second.medId }
            prn.forEach { (id, l) ->
                val m = s.med(id)
                val txt = if (l.size > MAX_LISTED) "${l.size} ${plN(l.size, "raz", "razy", "razy")}, razem ${num(l.sumOf { it.second.dose })} ${esc(m?.unit ?: "tabl.")}"
                else l.groupBy { it.second.dose to it.second.note }.entries.joinToString("; ") { (k, g) -> // ta sama dawka i powód: raz, potem same terminy
                    "${num(k.first)} ${esc(m?.unit ?: "tabl.")}${if (k.second.isNotBlank()) ", " + esc(k.second) else ""}: " + g.joinToString(", ") { (d, x) -> "${shortDate(d)} ${x.time.hhmm()}" }
                }
                out.add("${esc(m?.name ?: id)} doraźnie (${l.size})" to txt)
            }
        }
        if (p.plan || p.meds) ReportFacts.changes(s, per, today).let { l ->
            if (l.isNotEmpty()) out.add("Zmiany leków" to l.joinToString("; ") { "${shortDate(it.date)} <b>${esc(it.med.name)}</b> ${esc(it.text)}" })
        }
        if (p.meds) {
            val st = days.map { it to s.dayStats(it) }.filter { it.second.hasMmol }
            if (st.isNotEmpty()) out.add("Potas z leków" to "średnio ${num(Math.round(st.sumOf { it.second.mmolTaken } / st.size * 10) / 10.0)} z ${num(Math.round(st.sumOf { it.second.mmolPlan } / st.size * 10) / 10.0)} mmol dziennie")
            val wat = days.map { s.day(it).water }.filter { it > 0 }
            if (c.waterGoal > 0 && wat.isNotEmpty()) out.add("Woda" to "średnio ${num(Math.round(wat.average() * c.glassMl / 100.0) / 10.0)} l dziennie (${wat.size} ${plN(wat.size, "dzień", "dni", "dni")} z wpisem)")
        }
        val notes = (bp.filter { it.note.isNotBlank() }.map { it.date to it.note } + if (p.meds) days.map { it to s.day(it).note }.filter { it.second.isNotBlank() } else emptyList()).sortedBy { it.first }
        if (notes.isNotEmpty()) out.add("Notatki" to notes.joinToString("; ") { "${shortDate(it.first)} ${esc(it.second)}" })
        if (p.events) s.events.filter { it.date >= per.from && it.date <= per.to }.sortedBy { it.date }.let { l ->
            if (l.isNotEmpty()) out.add("Kontrole i wyniki" to l.joinToString("; ") { e ->
                "${shortDate(e.date)} ${esc(e.title)}" + if (e.field.isNotEmpty()) ", ${esc(e.field)}: " + (s.eventResult(e)?.takeIf { it.isNotEmpty() }?.let { "<b>${esc(it)}</b>" } ?: "brak wyniku") else ""
            })
        }
        return out
    }

    /** Badania: jeden wiersz na parametr, kolumny to ostatnie terminy, na końcu mały przebieg z prostokątem zakresu. */
    private fun labs(s: AppState, per: Period, onlyPeriod: Boolean): String {
        val all = ReportFacts.labs(s, per, onlyPeriod)
        if (all.isEmpty()) return ""
        val dates = all.flatMap { x -> x.all.map { it.date } }.distinct().sorted().takeLast(MAX_LAB_DATES)
        val (inTable, older) = all.partition { x -> x.all.any { it.date in dates } }
        val spark = inTable.any { it.all.size > 1 }
        fun value(x: ReportFacts.LabLast, l: Lab): String = labFlag(l, x.marker).let { f -> if (f.isEmpty()) lnum(l.value) else "<b>${lnum(l.value)}</b> ${ReportFacts.tri(f == "powyżej zakresu")}" }
        val h = StringBuilder("<h2>Badania${if (onlyPeriod) " z wybranego okresu" else ", ostatnie wyniki"}</h2>")
        h.append("<table class=\"sk-t dd wide\"><thead><tr><th>Badanie</th><th>Zakres</th>").append(dates.joinToString("") { "<th>${shortDate(it)}.${"%02d".format(java.util.Locale.ROOT, it.year % 100)}</th>" })
        if (spark) h.append("<th>Przebieg</th>")
        h.append("</tr></thead><tbody>")
        for (x in inTable) {
            val by = x.all.associateBy { it.date }
            h.append("<tr><th scope=\"row\">${esc(x.marker.name)} <span>${esc(x.marker.unit)}</span></th><td>${esc(rangeText(x.last, x.marker).ifEmpty { "–" })}</td>")
            dates.forEach { d -> h.append("<td>").append(by[d]?.let { value(x, it) } ?: "–").append("</td>") }
            if (spark) h.append("<td>").append(if (x.all.size > 1) sparkline(x) else "").append("</td>")
            h.append("</tr>")
        }
        h.append("</tbody></table>")
        if (older.isNotEmpty()) h.append("<p class=\"sk-note\">Wcześniejsze: ").append(older.sortedByDescending { it.last.date }.joinToString("; ") { "${esc(it.marker.name)} ${value(it, it.last)} ${esc(it.marker.unit)} (${plDate(it.last.date)})" }).append(".</p>")
        val notes = all.flatMap { x -> x.all.filter { it.date in dates && it.note.isNotBlank() }.map { x to it } }
        if (notes.isNotEmpty()) h.append("<p class=\"sk-note\">Uwagi: ").append(notes.joinToString("; ") { (x, l) -> "${esc(x.marker.name)} ${shortDate(l.date)}: ${esc(l.note)}" }).append(".</p>")
        h.append("<p class=\"sk-note\">Trójkąt w górę: powyżej zakresu, w dół: poniżej.${if (spark) " Prostokąt w przebiegu: zakres." else ""} Zakresy pochodzą z laboratorium lub są orientacyjne.</p>")
        return h.toString()
    }

    private fun f1(v: Double) = "%.1f".format(java.util.Locale.ROOT, v)

    private fun sparkline(x: ReportFacts.LabLast): String {
        val w = 92.0; val hh = 16.0
        val l = x.all.takeLast(12)
        val lo = x.last.lo ?: x.marker.lo.takeIf { x.last.hi == null }; val hi = x.last.hi ?: x.marker.hi.takeIf { x.last.lo == null }
        val vals = l.map { it.value } + listOfNotNull(lo, hi)
        val a = vals.min(); val r = (vals.max() - a).takeIf { it > 0 } ?: 1.0
        val span = daysBetween(l.first().date, l.last().date).coerceAtLeast(1)
        fun px(d: LocalDate) = 4 + daysBetween(l.first().date, d).toDouble() / span * (w - 8)
        fun py(v: Double) = hh - 3.5 - (v - a) / r * (hh - 7)
        val sb = StringBuilder("<svg class=\"spark\" viewBox=\"0 0 92 16\" aria-hidden=\"true\">")
        if (lo != null || hi != null) {
            val top = hi?.let { py(it) } ?: 1.0; val bot = lo?.let { py(it) } ?: (hh - 1)
            sb.append("<rect x=\"0.5\" y=\"${f1(top)}\" width=\"91\" height=\"${f1((bot - top).coerceAtLeast(0.5))}\"/>")
        }
        sb.append("<polyline points=\"${l.joinToString(" ") { "${f1(px(it.date))},${f1(py(it.value))}" }}\"/>")
        l.forEach { sb.append("<circle${if (labFlag(it, x.marker).isNotEmpty()) " class=\"out\"" else ""} cx=\"${f1(px(it.date))}\" cy=\"${f1(py(it.value))}\" r=\"2.4\"/>") }
        return sb.append("</svg>").toString()
    }
}
