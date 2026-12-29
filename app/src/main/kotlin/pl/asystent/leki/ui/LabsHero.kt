package pl.asystent.leki.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import pl.asystent.leki.core.rangeText
import pl.asystent.leki.core.plDate
import pl.asystent.leki.core.labSinceText
import pl.asystent.leki.core.Marker
import pl.asystent.leki.core.LabTimeline
import pl.asystent.leki.core.Lab
import pl.asystent.leki.core.ChartPt
import pl.asystent.leki.core.ChartMath
import pl.asystent.leki.core.LabAxis
import pl.asystent.leki.core.LabDot
import pl.asystent.leki.core.LabRow
import pl.asystent.leki.core.LabSide
import pl.asystent.leki.core.Pl
import pl.asystent.leki.core.labFlag
import pl.asystent.leki.core.labNormText
import pl.asystent.leki.core.lnum
import pl.asystent.leki.core.plN
import pl.asystent.leki.core.swarm
import java.time.LocalDate

val LAB_TABS = listOf("Przegląd", "Daty", "EKG", "Opisowe")

/** „20 października”, a data z innego roku z rokiem. */
internal fun dayText(d: LocalDate, today: LocalDate): String = "${d.dayOfMonth} ${Pl.months[d.monthValue - 1]}" + if (d.year != today.year) " ${d.year}" else ""

/**
 * Układ ekranu Badań: kobaltowe pole [hero] ze szklanymi zakładkami na dolnej krawędzi i treść [body]. Na szerokim ekranie pole ma osobną
 * kolumnę po lewej, a zakładki stoją nad nim. W szczegółach parametru ([detail]) zamiast zakładek jest zakres czasu wykresu, więc stoi pod nim;
 * bez [tabs] samo pole.
 */
@Composable
internal fun LabsFrame(tabs: ChartRanges?, state: LazyListState, modifier: Modifier, detail: Boolean = false, hero: @Composable () -> Unit, body: LazyListScope.() -> Unit) {
    val pad = LocalBarPadding.current; val rail = LocalRailPadding.current
    if (heroBeside) Row(modifier.fillMaxSize()) {
        Column(Modifier.weight(0.5f).fillMaxHeight().background(pal.hero).padding(start = rail)) {
            if (tabs != null && !detail) RangesOnHero(tabs, Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp), Role.Tab)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 10.dp + if (rail > 0.dp) 0.dp else pad)) {
                hero()
                if (tabs != null && detail) RangesOnHero(tabs, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp))
            }
        }
        LazyColumn(Modifier.weight(0.5f), state, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp + pad), content = body)
    } else LazyColumn(modifier.fillMaxSize(), state, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp + pad)) {
        item(key = "pole") {
            Box(Modifier.fullBleed(16.dp)) {
                if (tabs == null) Box(Modifier.fillMaxWidth().background(pal.hero).padding(bottom = 18.dp)) { hero() }
                // wysokość pola zależy od zakładki; zmienia się płynnie, żeby zakładki nie uciekały spod palca
                else HeroWithCard(pal.bg, content = { Box(Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).padding(bottom = 16.dp)) { hero() } }) { haze -> GlassRanges(tabs, haze, role = if (detail) Role.RadioButton else Role.Tab) }
            }
        }
        body()
    }
}

/** Przyciski na polu: główny z ikoną i okrągły „+”. */
@Composable
private fun AddButtons(main: String, onMain: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { HeroButton(main, true, onMain, Ph.Scan) }
        HeroIcon(Ph.Plus, "Dodaj wynik ręcznie", Modifier.size(52.dp), onClick = onPlus)
    }
}

/** Badania → Przegląd: ile wyników jest w normie i wszystkie na wspólnej osi (makieta A). */
@Composable
internal fun LabsOverviewHero(axis: LabAxis, asOf: LocalDate?, today: LocalDate, sel: String, toolsOn: Boolean, onSel: (String) -> Unit, onOpen: (String) -> Unit, onTools: () -> Unit, onScan: () -> Unit, onAdd: () -> Unit) {
    val n = axis.dots.size
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                val total = n + axis.noRange
                FitText(if (n > 0) "${axis.inNorm} z $n" else "$total", TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.heroInk), minSp = 24f, wrap = false)
                val when0 = if (asOf != null) "stan na ${dayText(asOf, today)}" else "ostatnie ${axis.latest?.let { dayText(it, today) }}"
                FitText((if (n > 0) "wyników w normie, " else plN(total, "parametr", "parametry", "parametrów") + " bez zakresu, ") + when0, TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = pal.heroInk2), minSp = 12f, wrap = !heroBeside)
            }
            HeroIcon(Ph.Sliders, "Szukaj, filtruj i porównuj dni", selected = toolsOn, onClick = onTools)
        }
        if (n > 0) LabAxisField(axis, sel, onSel, onOpen)
        if (n > 0 && axis.noRange > 0) Text("${axis.noRange} ${plN(axis.noRange, "parametr", "parametry", "parametrów")} bez zakresu, poza osią", Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp), style = TextStyle(fontSize = 12.sp, color = pal.heroInk2))
        AddButtons("Skanuj wyniki", onScan, onAdd)
    }
}

/**
 * Kropki wszystkich parametrów na wspólnej osi. Dotknięcie albo prowadzenie palcem w poziomie wybiera najbliższą, dymek nad osią otwiera szczegóły.
 * Wynik poza normą jest pustym kółkiem, więc różni się nie tylko kolorem.
 */
@Composable
private fun LabAxisField(axis: LabAxis, sel: String, onSel: (String) -> Unit, onOpen: (String) -> Unit) {
    val dots = axis.dots; val k = dots.indexOfFirst { it.id == sel }.let { if (it >= 0) it else dots.indexOf(axis.first) }
    val dot = dots[k]
    val pick by rememberUpdatedState(onSel); val current by rememberUpdatedState(dot.id); val all by rememberUpdatedState(dots)
    val haptic = LocalHapticFeedback.current
    val fs = LocalDensity.current.fontScale
    val ink = pal.heroInk; val warn = pal.heroWarn
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp)) {
        val d = LocalDensity.current
        // telefon poziomo: niższe pole, żeby przyciski mieściły się bez przewijania
        val fieldH = if (LocalConfiguration.current.screenHeightDp < 480) 72.dp else 128.dp
        val w = with(d) { maxWidth.toPx() }; val half = with(d) { (fieldH / 2 - 9.dp).toPx() }
        // im więcej parametrów, tym mniejsze i gęstsze kropki, aż wszystkie się zmieszczą
        val place = remember(dots, w, half) {
            val x = dots.map { it.at * w }
            generateSequence(19f) { it - 1f }.takeWhile { it >= 5f }.firstNotNullOfOrNull { g -> with(d) { swarm(x, g.dp.toPx(), half)?.let { y -> g to x.mapIndexed { i, a -> Offset(a, y[i]) } } } }
                ?: (5f to x.mapIndexed { i, a -> Offset(a, ((i * 37) % 100 / 100f - 0.5f) * 2 * half) })
        }
        val pts by rememberUpdatedState(place.second)
        val r = with(d) { (place.first * 0.37f).coerceAtLeast(2.6f).dp.toPx() }
        val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        val hx by animateFloatAsState(place.second[k].x, spec, label = "x"); val hy by animateFloatAsState(place.second[k].y, spec, label = "y")
        Column {
            LabTip(dot, Modifier.heightIn(min = 46.dp * fs), onOpen)
            fun go(o: Offset, h: Float, reach: Float) {
                val i = pts.indices.minByOrNull { (pts[it] + Offset(0f, h / 2) - o).getDistanceSquared() } ?: return
                if ((pts[i] + Offset(0f, h / 2) - o).getDistance() > reach || all[i].id == current) return
                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick); pick(all[i].id)
            }
            fun step(by: Int): Boolean { val i = all.indexOfFirst { it.id == current } + by; if (i !in all.indices) return false; pick(all[i].id); return true }
            Canvas(
                Modifier.fillMaxWidth().padding(top = 6.dp).height(fieldH).semantics {
                    contentDescription = "Wyniki na wspólnej osi: w normie ${axis.inNorm} z ${dots.size}, poniżej ${dots.count { it.side == LabSide.Below }}, powyżej ${dots.count { it.side == LabSide.Above }}"
                    stateDescription = spoken(dot)
                    customActions = listOf(CustomAccessibilityAction("Następny wynik") { step(1) }, CustomAccessibilityAction("Poprzedni wynik") { step(-1) }, CustomAccessibilityAction("Otwórz szczegóły") { onOpen(dot.id); true })
                }.pointerInput(Unit) { detectTapGestures { go(it, size.height.toFloat(), 44.dp.toPx()) } }
                    .pointerInput(Unit) { detectHorizontalDragGestures(onDragStart = { go(it, size.height.toFloat(), Float.MAX_VALUE) }) { c, _ -> c.consume(); go(c.position, size.height.toFloat(), Float.MAX_VALUE) } },
            ) {
                val cy = size.height / 2
                drawRoundRect(ink.copy(alpha = 0.15f), Offset(size.width * LabAxis.LO, 0f), Size(size.width * (LabAxis.HI - LabAxis.LO), size.height), CornerRadius(18.dp.toPx()))
                drawCircle(ink.copy(alpha = 0.34f), r + 5.dp.toPx(), Offset(hx, cy + hy))
                dots.forEachIndexed { i, x ->
                    val c = place.second[i] + Offset(0f, cy); val s = (r * 0.42f).coerceAtLeast(1.6.dp.toPx())
                    if (x.out) drawCircle(warn, r - s / 2, c, style = Stroke(s)) else drawCircle(ink, r, c)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 5.dp).clearAndSetSemantics { }) {
                val st = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = pal.heroInk2)
                listOf("poniżej" to 1f, "w normie" to 3f, "powyżej" to 1f).forEach { (t, k) -> Box(Modifier.weight(k), contentAlignment = Alignment.Center) { FitText(t, st, minSp = 8f, wrap = false) } }
            }
        }
    }
}

private fun value(r: LabRow) = r.last!!.let { lnum(it.value) + if (r.marker.unit.isEmpty()) "" else " ${r.marker.unit}" }
private fun spoken(d: LabDot) = "${d.row.marker.name}, ${value(d.row)}, ${labNormText(d.row.last!!, d.row.marker)}"

/** Dymek wybranej kropki, wyśrodkowany nad nią; jest przyciskiem do szczegółów. Tło jest pełne, bo pod wynikami nie dajemy szkła. */
@Composable
private fun LabTip(d: LabDot, modifier: Modifier, onOpen: (String) -> Unit) {
    Row(
        modifier.layout { m, c ->
            val p = m.measure(c.copy(minWidth = 0, maxWidth = minOf(c.maxWidth, 300.dp.roundToPx())))
            layout(c.maxWidth, p.height) { p.place((c.maxWidth * d.at - p.width / 2f).toInt().coerceIn(0, c.maxWidth - p.width), 0) }
        }.clip(RoundedCornerShape(16.dp)).background(pal.surface).clickable(role = Role.Button, onClickLabel = "Otwórz szczegóły") { onOpen(d.id) }.padding(start = 13.dp, end = 9.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f, fill = false)) {
            Text(d.row.marker.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 13.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = pal.ink))
            Text(labNormText(d.row.last!!, d.row.marker), maxLines = if (tightWidth) 2 else 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = if (d.out) pal.warn else pal.ink2))
        }
        Text(value(d.row), maxLines = 1, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink))
        PhIcon(Ph.CaretRight, size = 14.dp)
    }
}

/** Pole zakładek Daty, EKG i Opisowe: liczba, zdanie i dodawanie. */
@Composable
internal fun LabsCountHero(value: Int, caption: String, sentence: String, action: @Composable () -> Unit = {}, buttons: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(end = 16.dp)) { Box(Modifier.weight(1f)) { HeroHead(value.toString(), caption, sentence) }; action() }
        buttons()
    }
}

@Composable
internal fun ScanButtons(onScan: () -> Unit, onAdd: () -> Unit) = AddButtons("Skanuj wyniki", onScan, onAdd)

@Composable
internal fun HeroWide(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) { HeroButton(text, true, onClick, icon) }
}

/** Dane wykresu parametru: wyniki okna [t], z włączonym „Rok temu” także przerywana linia. */
@Composable
internal fun labSpec(t: LabTimeline, m: Marker, last: Lab): ChartSpec = remember(t, m, last) {
    fun series(name: String, l: List<ChartPt>) = ZSeries(name, listOf(ZLevel(0, l, Double.POSITIVE_INFINITY, "pojedyncze wyniki")))
    val (lo, hi) = t.scale(t.xMin, t.xMax)
    ChartSpec(
        series = listOfNotNull(series(m.name, t.points), if (t.ghost.isEmpty()) null else series("rok temu", t.ghost)),
        xMin = t.xMin, xMax = t.xMax,
        xLabel = { x -> plDate(LocalDate.ofEpochDay(kotlin.math.floor(x / LabTimeline.DAY).toLong())) }, axisLabel = { _, _, _ -> "" },
        title = "${m.name}: ${lnum(last.value)} ${m.unit}".trim(),
        description = "Wykres: ${m.name} w czasie, z zakresem odniesienia",
        style = ChartStyle.Line, sentence = "${labNormText(last, m)}, ${plDate(last.date)}",
        note = if (t.ghost.isEmpty()) "" else "Przerywana linia: rok temu",
        norms = t.bands, axis = LabTimeline::axis, scale = t::scale, minSpan = 30 * LabTimeline.DAY,
        axisChars = ChartMath.ticks(lo, hi, ChartMath.niceStep((hi - lo) / 5)).maxOfOrNull { lnum(it).length } ?: 0,
    )
}

/**
 * Szczegóły parametru: powrót, przechodzenie między parametrami, ostatni wynik z oceną, zmiana względem poprzedniego i sprzed roku oraz wykres.
 * [ghost] = stan przełącznika „Rok temu” (null, gdy nie ma czego nałożyć). Zakres czasu wybiera szklany przełącznik pod polem ([LabsFrame]).
 */
@Composable
internal fun LabDetailHero(row: LabRow, index: Int, count: Int, today: LocalDate, spec: ChartSpec?, ranges: ChartRanges?, ghost: Boolean?, onGhost: (Boolean) -> Unit, onBack: () -> Unit, onStep: (Int) -> Unit) {
    val m = row.marker; val last = row.last
    val view = spec?.let { rememberChartView(it) }
    var big by rememberSaveable { mutableStateOf(false) }
    val tight = tightWidth
    val place: @Composable (Modifier) -> Unit = { Text("${index + 1} z $count", it, maxLines = 1, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TNUM, color = pal.heroInk2)) }
    val tools: @Composable () -> Unit = {
        if (ghost != null) HeroChip("Rok temu", ghost, Modifier.toggleable(ghost, role = Role.Switch, onValueChange = onGhost).semantics { contentDescription = "Nałóż wyniki sprzed roku" })
        if (spec != null) HeroIcon(Ph.ArrowsOut, "Wykres na pełnym ekranie") { big = true }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroIcon(Ph.ArrowLeft, "Wróć do wszystkich badań", onClick = onBack)
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(m.name, Modifier.semantics { heading() }, maxLines = 3, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = pal.heroInk))
                if (index >= 0 && tight) place(Modifier)
            }
            if (index >= 0) {
                if (!tight) place(Modifier)
                HeroIcon(Ph.CaretLeft, "Poprzedni parametr", enabled = index > 0) { onStep(-1) }
                HeroIcon(Ph.CaretRight, "Następny parametr", enabled = index < count - 1) { onStep(1) }
            }
        }
        val small = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = pal.heroInk2)
        if (last == null) Text(
            "Brak wyników" + (if (rangeText(m).isEmpty()) "" else ", norma ${rangeText(m)} ${m.unit}".trimEnd()) + ". Wykres pojawi się po dodaniu pierwszego.",
            Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 6.dp), style = small,
        ) else {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(lnum(last.value), Modifier.alignByBaseline(), maxLines = 1, style = TextStyle(fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.heroInk))
                    Text(m.unit, Modifier.alignByBaseline(), maxLines = 2, style = TextStyle(fontSize = 16.sp, color = pal.heroInk2))
                }
                if (!tight) tools()
            }
            Column(Modifier.padding(horizontal = 20.dp).semantics(mergeDescendants = true) {}) {
                val out = labFlag(last, m).isNotEmpty()
                Text(labNormText(last, m) + ", " + dayText(last.date, today), style = small.copy(fontWeight = FontWeight.SemiBold, color = if (out) pal.heroWarn else pal.heroInk))
                Text(labSinceText(row.list) { dayText(it, today) } + if (out) ". Wynik ocenia lekarz." else "", style = small)
            }
            if (tight) Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { tools() }
        }
        if (spec != null && view != null) ZoomChart(spec, false, view, Modifier.padding(top = 2.dp).height((if (heroBeside) 196.dp else 252.dp) + 60.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)))
    }
    if (big && spec != null && view != null) ChartFullScreen(spec, view, false, null, onClose = { big = false }, ranges = ranges)
}

/** Miniwykres wiersza: ostatnie wyniki na tle zakresu odniesienia ([lo], [hi]); wynik poza nim ma pomarańczową kropkę. */
@Composable
internal fun NormSpark(values: List<Double>, lo: Double?, hi: Double?, out: Boolean, modifier: Modifier = Modifier.width(64.dp).height(28.dp)) {
    val line = pal.accent; val band = pal.accentSoft; val dot: Color = if (out) pal.warn else pal.accent
    Canvas(modifier) {
        val pts = values.takeLast(8).ifEmpty { return@Canvas }
        val mn = minOf(pts.min(), lo ?: pts.min()); val mx = maxOf(pts.max(), hi ?: pts.max()); val p = 4.dp.toPx()
        fun y(v: Double) = if (mx <= mn) size.height / 2 else (p + (mx - v) / (mx - mn) * (size.height - 2 * p)).toFloat()
        fun x(i: Int) = if (pts.size == 1) size.width / 2 else p + i * (size.width - 2 * p) / (pts.size - 1)
        if (lo != null || hi != null) {
            val a = hi?.let { y(it) } ?: 0f; val b = lo?.let { y(it) } ?: size.height
            drawRoundRect(band, Offset(0f, a), Size(size.width, (b - a).coerceAtLeast(2f)), CornerRadius(4.dp.toPx()))
        }
        if (pts.size > 1) drawPath(Path().apply { pts.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) } }, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(dot, 3.6.dp.toPx(), Offset(x(pts.lastIndex), y(pts.last())))
    }
}
