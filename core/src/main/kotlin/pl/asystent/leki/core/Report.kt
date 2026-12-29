package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime

data class Period(val from: LocalDate, val to: LocalDate) {
    companion object {
        /** [days] = 0 oznacza cały okres od pierwszych danych. [custom] ma pierwszeństwo. */
        fun resolve(days: Int, custom: Pair<LocalDate?, LocalDate?>?, today: LocalDate, first: LocalDate): Period {
            var r = if (custom != null && (custom.first != null || custom.second != null)) Period(custom.first ?: first, custom.second ?: today)
            else if (days == 0) Period(first, today) else Period(today.minusDays((days - 1).toLong()), today)
            if (r.from > r.to) r = Period(r.to, r.from)
            return r
        }
    }
}

/** Raport dla lekarza jako dokument HTML (podgląd w aplikacji i wydruk/PDF). */
object DoctorReport {
    const val CSS = """
:root{--ink:#000;--ink-2:#222;--ink-3:#444;--line:#bdbdbd;--accent:#1E4DB7;--accent-soft:#DCE6FB;--warn:#7a4800;--danger:#B3261E;--surface:#fff;
  --mono:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace}
*{box-sizing:border-box}
body{margin:0;padding:16px;background:#fff;color:var(--ink);font:13px/1.45 system-ui,-apple-system,'Segoe UI',Roboto,sans-serif;-webkit-print-color-adjust:exact;print-color-adjust:exact}
h2.rp-title{margin:0 0 4px;font-size:19px;font-weight:650}
.rp-meta{font-size:13px;color:var(--ink-2);line-height:1.6}
h3{margin:22px 0 8px;padding-bottom:3px;border-bottom:2px solid var(--accent-soft);font-size:14px;font-weight:650;break-after:avoid}
.muted{font-size:12.5px;color:var(--ink-3)}
h3+.muted{break-after:avoid}
.tbl{overflow-x:auto}
table{width:100%;border-collapse:collapse;font-size:12.5px}
thead{display:table-header-group}
th{text-align:left;font-weight:600;color:var(--ink-2);padding:6px 6px 6px 0;border-bottom:1px solid var(--ink-3);white-space:nowrap}
td{padding:6px 6px 6px 0;border-bottom:1px solid #ddd;vertical-align:top}
tr,tbody{break-inside:avoid}
.tbl.keep{break-inside:avoid}
.num{font-family:var(--mono);font-variant-numeric:tabular-nums;white-space:nowrap}
ul{margin:0;padding-left:18px;font-size:12.5px;color:var(--ink-2)}
li{margin-bottom:6px;break-inside:avoid}
.rp-foot{margin-top:18px;font-size:11.5px;color:var(--ink-3);break-before:avoid}
.rp-sum{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:10px;margin-bottom:10px;break-inside:avoid;break-after:avoid}
.rp-sum>div{padding:8px 12px;border:1px solid var(--line);border-radius:8px;background:#fafafa}
.rp-sum b{display:block;font:600 18px var(--mono)}
.rp-sum span{font-size:11.5px;color:var(--ink-3)}
.rp-lab{margin:14px 0 4px;font-size:13px;font-weight:650;break-after:avoid}
.fig{break-inside:avoid}
.lab{margin:12px 0 6px;break-inside:avoid}
.lab-h{display:flex;justify-content:space-between;align-items:baseline;gap:10px;margin-bottom:2px;font-size:13px}
.lab-h span{font-size:12px;color:var(--ink-3);text-align:right}
.lab-n{margin:3px 0 0;font-size:11.6px;color:var(--ink-3)}
.lab-2{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:24px;break-inside:avoid}
.ecg-e{break-inside:avoid;margin-bottom:8px}
.study{margin:0 0 12px}
.study h4{break-after:avoid}
.study p{margin:3px 0 7px;line-height:1.5;overflow-wrap:anywhere}
.imgs{display:flex;flex-wrap:wrap;gap:6px;margin-top:6px}
.imgs figure{margin:0;break-inside:avoid;width:44mm}
.imgs img{display:block;width:100%;height:auto;border:1px solid var(--line);border-radius:3px}
.imgs figcaption{font-size:10.5px;color:var(--ink-3);margin-top:1px}
.legend{display:flex;flex-wrap:wrap;gap:4px 16px;font-size:12px;color:var(--ink-2);margin-bottom:6px;break-after:avoid}
.legend span{display:inline-flex;align-items:center;gap:6px}
.sw{width:10px;height:10px;border-radius:50%;display:inline-block}
.sw.sys{background:var(--accent)}
.sw.dia{border:2px solid var(--ink-3);background:#fff}
.sw.hi{background:#fff;border:2px solid var(--danger)}
.sw.evsw{width:0;height:13px;border-radius:0;border-left:1.6px solid #000}
.chart{width:100%;height:auto;display:block}
.chart .gr{stroke:#e4e4e4;stroke-width:1}
.chart .base{stroke:#b5b5b5;stroke-width:1}
.chart .gap{fill:#f3f3f3}
.chart .gaptx{fill:var(--ink-3);font:italic 10px system-ui,Roboto,sans-serif}
.chart text{font-variant-numeric:tabular-nums}
.chart .axref{fill:#8a5a00;font:700 11px system-ui,Roboto,sans-serif}
.chart .sepv{stroke:#e4e4e4;stroke-width:1}
.chart .ax{fill:var(--ink-3);font:10.5px system-ui,Roboto,sans-serif}
.chart .l-sys{fill:none;stroke:var(--accent);stroke-width:2;stroke-linejoin:round;stroke-linecap:round}
.chart .fill{fill:var(--accent-soft);opacity:.55}
.chart .p-sys.out{fill:#fff;stroke:var(--danger);stroke-width:2.4}
.chart .l-dia{fill:none;stroke:var(--ink-3);stroke-width:1.6;stroke-linejoin:round;stroke-linecap:round;stroke-dasharray:6 3}
.chart .p-sys{fill:var(--accent);stroke:#fff;stroke-width:1.5}
.chart .p-dia{fill:#fff;stroke:var(--ink-3);stroke-width:1.8}
.chart .p-dia.out{stroke:var(--danger);stroke-width:2.8}
.chart .band{fill:var(--accent-soft);opacity:.6}
.chart .nl{stroke:var(--accent);stroke-width:1;opacity:.75}
.chart .ns{stroke:var(--accent);stroke-width:1;stroke-dasharray:2 3}
.chart .nx{fill:var(--accent);font:700 11px system-ui,Roboto,sans-serif}
.chart .avgl{stroke:var(--ink-3);stroke-width:1;stroke-dasharray:5 4}
.chart .l-lab{fill:none;stroke:var(--accent);stroke-width:2;stroke-linejoin:round;stroke-linecap:round}
.chart .p-lab{fill:var(--accent);stroke:#fff;stroke-width:1.2}
.chart .p-lab.out{fill:#fff;stroke:var(--danger);stroke-width:2.2}
.chart .lead{fill:none;stroke:#b5b5b5;stroke-width:1}
.chart .tr{fill:var(--danger)}
.chart .cap{fill:var(--ink-3);font:11px system-ui,Roboto,sans-serif}
.chart .vl{fill:#000;font:700 11.5px system-ui,Roboto,sans-serif}
.chart .vt{fill:#000;font:11px system-ui,Roboto,sans-serif}
.chart .vh{fill:#000;font:700 11.5px system-ui,Roboto,sans-serif;stroke:#fff;stroke-width:3.5;paint-order:stroke;stroke-linejoin:round}
.chart .bar{fill:#fff;stroke:var(--accent);stroke-width:1.3}
.chart .bar.out{fill:#fff;stroke:var(--danger);stroke-width:2.2}
.chart .bleed{fill:var(--accent)}
.chart .zero{stroke:#555;stroke-width:1.2}
.sw.bandsw{width:22px;border-radius:0;background:#EAF0FC;border:solid var(--accent);border-width:1px 0}
.sw.barsw{height:13px;border-radius:0;background:linear-gradient(#fff 55%,var(--accent) 55%);border:1.3px solid var(--accent)}
.chart .ref{stroke:#b07000;stroke-width:1.1;stroke-dasharray:5 4;opacity:.75}
.chart .rng-sys{stroke:var(--accent);opacity:.3;stroke-linecap:round}
.chart .rng-dia{stroke:var(--ink-3);opacity:.3;stroke-linecap:round}
h4{margin:14px 0 6px;font-size:13.5px;font-weight:650}
h5{margin:10px 0 4px;font-size:12.5px;font-weight:650}
p{margin:4px 0 8px;font-size:12.5px}
.li{font-size:12.5px;margin:3px 0;color:var(--ink-2)}
blockquote{margin:6px 0;padding:4px 10px;border-left:3px solid var(--line);color:var(--ink-2);font-size:12.5px}
hr{border:0;border-top:1px solid var(--line);margin:10px 0}
code{font-family:var(--mono);font-size:12px}
pre{margin:6px 0 10px;padding:6px 10px;background:#f4f4f4;border-radius:6px;font-size:11.5px;white-space:pre-wrap;word-break:break-word}
.ai table{margin:6px 0 10px}
.co{margin:6px 0 8px;padding:7px 11px;border-radius:8px;border-left:4px solid;font-size:12.5px}
.co-urgent{background:#fdecea;border-color:#b3261e}
.co-talk{background:#fff4e0;border-color:#b07000}
.co-info{background:#eef3fd;border-color:var(--accent)}
.bd{display:inline-block;padding:0 6px;border-radius:9px;font-size:10.5px;font-weight:650;letter-spacing:.2px;border:1px solid;white-space:nowrap}
.bd-hi{background:#fdecea;color:#b3261e;border-color:#b3261e}
.bd-mid{background:#fff4e0;color:#8a5a00;border-color:#b07000}
.bd-lo{background:#eef3fd;color:var(--accent);border-color:var(--accent)}
.card{margin:10px 0;padding:2px 12px 6px;border:1px solid var(--line);border-radius:10px}
.card-urgent{border-color:#b3261e;background:#fffafa}
.card-ask{border-color:var(--accent);background:#f5f8fe}
.card-sum{background:#fafafa}
.card h4{margin-top:8px}
.sk-head{display:flex;justify-content:space-between;align-items:flex-end;gap:16px;padding-bottom:9px;border-bottom:2px solid var(--accent);color:var(--ink-3)}
.sk-head h1{margin:0 0 2px;font-size:24px;line-height:1.2;font-weight:700;color:var(--ink);overflow-wrap:anywhere}
.sk-head.small{padding-bottom:6px;align-items:baseline}
.sk-head b{color:var(--ink)}
.sk-gen{text-align:right;font-size:12px;white-space:nowrap}
h2{margin:18px 0 6px;font-size:14.5px;line-height:1.25;font-weight:700;break-after:avoid}
.pg1 h2,.sk-head+h2{margin-top:0}
.sk-head{margin-bottom:12px}
.pg1 .sk-head{margin:0}
.pg1{display:flex;flex-direction:column;gap:14px;margin-bottom:26px}
.sk-tiles{padding:0 1px;display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:10px;break-inside:avoid}
.sk-tiles.n3{grid-template-columns:repeat(3,minmax(0,1fr))}
.sk-tiles.n2{grid-template-columns:repeat(2,minmax(0,1fr))}
.sk-tiles.n1{grid-template-columns:minmax(0,1fr)}
.sk-tiles>div{padding:8px 11px 9px;border:1.2px solid var(--accent);border-radius:10px;background:#F2F6FE}
.sk-tiles b{display:block;font-size:24px;line-height:1.2;font-weight:700;letter-spacing:-.3px;font-variant-numeric:tabular-nums}
.sk-tiles span{display:block;font-size:12px;line-height:1.3}
.sk-tiles i{display:block;font-size:12px;line-height:1.35;font-style:normal;color:var(--ink-3)}
.sk-facts{list-style:none;margin:0;padding:0;color:var(--ink);font-size:12.8px;line-height:1.38}
.sk-facts li{display:grid;grid-template-columns:16px minmax(0,1fr);margin:0 0 3px;overflow-wrap:anywhere}
.sk-facts i{font-style:normal}
.tri{width:9px;height:9px;display:inline-block;vertical-align:baseline;fill:var(--danger)}
.sk-t{font-size:12.3px;line-height:1.3;font-variant-numeric:tabular-nums}
.sk-t th,.sk-t td{padding:4px 8px 4px 0;border-bottom:1px solid #C5CEDD;font-family:inherit}
.sk-t thead th{font-size:11.8px;color:var(--ink-3);border-bottom:1.5px solid #000;white-space:normal}
.sk-t tbody{break-inside:auto}
.sk-t tbody th{color:var(--ink);white-space:normal;overflow-wrap:break-word;vertical-align:top}
.sk-t tbody th span{font-weight:400;color:var(--ink-3)}
.sk-t tbody tr:last-child td,.sk-t tbody tr:last-child th{border-bottom:0}
.sk-t.dense th,.sk-t.dense td,.sk-t.dd th,.sk-t.dd td{padding-top:2.5px;padding-bottom:2.5px}
.sk-t.dd td{white-space:nowrap}
.sk-t.kv th{width:24%}
.sk-t.kv td{overflow-wrap:anywhere}
.sk-t small{font-size:10px;font-weight:400;color:var(--ink-3)}
.sk-two{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:28px}
.sk-two table{align-self:start}
.sk-note{margin:5px 0 0;font-size:11.6px;line-height:1.35;color:var(--ink-3)}
.sk-foot{margin:0;font-size:11.6px;line-height:1.35;color:var(--ink-3)}
.sk-notes{margin:0 1px;flex:1 1 auto;min-height:96px;height:150px;position:relative;overflow:hidden;padding:9px 14px 0;border:1.2px solid var(--line);border-radius:10px;break-inside:avoid}
.sk-notes h2{margin:0}
.sk-notes>div{position:absolute;left:14px;right:14px;top:27px}
.sk-notes hr{height:26px;margin:0;border:0;border-bottom:1px solid var(--line)}
.spark{display:block;width:92px;height:16px}
.spark rect{fill:var(--accent-soft);stroke:var(--line);stroke-width:.8}
.spark polyline{fill:none;stroke:var(--accent);stroke-width:1.6}
.spark circle{fill:var(--accent);stroke:var(--accent);stroke-width:1.3}
.spark .out{fill:#fff;stroke:var(--danger)}
.chart .ev{stroke:#000;stroke-width:1.3}
.chart .evtx{fill:#000;font:700 10.5px system-ui,Roboto,sans-serif;stroke:#fff;stroke-width:3.5;paint-order:stroke;stroke-linejoin:round}
body.bw{--accent:#000;--accent-soft:#e8e8e8;--danger:#000;--warn:#000;--line:#999}
.bw h3{border-bottom-color:#000}
.bw .rp-sum>div,.bw .card-sum,.bw .card-urgent,.bw .card-ask,.bw pre{background:#fff}
.bw .card-urgent{border:2px solid #000}
.bw .co{background:#fff;border-color:#000}
.bw .co-urgent{border-left-width:7px;font-weight:600}
.bw .bd{background:#fff;color:#000;border-color:#000}
.bw .bd-hi{border-width:2px;font-weight:800}
.bw pre{border:1px solid #999}
.bw .chart .fill{fill:#efefef;opacity:1}
.bw .chart .band{fill:none}
.bw .chart .nl{opacity:1}
.bw .chart .l-dia,.bw .chart .p-dia{stroke:#555}
.bw .chart .p-dia.out{stroke:#000}
.bw .chart .ref{stroke:#000;opacity:1}
.bw .chart .axref{fill:#000}
.bw .sw.bandsw{background:#fff}
.bw .chart .gap{fill:#f6f6f6}
.bw .chart .rng-sys,.bw .chart .rng-dia{stroke:#000;opacity:.22}
.bw .sw.dia{border-color:#555}
.bw .sk-tiles>div{background:#fff}
.bw .sk-t th,.bw .sk-t td{border-bottom-color:#8a8a8a}
.bw .sk-t thead th{border-bottom-color:#000}
.bw .spark rect{fill:#fff;stroke:#777}
.bw .pg1 .chart .fill{fill:none}
@media screen and (max-width:600px){.sk-tiles,.sk-tiles.n3{grid-template-columns:repeat(2,minmax(0,1fr))}.sk-two{grid-template-columns:minmax(0,1fr);gap:0}.sk-t.wide{display:block;overflow-x:auto}.sk-t.wide tbody th{white-space:nowrap}}
@media screen and (max-width:600px){.fig{overflow-x:auto}.fig .chart{min-width:600px}.lab{overflow-x:auto}.lab .chart{min-width:600px}.lab-2{grid-template-columns:minmax(0,1fr);gap:0}.lab-2 .chart{min-width:0}}
@page{size:A4;margin:14mm 12mm 16mm}
@media print{body{padding:0;font-size:12px}.pg1{margin:0;min-height:240mm;min-height:min(98vh,262mm);break-after:page}.sk-notes{height:auto}.tbl{overflow-x:visible}th{white-space:normal}td{overflow-wrap:anywhere}h4,h5{break-after:avoid}p{orphans:3;widows:3}}
"""

    /**
     * [bw]: wersja do druku czarno-białego (drukarka laserowa, [Settings.printBw]): czarne linie i obramowania zamiast kolorów i teł.
     * Wartości poza zakresem są zawsze wyróżnione kształtem (puste kółko, pusty słupek), a rozkurczowe linią przerywaną, więc wykres jest czytelny i bez koloru.
     */
    fun document(body: String, bw: Boolean = false): String =
        "<!doctype html><html lang=\"pl\"><head><meta charset=\"utf-8\"><meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:;\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><style>$CSS</style></head>" + (if (bw) "<body class=\"bw\">" else "<body>") + "$body</body></html>"

    internal fun bpSourceLabel(r: Bp): String? {
        val src = r.source.trim()
        if (src.isEmpty() || src == "ręczny") return null
        if (src == "braun") {
            return when (r.deviceUser) {
                0 -> "Braun (A)"
                1 -> "Braun (B)"
                else -> "Braun"
            }
        }
        return src
    }

    fun html(s: AppState, per: Period, today: LocalDate, now: LocalDateTime): String {
        val c = s.settings
        val P = c.effectiveRp()
        val list = s.bp.filter { it.date >= per.from && it.date <= per.to }.sortedWith(bpOrder)
        val st = bpStats(list)
        val tt = ArrayList<String>()
        if (P.bp) tt.add("ciśnienia")
        if (P.meds) tt.add("przyjmowania leków")
        val h = StringBuilder()
        h.append("<h2 class=\"rp-title\">").append(if (tt.isNotEmpty()) "Dziennik " + tt.joinToString(" i ") else if (P.labs) "Wyniki badań" else "Raport dla lekarza").append("</h2>")
        h.append("<div class=\"rp-meta\">Pacjent: <b>${esc(s.patient.ifEmpty { "bez imienia" })}</b><br>Okres: ${plDate(per.from)} do ${plDate(per.to)}")
        if (c.reportNote.isNotEmpty()) h.append("<br>").append(esc(c.reportNote))
        h.append("</div>")
        if (!P.any) h.append("<p class=\"muted\">Nie wybrano żadnych sekcji. Zaznacz, co ma się znaleźć w raporcie.</p>")

        if (P.bp) {
            h.append("<h3>Pomiary ciśnienia</h3>")
            val watch = WatchAnalysis.series(s, per.from, per.to)
            if (list.isEmpty()) h.append("<p class=\"muted\">Brak pomiarów w wybranym okresie.</p>").append(WatchAnalysis.chartsHtml(watch, per))
            else {
                h.append("<div class=\"rp-sum\"><div><b>${st.s}/${st.d}</b><span>średnie, mmHg</span></div><div><b>${st.n}</b><span>pomiarów</span></div><div><b>${st.p?.toString() ?: "brak"}</b><span>średnie tętno</span></div></div>")
                val irrCount = list.count { it.irregularHeartbeat }
                h.append("<p class=\"muted\" style=\"margin:0 0 10px\">Skurczowe ${st.minS}-${st.maxS}, rozkurczowe ${st.minD}-${st.maxD}.")
                if (st.rano.n > 0) h.append(" Rano średnio ${st.rano.s}/${st.rano.d} (${st.rano.n}).")
                if (st.wieczor.n > 0) h.append(" Wieczorem średnio ${st.wieczor.s}/${st.wieczor.d} (${st.wieczor.n}).")
                if (irrCount > 0) h.append(" <b>${esc(BpImport.IRREGULAR_HEARTBEAT_LABEL)}</b>: $irrCount z ${list.size}.")
                h.append("</p>")
                val detail = daysBetween(per.from, per.to) + 1 <= Trend.DETAIL_MAX_DAYS
                val events = if (P.meds || P.plan) ReportFacts.changeMarks(s, per, today) else emptyList()
                h.append("<div class=\"legend\"><span><i class=\"sw sys\"></i>skurczowe</span><span><i class=\"sw dia\"></i>rozkurczowe (linia przerywana)</span><span><i class=\"sw hi\"></i>na progu ${c.hiSys}/${c.hiDia} lub powyżej</span>")
                if (events.isNotEmpty()) h.append("<span><i class=\"sw evsw\"></i>zmiana leków</span>")
                h.append("<span>${ReportCharts.bpNote(per)}</span></div><div class=\"fig\">").append(ReportCharts.bp(list, per, c, events, watch.isNotEmpty())).append("</div>")
                h.append(WatchAnalysis.chartsHtml(watch, per))
                if (detail) {
                    val rowsHtml = list.map { r ->
                        val f = c.bpFlagText(r)
                        val linked = BpMedLink.find(s, r)
                        val parts = ArrayList<String>()
                        if (f.isNotEmpty()) parts.add("<b>${esc(f)}</b>")
                        bpSourceLabel(r)?.let { parts.add(esc(it)) }
                        if (r.clockNotSet) parts.add("czas przybliżony")
                        if (r.irregularHeartbeat) parts.add("<b>${esc(BpImport.IRREGULAR_HEARTBEAT_LABEL)}</b>")
                        if (linked.isNotEmpty()) parts.add(esc(BpMedLink.summaryText(linked)))
                        if (r.note.isNotEmpty()) parts.add(esc(r.note))
                        "<tr><td class=\"num\">${shortDate(r.date)}</td><td class=\"num\">${r.time.hhmm()}</td><td class=\"num\"><b>${r.sys}/${r.dia}</b></td><td class=\"num\">${r.pulse ?: ""}</td><td>${esc(r.ctx)}</td><td>${parts.joinToString(", ")}</td></tr>"
                    }
                    h.append(printTable(listOf("Data", "Godz.", "Ciśnienie", "Tętno", "Pora", "Uwagi"), rowsHtml, "margin-top:12px"))
                    h.append("<p class=\"muted\" style=\"margin:6px 0 0\">Oznaczenia orientacyjne: ${c.thresholdText()}.</p>")
                } else h.append("<p class=\"muted\" style=\"margin:6px 0 0\">Okres dłuższy niż ${Trend.DETAIL_MAX_DAYS} dni: zamiast listy pojedynczych pomiarów są średnie pod wykresem, każda kolumna to ${ReportCharts.blockText(per, watch.isNotEmpty())}. Pełne dane są w aplikacji i w kopii zapasowej. Oznaczenia orientacyjne: ${c.thresholdText()}.</p>")
            }
        }

        // tętno z zegarka (Health Connect) w części o ciśnieniu; puste, gdy w okresie nie ma danych
        if (P.bp) { h.append(HeartRate.reportHtml(s, per)); h.append(Vitals.reportHtml(s, per)); h.append(WatchAnalysis.reportHtml(s, per)) }

        if (P.labs) h.append(labsHtml(s, per, P.labsPeriod))

        class Row(val d: LocalDate, val s: DayStats, val r: DayRec)
        class Skip(val d: LocalDate, val name: String, val slot: String, val reason: String, val note: String)
        val rows = ArrayList<Row>(); val skips = ArrayList<Skip>()
        var planned = 0; var taken = 0; var fullDays = 0; var schedDays = 0; var hasM = false; var lateTaken = 0
        val nowMin = now.toLocalTime().minutes
        for (d in dayList(per.from, if (per.to < today) per.to else today)) {
            val ds = s.dayStats(d); val r = s.day(d)
            if (ds.hasMmol) hasM = true
            ds.items.forEach { x ->
                val sk = r.skipped[x.key]
                val dueItem = d < today || x.slot.time.minutes <= nowMin
                if (sk != null && x.key !in r.taken && dueItem) skips.add(Skip(d, x.med.name, x.slot.name, sk.reason, sk.note))
                val tm = r.times[x.key]
                if (x.key in r.taken && tm != null && c.lateMin > 0 && doseOffset(tm.minutes, x.slot.time.minutes) > c.lateMin) lateTaken++
            }
            if (ds.tot == 0 && r.note.isEmpty() && r.water == 0) continue
            // dzisiejsze dawki, których pora jeszcze nie minęła, nie są brakiem (tak samo liczy raport dla AI)
            val notDue = if (d == today) ds.items.count { it.slot.time.minutes > nowMin && it.key !in r.taken } else 0
            val due = ds.tot - notDue
            planned += due; taken += ds.n
            if (due > 0) { schedDays++; if (ds.n == due) fullDays++ }
            rows.add(Row(d, ds, r))
        }
        if (P.meds) {
            h.append("<h3>Przyjmowanie leków</h3>")
            if (rows.isEmpty()) h.append("<p class=\"muted\">Brak danych o lekach w wybranym okresie.</p>")
            else {
                h.append("<div class=\"rp-sum\"><div><b>$fullDays/$schedDays</b><span>dni z kompletem</span></div><div><b>$taken/$planned</b><span>przyjęte dawki</span></div><div><b>${if (planned > 0) Math.round(taken * 100.0 / planned).let { if (taken < planned && it >= 100) 99L else it } else 0}%</b><span>zgodność z planem</span></div></div>")
                h.append("<p class=\"muted\" style=\"margin:0 0 10px\">Pominięte dawki: ${skips.size}.")
                if (c.lateMin > 0) h.append(" Przyjęte po czasie (ponad ${c.lateMin} min po porze): $lateTaken.")
                h.append("</p>")
                val head = ArrayList<String>().apply { add("Data"); add("Leki"); if (hasM) add("Potas, mmol"); if (c.waterGoal > 0) add("Woda"); add("Notatka") }
                val rowsHtml = rows.map { x ->
                    val sb = StringBuilder("<tr><td class=\"num\">${shortDate(x.d)}</td><td class=\"num\">${x.s.n}/${x.s.tot}</td>")
                    if (hasM) sb.append("<td class=\"num\">").append(if (x.s.hasMmol) num(x.s.mmolTaken) + "/" + num(x.s.mmolPlan) else "").append("</td>")
                    if (c.waterGoal > 0) sb.append("<td class=\"num\">${num(x.r.water * c.glassMl / 1000.0)} l</td>")
                    sb.append("<td>${esc(x.r.note)}</td></tr>").toString()
                }
                h.append(printTable(head, rowsHtml))
            }
            if (skips.isNotEmpty()) {
                h.append("<h3>Pominięte dawki</h3>")
                h.append(printTable(listOf("Data", "Lek", "Pora", "Powód"), skips.map { x -> "<tr><td class=\"num\">${shortDate(x.d)}</td><td>${esc(x.name)}</td><td>${esc(x.slot)}</td><td>${esc(x.reason)}${if (x.note.isNotEmpty()) ", " + esc(x.note) else ""}</td></tr>" }))
            }
            val prnRows = dayList(per.from, per.to).flatMap { d ->
                s.day(d).prn.map { p ->
                    val m = s.med(p.medId)
                    val unit = m?.unit ?: "tabl."
                    "<tr><td class=\"num\">${shortDate(d)}</td><td class=\"num\">${p.time.hhmm()}</td><td>${esc(m?.name ?: p.medId)}</td><td class=\"num\">${esc(num(p.dose))} ${esc(unit)}</td><td>${esc(p.note)}</td></tr>"
                }
            }
            if (prnRows.isNotEmpty()) {
                h.append("<h3>Leki doraźne w okresie</h3>")
                h.append(printTable(listOf("Data", "Godz.", "Lek", "Dawka", "Notatka"), prnRows))
            }
        }

        val ms = s.meds.filter { it.phases.isNotEmpty() && it.phases.first().from <= per.to && it.lastDay.let { e -> e == null || e >= per.from } }
        if (P.plan && ms.isNotEmpty()) {
            h.append("<h3>Leki i dawkowanie w okresie</h3><ul>")
            ms.forEach { m ->
                val ph = m.phases.filterIndexed { i, p -> val nx = m.phases.getOrNull(i + 1); p.from <= per.to && (nx == null || nx.from > per.from) }
                h.append("<li><b>${esc(m.name)}</b>")
                if (m.substance.isNotEmpty()) h.append(" (${esc(m.substance)})")
                h.append(": ").append(ph.joinToString("; ") { "od " + shortDate(it.from) + " " + esc(s.phaseText(m, it)) })
                m.lastDay?.takeIf { it <= per.to }?.let { h.append("; zakończono ").append(plDate(it)) }
                h.append("</li>")
            }
            h.append("</ul>")
        }

        val evs = s.events.filter { it.date >= per.from && it.date <= per.to }.sortedBy { it.date }
        if (P.events && evs.isNotEmpty()) {
            h.append("<h3>Kontrole i wyniki</h3><ul>")
            evs.forEach { e ->
                val res = s.eventResult(e)
                h.append("<li>${plDate(e.date)}: ${esc(e.title)}")
                if (e.field.isNotEmpty()) h.append(". ${esc(e.field)}: ").append(if (!res.isNullOrEmpty()) "<b>${esc(res)}</b>" else "brak wyniku")
                h.append("</li>")
            }
            h.append("</ul>")
        }
        h.append(extras(s, per, today, P))
        h.append("<p class=\"rp-foot\">Wygenerowano ${plDate(today)} ${now.toLocalTime().hhmm()}. Dane wpisał pacjent, raport nie zawiera oceny klinicznej.</p>")
        return h.toString()
    }

    /** Dziennik cyklu, badania opisowe, EKG i analiza: wspólne dla układu pełnego i oszczędnego, zawsze na końcu. */
    internal fun extras(s: AppState, per: Period, today: LocalDate, P: ReportParts): String {
        val h = StringBuilder()
        if (P.cykl) Cykl.brief(s.cykl.db, today)?.let { b ->
            h.append("<h3>Dziennik cyklu (opis, bez rozpoznania)</h3>")
            CyklReport.html(s.cykl.db, today)?.let { h.append(it) }
            h.append("<ul>")
            Cykl.briefLines(b).forEach { h.append("<li>${esc(it)}</li>") }
            h.append("</ul>")
        }
        if (P.studies) {
            val pick = StudySelection.forReport(s, per, P.studyIds)
            if (pick.chosen.isNotEmpty()) {
                h.append(studiesHtml(pick.chosen.reversed(), P.studyParts))
                if (P.studyIds == null && pick.inPeriod > pick.chosen.size) h.append("<p class=\"muted\">Pokazano ${pick.chosen.size} najnowszych z ${pick.inPeriod} badań z tego okresu.</p>")
            } else if (s.studies.isNotEmpty()) h.append("<h3>Badania opisowe i obrazowe</h3><p class=\"muted\">" + (if (P.studyIds != null) "Nie wybrano badań do raportu." else "Brak badań opisowych i obrazowych w wybranym okresie.") + "</p>")
        }
        if (P.ecg) {
            val pick = EcgSelection.forReport(s, per, P.ecgIds, EcgSelection.AUTO_DOCTOR)
            if (pick.chosen.isNotEmpty()) {
                h.append(EcgReport.html(pick.chosen.reversed(), s))
                if (pick.inPeriod > pick.chosen.size) h.append("<p class=\"muted\">Pokazano ${pick.chosen.size} ${if (P.ecgIds == null) "najnowszych" else "wybranych"} z ${pick.inPeriod} zapisów EKG z tego okresu.</p>")
            } else if (s.ecgs.isNotEmpty()) h.append("<h3>EKG z zegarka</h3><p class=\"muted\">" + (if (pick.inPeriod > 0) "Nie wybrano zapisów EKG do raportu." else "Brak zapisów EKG w wybranym okresie.") + "</p>")
        }
        if (P.analysis) s.reportAnalysis()?.let { a ->
            val body = Markdown.selected(a.text, a.excluded)
            if (body.isNotBlank()) {
                h.append("<h3>Uzupełnienie: analiza lekarsko-farmaceutyczna (AI)</h3>")
                h.append("<p class=\"muted\">Tekst wygenerowany przez model AI na podstawie danych z aplikacji (analiza z dnia ${plDate(a.date)}) i dołączony przez pacjenta. To nie jest ocena lekarska ani zalecenie. Do weryfikacji przez lekarza.</p>")
                h.append("<div class=\"ai\">").append(Markdown.toHtml(body)).append("</div>")
            }
        }
        return h.toString()
    }

    /**
     * Raport według wyboru osoby ([ReportParts.summary], [ReportParts.compact]): strona „w skrócie” ([ReportSummary]), a za nią układ oszczędny
     * ([ReportCompact]) albo pełny ([html]).
     */
    fun build(s: AppState, per: Period, today: LocalDate, now: LocalDateTime): String {
        val p = s.settings.effectiveRp()
        val first = if (p.summary && p.any) ReportSummary.html(s, per, today, now) else ""
        return first + if (p.compact) ReportCompact.html(s, per, today, now) else html(s, per, today, now)
    }

    /**
     * Tabela do wydruku bez pojedynczych wierszy na stronie: nagłówek powtarza się na kolejnych stronach, wiersze są w równych grupach (tbody) po najwyżej [maxChunk],
     * których druk nie rozrywa, a krótka tabela (do [KEEP_ROWS] wierszy) jest nierozerwalna. Na ekranie wygląda jak zwykła tabela.
     */
    internal fun printTable(head: List<String>, rows: List<String>, style: String = "", maxChunk: Int = 5): String {
        val sb = StringBuilder()
        sb.append("<div class=\"tbl${if (rows.size <= KEEP_ROWS) " keep" else ""}\"><table${if (style.isNotEmpty()) " style=\"$style\"" else ""}><thead><tr>")
        head.forEach { sb.append("<th>").append(esc(it)).append("</th>") }
        sb.append("</tr></thead>")
        val k = Math.ceil(rows.size / maxChunk.toDouble()).toInt().coerceAtLeast(1)
        var i = 0
        for (g in 0 until k) {
            val n = rows.size / k + if (g < rows.size % k) 1 else 0
            sb.append("<tbody>")
            repeat(n) { sb.append(rows[i++]) }
            sb.append("</tbody>")
        }
        return sb.append("</table></div>").toString()
    }

    private const val KEEP_ROWS = 8

    /** Badania opisowe i obrazowe: opis i wnioski tak, jak je wpisała lub wczytała osoba (aplikacja niczego nie interpretuje), zdjęcia jako miniatury w rzędzie. */
    /** [parts]: opis z wnioskami, zdjęcia albo komplet; badanie, które nie ma wybranej części, zostaje z tytułem i dopiskiem, żeby nie zniknęło z raportu po cichu. */
    private fun studiesHtml(list: List<Study>, parts: StudyParts): String {
        val h = StringBuilder("<h3>Badania opisowe i obrazowe</h3>")
        h.append("<p class=\"muted\" style=\"margin:0 0 6px\">" + when (parts) {
            StudyParts.All -> "Opisy wpisała lub wczytała ze zdjęcia wyniku osoba, której dotyczy raport; aplikacja ich nie sprawdza ani nie interpretuje, a zdjęcia są pomniejszone (nie nadają się do oceny diagnostycznej)."
            StudyParts.Text -> "Opisy wpisała lub wczytała ze zdjęcia wyniku osoba, której dotyczy raport; aplikacja ich nie sprawdza ani nie interpretuje."
            StudyParts.Images -> "Zdjęcia dodała osoba, której dotyczy raport; są pomniejszone (nie nadają się do oceny diagnostycznej), a aplikacja ich nie interpretuje."
        } + "</p>")
        // puste wiersze oddzielają akapity, pojedynczy znak nowego wiersza to łamanie w akapicie
        fun paras(s: String, lead: String = "") = s.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
            .mapIndexed { i, para -> "<p>" + (if (i == 0) lead else "") + esc(para).replace("\n", "<br>") + "</p>" }.joinToString("")
        for (st in list) {
            h.append("<div class=\"study\"><h4>${plDate(st.date)}, ${esc(st.title)}")
            if (st.kind != StudyKind.Other && !st.title.contains(st.kind.label, ignoreCase = true)) h.append(" (${esc(st.kind.label)})")
            h.append("</h4>")
            if (st.place.isNotEmpty()) h.append("<p class=\"muted\" style=\"margin:0 0 4px\">${esc(st.place)}</p>")
            if (parts.text && st.description.isNotEmpty()) h.append(paras(st.description))
            if (parts.text && st.conclusions.isNotEmpty()) h.append(paras(st.conclusions, "<b>Wnioski:</b> "))
            val validImages = if (parts.images) st.images.filter { Studies.isJpegBase64(it.data) } else emptyList()
            if (parts == StudyParts.Text && st.description.isEmpty() && st.conclusions.isEmpty()) h.append("<p class=\"muted\">Badanie bez opisu.</p>")
            if (parts == StudyParts.Images && validImages.isEmpty()) h.append("<p class=\"muted\">Badanie bez zdjęć.</p>")
            if (validImages.isNotEmpty()) {
                h.append("<div class=\"imgs\">")
                validImages.forEach { im -> h.append("<figure><img src=\"data:image/jpeg;base64,${im.data}\" alt=\"${esc(im.caption.ifEmpty { st.title })}\">${if (im.caption.isNotEmpty()) "<figcaption>${esc(im.caption)}</figcaption>" else ""}</figure>") }
                h.append("</div>")
            }
            h.append("</div>")
        }
        return h.toString()
    }

    private fun labsHtml(s: AppState, per: Period, onlyPeriod: Boolean): String {
        val h = StringBuilder()
        var any = false
        val singles = ArrayList<Pair<Marker, Lab>>()
        fun head() {
            if (!any) {
                h.append("<h3>Wyniki badań</h3><p class=\"muted\" style=\"margin:0 0 6px\">${if (onlyPeriod) "Tylko wyniki z wybranego okresu." else "Wyniki z całej historii do końca okresu."} Zakresy odniesienia pochodzą z laboratorium lub są orientacyjne.</p>")
                any = true
            }
        }
        val series = ArrayList<Triple<Marker, List<Lab>, Int>>()
        for (m in s.markers) {
            val all = s.labsOf(m.id, per.to).filter { !onlyPeriod || it.date >= per.from }
            if (all.isEmpty()) continue
            val list = all.takeLast(12)
            if (list.size < 2) singles.add(m to list[0]) else series.add(Triple(m, list, all.size))
        }
        fun block(x: Triple<Marker, List<Lab>, Int>, w: Float): String {
            val (m, list, all) = x
            val norm = ReportCharts.normText(list.last(), m).let { if (it.isEmpty()) "bez zakresu odniesienia" else "norma $it" + if (ReportCharts.normChanges(list, m)) " (ostatnia)" else "" }
            val notes = list.filter { it.note.isNotBlank() }.joinToString("; ") { "${plDate(it.date)} ${it.note}" }
            return "<div class=\"lab\"><div class=\"lab-h\"><b>${esc(m.name)}${if (m.unit.isNotEmpty()) ", " + esc(m.unit) else ""}</b><span>${esc(norm)}${if (all > list.size) " · ostatnie ${list.size} z $all" else ""}</span></div>" +
                ReportCharts.lab(list, m, w) + (if (notes.isNotEmpty()) "<p class=\"lab-n\">Uwagi: ${esc(notes)}</p>" else "") + "</div>"
        }
        if (series.isNotEmpty()) {
            head()
            val used = series.flatMap { (m, l, _) -> l.map { labFlag(it, m) } }.toSet()
            h.append("<div class=\"legend\">")
            if (series.any { (m, l, _) -> l.any { rangeText(it, m).isNotEmpty() } }) h.append("<span><i class=\"sw bandsw\"></i>norma</span>")
            if (used.any { it.isNotEmpty() }) h.append("<span><i class=\"sw hi\"></i>poza normą</span>")
            if ("powyżej zakresu" in used) h.append("<span>${ReportFacts.tri(true)} powyżej</span>")
            if ("poniżej zakresu" in used) h.append("<span>${ReportFacts.tri(false)} poniżej</span>")
            h.append("</div>")
        }
        // parametry z kilkoma wynikami stoją parami obok siebie: do pierwszego dołącza następny taki sam
        val left = ArrayDeque(series)
        while (left.isNotEmpty()) {
            val a = left.removeFirst()
            val b = if (a.second.size <= ReportCharts.HALF_MAX) left.firstOrNull { it.second.size <= ReportCharts.HALF_MAX } else null
            if (b == null) { h.append(block(a, ReportCharts.W)); continue }
            left.remove(b)
            h.append("<div class=\"lab-2\">").append(block(a, ReportCharts.HALF)).append(block(b, ReportCharts.HALF)).append("</div>")
        }
        if (singles.isNotEmpty()) {
            head()
            val coll = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("pl"))
            singles.sortWith { a, b -> if (a.second.date != b.second.date) b.second.date.compareTo(a.second.date) else coll.compare(a.first.name, b.first.name) }
            h.append("<div class=\"rp-lab\">Pojedyncze wyniki</div>")
            h.append(printTable(listOf("Data", "Parametr", "Wynik", "Zakres", "Ocena"), singles.map { (m, l) ->
                val f = labFlag(l, m)
                "<tr><td class=\"num\">${plDate(l.date)}</td><td>${esc(m.name)}</td><td class=\"num\"><b>${lnum(l.value)}</b> ${esc(m.unit)}</td><td class=\"num\">${esc(rangeText(l, m).ifEmpty { "-" })}</td><td>${if (f.isNotEmpty()) "<b>$f</b>" else "w zakresie"}</td></tr>"
            }))
        }
        return h.toString()
    }
}
