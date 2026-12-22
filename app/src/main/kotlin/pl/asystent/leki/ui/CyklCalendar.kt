package pl.asystent.leki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.asystent.leki.core.CyAnalysis
import pl.asystent.leki.core.CyDay
import pl.asystent.leki.core.CyLevel
import pl.asystent.leki.core.CyLog
import pl.asystent.leki.core.CyText
import pl.asystent.leki.core.CyType
import pl.asystent.leki.core.Pl
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/** Miesiąc na ekranie i wybrany dzień. */
internal class CyMonthState(val month: YearMonth, val day: LocalDate, val onMonth: (YearMonth) -> Unit, val onDay: (LocalDate) -> Unit)

private enum class Kind { Bleed, Pred, High, Mid, None }

private class Cell(val date: LocalDate, val kind: Kind, val star: Boolean, val dot: Boolean, val spoken: String)

private fun cells(a: CyAnalysis, m: YearMonth): List<Cell> = (1..m.lengthOfMonth()).map { n ->
    val d = m.atDay(n); val i = a.info(d); val saved = CyText.saved(a.day(d))
    val kind = when { i.bleed -> Kind.Bleed; i.predBleed -> Kind.Pred; i.level == CyLevel.High -> Kind.High; i.level == CyLevel.Mid -> Kind.Mid; else -> Kind.None }
    // kropka: w dniu jest coś poza samym początkiem lub końcem okresu, które widać po kolorze
    Cell(d, kind, i.ovulation, CyText.saved(a.day(d).copy(start = false, end = false)).isNotEmpty(),
        listOfNotNull(if (d == a.today) "dziś" else null, CyText.weekday(d), CyText.dayInfo(a, d).ifEmpty { null }, saved.ifEmpty { null }?.let { "zapisano: $it" }).joinToString(", "))
}

/** Najdalsze miesiące: od pierwszego wpisu (co najmniej 2 lata wstecz) do pół roku naprzód. */
private fun limits(a: CyAnalysis): ClosedRange<YearMonth> {
    val now = YearMonth.from(a.today); val first = a.db.entries.minOfOrNull { it.date }?.let(YearMonth::from) ?: now
    return minOf(first, now.minusMonths(24))..now.plusMonths(6)
}

@Composable
internal fun CyMonthHero(a: CyAnalysis, s: CyMonthState, below: Color) {
    val lim = remember(a) { limits(a) }
    fun go(by: Long) { val m = s.month.plusMonths(by); if (m in lim) { s.onMonth(m); s.onDay(if (m == YearMonth.from(a.today)) a.today else m.atDay(1)) } }
    HeroWithCard(below, into = 104.dp, content = {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FitText("${Pl.monthsNom[s.month.monthValue - 1].replaceFirstChar { it.uppercase() }} ${s.month.year}", TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = pal.heroInk), Modifier.weight(1f).semantics { heading() }, minSp = 15f, wrap = false)
            if (s.month != YearMonth.from(a.today)) HeroIcon(Ph.CalendarCheck, "Wróć do dziś") { s.onMonth(YearMonth.from(a.today)); s.onDay(a.today) }
            HeroIcon(Ph.CaretLeft, "Poprzedni miesiąc") { go(-1) }; HeroIcon(Ph.CaretRight, "Następny miesiąc") { go(1) }
        }
    }) {
        val swipe by rememberUpdatedState(::go)
        LekiCard(Modifier.pointerInput(Unit) {
            var sum = 0f
            detectHorizontalDragGestures(onDragStart = { sum = 0f }, onDragEnd = { if (abs(sum) > 56.dp.toPx()) swipe(if (sum < 0) 1L else -1L) }) { c, dx -> c.consume(); sum += dx }
        }) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.clearAndSetSemantics { }.padding(bottom = 2.dp)) {
                    listOf("pn", "wt", "śr", "cz", "pt", "so", "nd").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.ink3)) }
                }
                val list = remember(a, s.month) { cells(a, s.month) }
                val lead = s.month.atDay(1).dayOfWeek.value - 1
                (List<Cell?>(lead) { null } + list).chunked(7).forEach { week ->
                    Row { for (i in 0..6) { val c = week.getOrNull(i); if (c == null) Box(Modifier.weight(1f)) else DayCell(c, week.getOrNull(i - 1)?.kind == c.kind, week.getOrNull(i + 1)?.kind == c.kind, c.date == s.day, c.date == a.today, Modifier.weight(1f)) { s.onDay(c.date) } } }
                }
            }
        }
    }
}

/** Dzień w kalendarzu. Sąsiednie dni tego samego rodzaju łączą się w jeden pas ([left], [right]); rodzaje różnią się wypełnieniem i obwódką, nie tylko kolorem. */
@Composable
private fun DayCell(c: Cell, left: Boolean, right: Boolean, selected: Boolean, today: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val rose = CyColors.rose; val peak = CyColors.peak; val warn = pal.warn; val accent = pal.accent
    val ink = when (c.kind) { Kind.Bleed -> CyColors.roseInk; Kind.High -> CyColors.peakInk; Kind.Pred -> rose; else -> pal.ink }
    Box(
        modifier.height(if (heroBeside) 40.dp else 46.dp).drawBehind {
            when (c.kind) {
                Kind.Bleed -> band(left, right, rose, null)
                Kind.High -> band(left, right, peak, null)
                Kind.Pred -> band(left, right, rose, Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                Kind.Mid -> band(left, right, warn, Stroke(2.dp.toPx()))
                Kind.None -> {}
            }
            if (selected) { val o = 2.5.dp.toPx(); drawRoundRect(accent, Offset(o, o), Size(size.width - 2 * o, size.height - 2 * o), CornerRadius(15.dp.toPx()), style = Stroke(3.dp.toPx())) }
            if (c.star) star(Offset(size.width - 9.dp.toPx(), 10.dp.toPx()), 5.5.dp.toPx(), ink)
            if (c.dot) drawCircle(ink, 2.5.dp.toPx(), Offset(size.width / 2, size.height - 7.dp.toPx()))
        }.clip(RoundedCornerShape(16.dp)).selectable(selected, role = Role.Button, onClick = onClick).clearAndSetSemanticsKeepingClick(c.spoken, selected, onClick),
        contentAlignment = Alignment.Center,
    ) {
        FitText(c.date.dayOfMonth.toString(), TextStyle(fontSize = 15.sp, fontWeight = if (today || selected) FontWeight.Bold else FontWeight.Medium, fontFeatureSettings = TNUM, textDecoration = if (today) TextDecoration.Underline else null, color = ink), minSp = 10f, wrap = false)
    }
}

private fun DrawScope.band(left: Boolean, right: Boolean, c: Color, s: Stroke?) {
    val r = 17.dp.toPx(); val o = (s?.width ?: 0f) / 2; val v = 1.dp.toPx() + o
    val x0 = if (left) 0f else 1.dp.toPx() + o; val x1 = if (right) size.width else size.width - 1.dp.toPx() - o; val y1 = size.height - v
    val p = Path().apply {
        if (left) moveTo(x0, v) else { moveTo(x0, y1 - r); lineTo(x0, v + r); quadraticTo(x0, v, x0 + r, v) }
        if (right) { lineTo(x1, v); if (s == null) lineTo(x1, y1) else moveTo(x1, y1) } else { lineTo(x1 - r, v); quadraticTo(x1, v, x1, v + r); lineTo(x1, y1 - r); quadraticTo(x1, y1, x1 - r, y1) }
        if (left) lineTo(x0, y1) else { lineTo(x0 + r, y1); quadraticTo(x0, y1, x0, y1 - r) }
        if (s == null) close()
    }
    if (s == null) drawPath(p, c) else drawPath(p, c, style = s)
}

@Composable
internal fun CyMonthBody(a: CyAnalysis, s: CyMonthState, openDay: (LocalDate) -> Unit) {
    val d = s.day; val saved = CyText.saved(a.day(d))
    Column(Modifier.padding(top = if (heroBeside) 0.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LekiCard {
            Row(Modifier.padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                    Text(CyText.weekday(d).replaceFirstChar { it.uppercase() }, style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                    CyText.dayInfo(a, d).takeIf { it.isNotEmpty() }?.let { Text(it, style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = pal.ink2)) }
                    Text(if (saved.isEmpty()) "Brak zapisów w tym dniu" else "Zapisano: $saved", style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = pal.ink3))
                }
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(pal.accent).clickableButton { openDay(d) }.semantics { contentDescription = if (saved.isEmpty()) "Dodaj zapis, ${CyText.dayMonth(d)}" else "Zmień zapis, ${CyText.dayMonth(d)}" },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (saved.isEmpty()) Ph.Plus else Ph.Pencil, null, Modifier.size(22.dp), tint = pal.accentInk) }
            }
        }
        CyLegend()
        Hint(CyText.DISCLAIMER)
    }
}

// ---------- zapis dnia ----------

private val DaySaver = listSaver<CyDay, Any>(
    save = { listOf(it.start, it.end, it.sex, it.prot, it.solo, it.soloType, it.spot, it.clot, it.lh, it.flow, it.pain, it.limits, it.test, it.note, it.pill) },
    restore = { l -> CyDay(l[0] as Boolean, l[1] as Boolean, l[2] as Boolean, l[3] as Boolean, l[4] as Boolean, l[5] as String, l[6] as Boolean, l[7] as Boolean, l[8] as Boolean, l[9] as Int, l[10] as Int, l[11] as Boolean, l[12] as String, l[13] as String, l[14] as String) },
)

/** Pełny zapis dnia na szklanym arkuszu. Nic nie zmienia się w dzienniku do dotknięcia „Zapisz dzień”. */
@Composable
internal fun CyDaySheet(a: CyAnalysis, date: LocalDate, edit: CyEditor, onClose: () -> Unit) {
    var f by rememberSaveable(stateSaver = DaySaver) { mutableStateOf(a.day(date)) }
    GlassSheet(CyText.weekday(date).replaceFirstChar { it.uppercase() }, onClose, actions = { close ->
        LekiButton("Zapisz dzień", { close { onClose(); if (f != a.day(date)) edit.change("Zapisano ${CyText.dayMonth(date)}") { d -> d.withEntries(CyLog.save(d.entries, date, f)) } } }, Modifier.weight(1f), primary = true)
    }) {
        CyText.dayInfo(a, date).takeIf { it.isNotEmpty() }?.let { Text(it, style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = pal.ink2)) }
        CyTiles(listOf(CyType.START to "Start okresu", CyType.END to "Koniec okresu", CyType.SPOT to "Plamienie", CyType.CLOT to "Skrzepy"), { f.has(it) }, 2) { t, _, on ->
            f = when (t) { CyType.START -> f.copy(start = on); CyType.END -> f.copy(end = on); CyType.SPOT -> f.copy(spot = on); else -> f.copy(clot = on) }
        }
        Labeled("Obfitość", listOf("nie zapisano", "śladowa", "mała", "średnia", "duża", "bardzo duża").getOrElse(f.flow) { "" }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (n in 1..5) {
                    val on = n <= f.flow; val shape = RoundedCornerShape(16.dp)
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(shape).background(pal.surface).border(1.dp, if (on) pal.danger else pal.ctlLine, shape)
                            .selectable(n == f.flow, role = Role.RadioButton) { f = f.copy(flow = if (f.flow == n) 0 else n) }.semantics { contentDescription = "Obfitość $n z 5" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Ph.Drop, null, Modifier.size(25.dp), tint = if (on) pal.danger else pal.ctlLine.copy(alpha = 0.55f)) }
                }
            }
        }
        Labeled("Ból", "${f.pain} z 10") {
            Slider(
                f.pain.toFloat(), { f = Math.round(it).let { p -> f.copy(pain = p, limits = f.limits && p > 0) } }, Modifier.semantics { contentDescription = "Ból od 0 do 10" }, valueRange = 0f..10f, steps = 9,
                colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent, inactiveTrackColor = pal.accentSoft, activeTickColor = pal.accentInk, inactiveTickColor = pal.ink3),
            )
            if (f.pain > 0) Row(Modifier.fillMaxWidth().toggleable(f.limits, role = Role.Switch) { f = f.copy(limits = it) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ból psuje sen albo pracę", Modifier.weight(1f), style = TextStyle(fontSize = 14.5.sp, color = pal.ink))
                Switch(f.limits, null, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, checkedThumbColor = pal.accentInk, uncheckedTrackColor = pal.surface, uncheckedThumbColor = pal.ink3, uncheckedBorderColor = pal.ctlLine))
            }
        }
        CyTiles(listOf(CyType.SEX to "Stosunek", CyType.PROT to "Zabezpieczenie", CyType.HIM to "Solo", CyType.LH to "Test LH +"), { f.has(it) }, 2) { t, _, on ->
            f = when (t) { CyType.SEX -> f.copy(sex = on, prot = on && f.prot); CyType.PROT -> f.copy(prot = on, sex = f.sex || on); CyType.HIM -> f.copy(solo = on); else -> f.copy(lh = on) }
        }
        Labeled("Test ciążowy", "") { SegRow(listOf("Brak", "Ujemny", "Dodatni"), listOf("", "neg", "pos").indexOf(f.test).coerceAtLeast(0), { f = f.copy(test = listOf("", "neg", "pos")[it]) }) }
        LekiField("Lek przeciwbólowy", f.pill, { f = f.copy(pill = it.take(200)) }, placeholder = "nazwa i dawka")
        LekiField("Notatka", f.note, { f = f.copy(note = it.take(2000)) }, singleLine = false, minLines = 2)
    }
}

@Composable
private fun Labeled(title: String, value: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            if (value.isNotEmpty()) Text(value, style = TextStyle(fontSize = 14.sp, color = pal.ink2))
        }
        content()
    }
}
