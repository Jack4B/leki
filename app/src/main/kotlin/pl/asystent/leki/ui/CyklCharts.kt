package pl.asystent.leki.ui

import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.serialization.json.JsonPrimitive
import pl.asystent.leki.core.CyAnalysis
import pl.asystent.leki.core.CyCycle
import pl.asystent.leki.core.CySettings
import pl.asystent.leki.core.CyStrawStage
import pl.asystent.leki.core.CyText
import pl.asystent.leki.core.Pl
import pl.asystent.leki.core.plN

/** Zakres wykresu (0: 6 cykli, 1: 12, 2: wszystkie) i wybrany cykl (data początku; pusta: ostatni). */
internal class CyChartState(range: MutableState<Int>, picked: MutableState<String>) { var range by range; var picked by picked }

@Composable
internal fun rememberCyChartState(): CyChartState {
    val r = rememberSaveable { mutableStateOf(1) }; val p = rememberSaveable { mutableStateOf("") }
    return remember { CyChartState(r, p) }
}

private val RANGE_SIZE = listOf(6, 12, Int.MAX_VALUE)

@Composable
internal fun CyChartsHero(a: CyAnalysis, s: CyChartState, below: Color, onToday: () -> Unit) {
    val all = a.hist.cycles
    if (all.isEmpty()) { HeroMessage("Za mało danych", "Wykresy i oceny pojawią się po zapisaniu co najmniej dwóch początków okresu.") { HeroButton("Przejdź do Dziś", true, onToday) }; return }
    val shown = all.takeLast(RANGE_SIZE[s.range]); val offset = all.size - shown.size
    val sel = shown.indexOfFirst { it.start.toString() == s.picked }.let { if (it >= 0) it else shown.lastIndex }
    val avg = Math.round(shown.map { it.days }.average()).toInt()
    HeroWithCard(below, content = {
        Column(Modifier.padding(bottom = 10.dp)) {
            HeroHead("$avg dni", "średnia długość cyklu", CyText.lengths(shown, a.trend))
            CycleBars(shown, sel, { CyText.cycleTip(a, offset + it) }) { s.picked = shown[it].start.toString() }
        }
    }) { haze -> GlassRanges(ChartRanges(listOf("6 cykli", "12 cykli", "Wszystkie"), s.range) { s.range = it; s.picked = "" }, haze) }
}

/** Słupek na cykl, pasmo typowej długości 24–38 dni i średnia z 3 kolejnych cykli. */
@Composable
private fun CycleBars(list: List<CyCycle>, sel: Int, tipOf: (Int) -> pl.asystent.leki.core.ChartTip, onSel: (Int) -> Unit) {
    val fs = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val tipH = 88.dp * fs; val plotH = if (heroBeside) 88.dp else 160.dp; val axisH = 24.dp * fs; val left = 40.dp; val right = 16.dp
    val haze = rememberHazeState(); val hero = pal.hero; val line = pal.heroLine; val ink2 = pal.heroInk2; val amber = pal.heroWarn; val ink = pal.heroInk
    val tip = tipOf(sel)
    val x by animateFloatAsState(sel.toFloat(), MaterialTheme.motionScheme.fastEffectsSpec(), label = "cykl")
    Box(Modifier.fillMaxWidth().height(tipH + plotH + axisH)) {
        Canvas(Modifier.matchParentSize().hazeSource(haze).pickAlong(list.size, sel, left, right, "Długość kolejnych cykli w dniach", tip, onSel)) {
            drawRect(hero)
            val w0 = left.toPx(); val step = (size.width - w0 - right.toPx()) / list.size
            fun px(i: Float) = w0 + (i + 0.5f) * step
            val base = tipH.toPx() + plotH.toPx(); val top = tipH.toPx() + 6.dp.toPx(); val max = maxOf(42, list.maxOf { it.days } + 2)
            fun py(v: Double) = base - (v / max).toFloat() * (base - top)
            drawRoundRect(line.copy(alpha = 0.13f), Offset(w0 - 6.dp.toPx(), py(38.0)), Size(size.width - w0 - right.toPx() + 12.dp.toPx(), py(24.0) - py(38.0)), CornerRadius(9.dp.toPx()))
            val small = 12.sp.toPx()
            for (v in listOf(0, 24, 38)) drawLabel(v.toString(), w0 - 12.dp.toPx(), py(v.toDouble()) + small * 0.36f, small, ink2, Paint.Align.RIGHT)
            val bw = minOf(26.dp.toPx(), step * 0.62f)
            list.forEachIndexed { i, c -> val y = py(c.days.toDouble()); drawRoundRect(line.copy(alpha = if (i == sel) 1f else 0.48f), Offset(px(i.toFloat()) - bw / 2, y), Size(bw, base - y), CornerRadius(minOf(bw / 2, 9.dp.toPx()))) }
            drawLine(line, Offset(px(x), tipH.toPx() - 6.dp.toPx()), Offset(px(x), py(list[sel].days.toDouble())), 1.5.dp.toPx())
            // średnia krocząca z ciemną obwódką, żeby była czytelna także na jasnym słupku
            if (list.size >= 3) {
                val mean = Path(); for (i in 2..list.lastIndex) { val y = py(list.subList(i - 2, i + 1).map { it.days }.average()); if (i == 2) mean.moveTo(px(2f), y) else mean.lineTo(px(i.toFloat()), y) }
                drawPath(mean, hero, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)); drawPath(mean, amber, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            val every = generateSequence(1) { it + 1 }.first { it * step >= 42.dp.toPx() * fs }
            for (i in list.lastIndex downTo 0 step every) {
                val d = list[i].start; val t = Pl.monthsShort[d.monthValue - 1]; val w = textWidth(t, small)
                drawLabel(t, px(i.toFloat()).coerceAtMost(size.width - w / 2 - 6.dp.toPx()), size.height - 7.dp.toPx() * fs, small, if (i == sel) ink else ink2, Paint.Align.CENTER, bold = i == sel)
            }
        }
        TipBubble(tip, (x + 0.5f) / list.size, left, right, haze)
    }
}

internal fun LazyListScope.cyChartsBody(a: CyAnalysis, edit: CyEditor) {
    item(key = "osie") {
        val f = a.figo; val warn = pal.warn; val soft = pal.accentSoft; val line = pal.ctlLine
        Column(Modifier.padding(top = if (heroBeside) 0.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                LegendMark("typowo 24–38 dni", wide = true) { drawRoundRect(soft, Offset(0f, 2.dp.toPx()), Size(size.width, size.height - 4.dp.toPx()), CornerRadius(4.dp.toPx())); drawRoundRect(line, Offset(0f, 2.dp.toPx()), Size(size.width, size.height - 4.dp.toPx()), CornerRadius(4.dp.toPx()), style = Stroke(1.dp.toPx())) }
                LegendMark("średnia z 3 cykli", wide = true) { drawLine(warn, Offset(0f, center.y), Offset(size.width, center.y), 2.5.dp.toPx(), StrokeCap.Round) }
            }
            if (f.urgent) Notice("Skontaktuj się z lekarzem: ${f.urgentWhy}. Przy silnym bólu brzucha lub obfitym krwawieniu pilnie (gabinet lub SOR), nie aplikacja.")
            else if (f.clinic.isNotEmpty()) Notice("Do omówienia w gabinecie:\n" + f.clinic.joinToString("\n") { "• $it" })
            Section("Ocena z ostatnich 12 miesięcy") {
                CyText.axes(f).forEachIndexed { i, x ->
                    if (i > 0) Divider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        PhIcon(when (x.ok) { true -> Ph.CheckCircle; false -> Ph.Warning; null -> Ph.Info }, size = 21.dp, tint = when (x.ok) { true -> pal.accent; false -> pal.warn; null -> pal.ink3 })
                        Column(Modifier.weight(1f)) {
                            Text(x.title, style = TextStyle(fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                            if (tightWidth) Text(x.value, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink))
                            Text(x.sub + when (x.ok) { true -> ""; false -> ", poza zakresem"; null -> "" }, style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, color = pal.ink3))
                        }
                        if (!tightWidth) Text(x.value, textAlign = TextAlign.End, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink))
                    }
                }
                Hint("Zakresy z klasyfikacji FIGO (2018). To opis dziennika, nie rozpoznanie.", Modifier.padding(bottom = 12.dp))
            }
            Section("Trend i faza przejściowa") {
                BodyText(CyText.trend(a.trend))
                if (a.straw.stage == CyStrawStage.None || a.straw.stage == CyStrawStage.Off) Hint(a.straw.text, Modifier.padding(top = 8.dp)) else Notice(a.straw.text, Modifier.padding(top = 10.dp))
                Hint("Kryteria STRAW+10 (Harlow i wsp., 2012). To wskazówka z dziennika, ocena należy do lekarza.", Modifier.padding(top = 8.dp))
                DropdownField("Wiek (próg regularności i opis fazy)", CySettings.BANDS.map { it to CySettings.bandLabel(it) }, a.db.settings.ageBand, { b -> edit.change(null) { d -> d.withSettings(d.settings.with("ageBand", JsonPrimitive(b))) } }, Modifier.padding(top = 12.dp, bottom = 14.dp))
            }
            Lanes(a)
            Intimacy(a)
            CyMore("Wszystkie cykle (${a.hist.cycles.size})") {
                a.hist.cycles.reversed().forEach { c ->
                    val odd = c.days !in 24..38
                    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        Text("${CyText.dmShort(c.start)} – ${CyText.dmShort(c.end.minusDays(1))} ${c.end.year}", Modifier.weight(1f), style = TextStyle(fontSize = 14.sp, fontFeatureSettings = TNUM, color = pal.ink2))
                        Text(c.bleed?.let { "krwawienie $it d" } ?: "", Modifier.padding(horizontal = 10.dp), style = TextStyle(fontSize = 12.5.sp, color = pal.ink3))
                        Text("${c.days} dni" + if (odd) " !" else "", style = TextStyle(fontSize = 14.5.sp, fontWeight = if (odd) FontWeight.Bold else FontWeight.SemiBold, fontFeatureSettings = TNUM, color = if (odd) pal.warn else pal.ink))
                    }
                }
                Hint("Wykrzyknik: długość poza typowym zakresem 24–38 dni.")
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    LekiCard {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(title, Modifier.padding(top = 14.dp, bottom = 6.dp).semantics { heading() }, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.ink))
            content()
        }
    }
}

/** Oś cykli: jeden pasek na cykl, w tej samej skali dni; okres, okno płodne liczone wstecz i stosunki (pełna kropka: z zabezpieczeniem, pusta: bez). */
@Composable
private fun Lanes(a: CyAnalysis) {
    val lanes = remember(a) { a.lanes().reversed() }
    var all by rememberSaveable { mutableStateOf(false) }
    val shown = if (all) lanes else lanes.take(8); val max = shown.maxOfOrNull { it.length } ?: return
    val rose = CyColors.rose; val warn = pal.warn; val track = pal.sunken; val ink = pal.ink; val bg = pal.surface; val fs = LocalDensity.current.fontScale
    Section("Oś cykli") {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            shown.forEach { l ->
                val open = l.events.count { !it.prot }
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "Cykl od ${CyText.dayMonth(l.start)}: ${l.length} dni${if (l.open) ", trwa" else ""}, okres ${l.bleed} dni" + l.win?.let { ", okno płodne od ${it.first + 1}. do ${it.last + 1}. dnia" }.orEmpty() + (if (l.events.isEmpty()) "" else ", stosunki: ${l.events.size}, w tym bez zabezpieczenia: $open") }, verticalAlignment = Alignment.CenterVertically) {
                    Text(CyText.dmShort(l.start), Modifier.width(52.dp * fs), maxLines = 1, style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink2))
                    Canvas(Modifier.weight(1f).height(20.dp)) {
                        val st = size.width / max; val y = 3.dp.toPx(); val h = size.height - 2 * y; val r = CornerRadius(h / 2)
                        drawRoundRect(track, Offset(0f, y), Size(st * l.length, h), r)
                        l.win?.let { val o = 1.dp.toPx(); drawRoundRect(warn, Offset(st * it.first + o, y + o), Size(st * (it.last - it.first + 1) - 2 * o, h - 2 * o), r, style = Stroke(2.dp.toPx())) }
                        drawRoundRect(rose, Offset(0f, y), Size(st * minOf(l.bleed, l.length), h), r)
                        l.events.forEach { e -> val c = Offset(st * (e.day + 0.5f), size.height / 2); drawCircle(bg, 4.8.dp.toPx(), c); if (e.prot) drawCircle(ink, 3.4.dp.toPx(), c) else drawCircle(ink, 2.8.dp.toPx(), c, style = Stroke(1.6.dp.toPx())) }
                    }
                    Text(if (l.open) "trwa" else l.length.toString(), Modifier.width(38.dp * fs), textAlign = TextAlign.End, maxLines = 1, style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = pal.ink))
                }
            }
        }
        FlowRow(Modifier.padding(top = 12.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LegendMark("okres", wide = true) { drawRoundRect(rose, Offset(0f, 2.dp.toPx()), Size(size.width, size.height - 4.dp.toPx()), CornerRadius(6.dp.toPx())) }
            LegendMark("okno płodne (wstecz)", wide = true) { drawRoundRect(warn, Offset(1.dp.toPx(), 3.dp.toPx()), Size(size.width - 2.dp.toPx(), size.height - 6.dp.toPx()), CornerRadius(5.dp.toPx()), style = Stroke(2.dp.toPx())) }
            LegendMark("stosunek z zabezpieczeniem") { drawCircle(ink, 3.4.dp.toPx()) }
            LegendMark("stosunek bez") { drawCircle(ink, 2.8.dp.toPx(), style = Stroke(1.6.dp.toPx())) }
        }
        if (lanes.size > 8) LinkButton(if (all) "Pokaż ostatnie 8" else "Pokaż wszystkie (${lanes.size})", { all = !all }, Modifier.padding(bottom = 6.dp))
    }
}

/** Podsumowanie wpisów intymnych. Tylko na ekranie: do raportów nie trafia bez wyraźnego życzenia, a solo nigdy. */
@Composable
private fun Intimacy(a: CyAnalysis) {
    val i = remember(a) { a.intimacy() }
    if (i.sex == 0 && i.solo == 0) return
    val months = remember(a) { a.months().takeLast(12) }
    val main = pal.accent; val second = pal.ctlLine; val ink = pal.ink2; val fs = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Section("Intymność") {
        if (tightWidth) BodyText("${i.sex} ${plN(i.sex, "stosunek", "stosunki", "stosunków")}, ${i.pct}% z zabezpieczeniem, solo: ${i.solo}.")
        else Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(i.sex.toString(), plN(i.sex, "stosunek", "stosunki", "stosunków"), Modifier.weight(1f)); Stat("${i.pct}%", "z zabezpieczeniem", Modifier.weight(1.3f)); Stat(i.solo.toString(), "solo", Modifier.weight(0.7f))
        }
        BodyText("W dniach okna płodnego: ${i.inWindow}, w tym bez zabezpieczenia: ${i.inWindowUnsecured}.")
        val max = months.maxOf { maxOf(it.sex, it.solo) }.coerceAtLeast(1)
        Canvas(Modifier.fillMaxWidth().padding(top = 10.dp).height(96.dp + 22.dp * fs).semantics { contentDescription = "Wpisy w kolejnych miesiącach. " + months.joinToString(". ") { "${Pl.monthsNom[it.month.monthValue - 1]}: stosunki ${it.sex}, solo ${it.solo}" } }) {
            val step = size.width / months.size; val small = 11.sp.toPx(); val base = size.height - 20.dp.toPx() * fs; val top = 16.dp.toPx() * fs; val bw = minOf(13.dp.toPx(), step * 0.36f)
            val every = generateSequence(1) { it + 1 }.first { it * step >= 30.dp.toPx() * fs }
            months.forEachIndexed { k, m ->
                val c = step * (k + 0.5f)
                fun bar(v: Int, x: Float, outline: Boolean) {
                    if (v == 0) return
                    val h = (base - top) * v / max; val r = CornerRadius(minOf(4.dp.toPx(), bw / 2)); val o = if (outline) 1.dp.toPx() else 0f
                    if (outline) drawRoundRect(second, Offset(x + o, base - h + o), Size(bw - 2 * o, h - o), r, style = Stroke(2.dp.toPx())) else drawRoundRect(main, Offset(x, base - h), Size(bw, h), r)
                    if (step >= 26.dp.toPx() * fs) drawLabel(v.toString(), x + bw / 2, base - h - 4.dp.toPx(), small, ink, Paint.Align.CENTER)
                }
                bar(m.sex, c - bw - 1.dp.toPx(), false); bar(m.solo, c + 1.dp.toPx(), true)
                if ((months.lastIndex - k) % every == 0) drawLabel(Pl.monthsShort[m.month.monthValue - 1], c, size.height - 5.dp.toPx(), small, ink, Paint.Align.CENTER)
            }
            drawLine(second, Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
        }
        Row(Modifier.padding(top = 8.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendMark("stosunki") { drawRoundRect(main, Offset(2.dp.toPx(), 1.dp.toPx()), Size(10.dp.toPx(), 12.dp.toPx()), CornerRadius(3.dp.toPx())) }
            LegendMark("solo") { drawRoundRect(second, Offset(3.dp.toPx(), 2.dp.toPx()), Size(8.dp.toPx(), 10.dp.toPx()), CornerRadius(3.dp.toPx()), style = Stroke(2.dp.toPx())) }
        }
    }
}
