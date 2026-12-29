package pl.asystent.leki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import pl.asystent.leki.Store
import pl.asystent.leki.core.CyAnalysis
import pl.asystent.leki.core.CyDb
import pl.asystent.leki.core.CyLog
import pl.asystent.leki.core.CyState
import pl.asystent.leki.core.CyText
import pl.asystent.leki.core.CyType
import pl.asystent.leki.core.Cykl
import pl.asystent.leki.core.plDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val CYKL_TABS = listOf("Dziś", "Kalendarz", "Wykresy", "Dane")

/** Zmiany dziennika osoby, której dziennik był na ekranie: zapis pozostaje przy niej, nawet gdy ktoś przełączy osobę. */
class CyEditor(private val store: Store, val person: String, private val toast: (String) -> Unit, private val undo: (String, () -> Unit) -> Unit) {
    /** Zmienia dziennik; [message] pokazuje się z przyciskiem „Cofnij” (null: bez komunikatu). Zwraca false, gdy nic nie zapisano. */
    fun change(message: String?, f: (CyDb) -> CyDb): Boolean {
        val old = store.cyklOf(person)
        if (store.readOnly || Cykl.edit(old, f) == null) {
            toast(if (store.readOnly) "Aplikacja działa teraz tylko do odczytu. Nic nie zapisano." else "Dziennik jest za duży. Nic nie zapisano.")
            return false
        }
        store.updateCykl(person) { Cykl.edit(it, f) ?: it }
        if (message != null) undo(message) { store.updateCykl(person) { old } }
        return true
    }
}

/**
 * Sekcja Cykl (etap 3b, makieta B „Fala”): Dziś, Kalendarz, Wykresy i Dane pod szklanym menu, które jest zawsze na górze. Liczy `CyAnalysis` z `core`,
 * zapis zostaje w tym samym formacie co dawniej. [day] ustala „dziś” na zrzutach, [startTab] i [startSheet] otwierają wybrany widok.
 */
@Composable
fun CyklScreen(
    store: Store, modifier: Modifier = Modifier, day: LocalDate? = null, startTab: Int = 0, startSheet: String = "", listState: LazyListState? = null, onOpenReport: () -> Unit = {},
) {
    val now by rememberNow()
    val today = day ?: now.toLocalDate()
    val toast = LocalToast.current; val undo = LocalUndo.current
    val rev by store.revision.collectAsStateWithLifecycle()
    val person by store.activeId.collectAsStateWithLifecycle()
    val cykl = remember(rev, person) { store.cyklOf(person) }
    val db = remember(cykl.db) { CyDb.parse(cykl.db) }
    val a = remember(db, today) { CyAnalysis(db, today) }
    val edit = remember(person, toast, undo) { CyEditor(store, person, toast, undo) }

    var tab by rememberSaveable { mutableStateOf(startTab) }
    // otwarty arkusz: „dzien:2030-03-12”, „tryb”, „wiek”, „raport”, „zdrowie”, „kopia”; pusty: żaden
    var sheet by rememberSaveable { mutableStateOf(startSheet) }
    var month by rememberSaveable { mutableStateOf(java.time.YearMonth.from(today).toString()) }
    var picked by rememberSaveable { mutableStateOf(today.toString()) }
    val openDay = { d: LocalDate -> sheet = "dzien:$d" }
    val calendar = CyMonthState(java.time.YearMonth.parse(month), LocalDate.parse(picked), { month = it.toString() }, { picked = it.toString() })
    val charts = rememberCyChartState()

    val frame: @Composable (@Composable (Color) -> Unit, LazyListScope.() -> Unit) -> Unit = { hero, body -> CyFrame(tab, { tab = it }, modifier, listState, hero, body) }
    key(tab) {
        when (tab) {
            0 -> frame({ below -> CyToday(a, below, onAdd = { edit.change("Dodano początek okresu") { d -> d.withEntries(CyLog.toggle(d.entries, today, CyType.START)) } }, onCalendar = { tab = 1 }, onCopy = { sheet = "kopia" }) }) {
                if (CyText.state(a) == CyState.Ready) item { CyTodayBody(a, edit, openDay) }
            }
            1 -> frame({ below -> CyMonthHero(a, calendar, below) }) { item { CyMonthBody(a, calendar, openDay) } }
            2 -> frame({ below -> CyChartsHero(a, charts, below) { tab = 0 } }) { if (a.hist.cycles.isNotEmpty()) cyChartsBody(a, edit) }
            else -> frame({ CyDataHero(a) }) { item { CyDataBody(a, cykl, store, edit, { sheet = it }, onOpenReport) } }
        }
    }
    when {
        sheet.startsWith("dzien:") -> LocalDate.parse(sheet.removePrefix("dzien:")).let { d -> key(d) { CyDaySheet(a, d, edit) { sheet = "" } } }
        sheet.isNotEmpty() -> CyDataSheet(sheet, a, store, edit) { sheet = "" }
    }
}

/** Menu na górze, pod nim kobaltowe pole [hero] (dostaje kolor tła pod sobą) i treść; na szerokim ekranie pole ma osobną kolumnę po lewej. */
@Composable
private fun CyFrame(tab: Int, onTab: (Int) -> Unit, modifier: Modifier, listState: LazyListState?, hero: @Composable (Color) -> Unit, body: LazyListScope.() -> Unit) {
    val menu: @Composable () -> Unit = {
        RangesOnHero(ChartRanges(CYKL_TABS, tab, onTab), Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp), Role.Tab)
    }
    val state = listState ?: rememberLazyListState()
    val pad = LocalBarPadding.current; val rail = LocalRailPadding.current
    if (heroBeside) Row(modifier.fillMaxSize()) {
        Column(Modifier.weight(0.56f).fillMaxHeight().background(pal.hero).padding(start = rail)) {
            menu()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 10.dp + if (rail > 0.dp) 0.dp else pad)) { hero(pal.hero) }
        }
        LazyColumn(Modifier.weight(0.44f), state, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp + pad), content = body)
    } else Column(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().background(pal.hero)) { menu() }
        LazyColumn(Modifier.weight(1f), state, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp + pad)) {
            item(key = "pole") { Box(Modifier.fullBleed(16.dp)) { hero(pal.bg) } }
            body()
        }
    }
}

/**
 * Kobaltowe pole z kartą zachodzącą na jego dolną krawędź: tło sięga [into] od góry karty (null: do jej połowy), a dalej jest kolor ekranu.
 * Karta dostaje stan rozmycia z samym tłem, więc wysokość karty może rosnąć z czcionką.
 */
@Composable
internal fun HeroWithCard(below: Color, into: Dp? = null, content: @Composable () -> Unit, card: @Composable (HazeState) -> Unit) {
    val haze = rememberHazeState(); val hero = pal.hero
    var split by remember { mutableIntStateOf(0) }
    Layout(content = {
        Box(Modifier.hazeSource(haze).drawBehind { drawRect(below); drawRect(hero, size = Size(size.width, split.toFloat())) })
        Box(Modifier.fillMaxWidth()) { content() }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { card(haze) }
    }) { m, c ->
        val loose = c.copy(minHeight = 0)
        val top = m[1].measure(loose); val low = m[2].measure(loose)
        val h = top.height + low.height
        split = top.height + minOf(into?.roundToPx() ?: (low.height / 2), low.height)
        val back = m[0].measure(Constraints.fixed(c.maxWidth, h))
        layout(c.maxWidth, h) { back.place(0, 0); top.place(0, 0); low.place(0, top.height) }
    }
}

/** Duża wartość z podpisem i zdanie pod nią, wspólne dla pól Dziś i Wykresy. */
@Composable
internal fun HeroHead(value: String, caption: String, sentence: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 6.dp).semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(value, Modifier.alignByBaseline(), maxLines = 1, style = TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.heroInk))
            Text(caption, Modifier.weight(1f).alignByBaseline(), style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium, color = pal.heroInk))
        }
        if (sentence.isNotEmpty()) Text(sentence, style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = pal.heroInk2))
    }
}

/** Pole bez wykresu: tytuł, wyjaśnienie i czynności. */
@Composable
internal fun HeroMessage(title: String, text: String, bottom: Dp = 22.dp, actions: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().background(pal.hero).padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = bottom), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.semantics { heading() }, style = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = pal.heroInk))
        Text(text, style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = pal.heroInk2))
        actions()
    }
}

/** Przycisk na kobaltowym polu: [strong] = pełne tło w kolorze tekstu, inaczej półprzezroczysty z obwódką. */
@Composable
internal fun HeroButton(text: String, strong: Boolean, onClick: () -> Unit, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(if (strong) pal.heroInk else pal.heroInk.copy(alpha = 0.14f)).border(1.dp, pal.heroInk.copy(alpha = if (strong) 1f else 0.28f), shape)
            .clickableButton(onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (strong) (if (pal.dark) pal.bg else pal.hero) else pal.heroInk
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) PhIcon(icon, size = 20.dp, tint = ink)
            Text(text, Modifier.weight(1f, fill = false), textAlign = TextAlign.Center, style = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = ink))
        }
    }
}

// ---------- Dziś ----------

@Composable
private fun CyToday(a: CyAnalysis, below: Color, onAdd: () -> Unit, onCalendar: () -> Unit, onCopy: () -> Unit) {
    when (CyText.state(a)) {
        CyState.Empty -> HeroMessage("Zacznij od początku okresu", "Zaznacz pierwszy dzień ostatniego okresu, a tu pojawi się dzień cyklu i prognoza. Możesz też wczytać plik z dziennikiem.") {
            HeroButton("Okres zaczął się dziś", true, onAdd); HeroButton("Wskaż dzień w kalendarzu", false, onCalendar); HeroButton("Wczytaj dziennik z pliku", false, onCopy)
        }
        CyState.Stale -> {
            val last = a.hist.lastStart!!
            HeroMessage("Brak świeżych wpisów", "Ostatni zapisany początek okresu: ${plDate(last)} (${ChronoUnit.DAYS.between(last, a.today)} dni temu). Prognoza potrzebuje niedawnych danych.") {
                HeroButton("Okres zaczął się dziś", true, onAdd); HeroButton("Wskaż dzień w kalendarzu", false, onCalendar)
            }
        }
        CyState.Ready -> {
            val wave: @Composable () -> Unit = { Column(Modifier.padding(bottom = 10.dp)) {
                HeroHead(a.cycleDay.toString(), CyText.caption(a), CyText.sentence(a))
                val days = remember(a) { CyText.curve(a) }
                var at by rememberSaveable { mutableStateOf("") }
                val sel = days.indexOfFirst { it.date.toString() == at }.let { i -> if (i >= 0) i else days.indexOfFirst { it.date == a.today }.coerceAtLeast(0) }
                CyWave(days, a.today, sel) { at = days[it].date.toString() }
            } }
            // na szerokim ekranie karta jest w prawej kolumnie, żeby cała krzywa mieściła się bez przewijania
            if (heroBeside) wave() else HeroWithCard(below, content = wave) { haze ->
                Box(Modifier.fillMaxWidth().glass(haze, RoundedCornerShape(26.dp), pal.glass.copy(alpha = pal.glass.alpha + 0.08f)).padding(16.dp)) { Facts(a, glassInk2) }
            }
        }
    }
}

@Composable
private fun Facts(a: CyAnalysis, ink2: Color = pal.ink2) {
    val next = remember(a) { CyText.nextPeriod(a) }; val win = remember(a) { CyText.window(a) }
    if (tightWidth) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Fact("Następny okres", next, ink2 = ink2); Fact("Okno płodne", win, ink2 = ink2) }
    else Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Fact("Następny okres", next, Modifier.weight(1f), ink2); Box(Modifier.width(1.dp).height(72.dp).background(pal.ctlLine.copy(alpha = 0.5f))); Fact("Okno płodne", win, Modifier.weight(1f), ink2)
    }
}

@Composable
private fun Fact(label: String, lines: List<String>, modifier: Modifier = Modifier, ink2: Color) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, color = ink2))
        // dłuższa data („24 grudnia – 1 stycznia”) przechodzi do drugiego wiersza zamiast maleć
        FitText(lines.first(), TextStyle(fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink), minSp = 17f)
        lines.drop(1).forEach { Text(it, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = TNUM, color = ink2)) }
    }
}

@Composable
private fun CyTodayBody(a: CyAnalysis, edit: CyEditor, openDay: (LocalDate) -> Unit) {
    val today = a.today; val day = a.day(today); val bleed = a.info(today).bleed
    Column(Modifier.padding(top = if (heroBeside) 0.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (heroBeside) LekiCard { Box(Modifier.padding(16.dp)) { Facts(a) } }
        CyText.overdueHint(a)?.let { Notice(it) }
        if (bleed && a.figo.anemia && day.flow == 0) Notice("Zapisz dziś obfitość. Przy anemii lekarz zapyta o ilość krwawienia, a zapis z dnia jest dokładniejszy niż pamięć.")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Zapisz dziś", Modifier.weight(1f).semantics { heading() }, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = pal.ink))
            LinkButton("Ból, obfitość, notatka", { openDay(today) })
        }
        val tiles = buildList {
            if (day.start || !bleed) add(CyType.START to "Start okresu")
            if (day.start || bleed) add(CyType.END to "Koniec okresu")
            add(CyType.SPOT to "Plamienie"); add(CyType.LH to "Test LH +"); add(CyType.SEX to "Stosunek"); add(CyType.PROT to "Zabezpieczenie"); add(CyType.HIM to "Solo")
        }
        CyTiles(tiles, { day.has(it) }) { type, label, on -> edit.change((if (on) "Dodano: " else "Usunięto: ") + label.lowercase()) { d -> d.withEntries(CyLog.toggle(d.entries, today, type)) } }
        CyText.saved(day.copy(start = false, end = false, spot = false, lh = false, sex = false, prot = false, solo = false)).takeIf { it.isNotEmpty() }?.let { Hint("Zapisano też: $it.") }
        Hint(CyText.DISCLAIMER)
        CyMore("Skąd ta prognoza") {
            CyLegend(true)
            remember(a) { CyText.notes(a) }.forEach { Text(it, style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = pal.ink2)) }
        }
    }
}

// ---------- wspólne ----------

/** Kafelki włącz/wyłącz w równych kolumnach; przy bardzo dużej czcionce dwie kolumny. */
@Composable
internal fun CyTiles(items: List<Pair<String, String>>, on: (String) -> Boolean, columns: Int = 3, onToggle: (String, String, Boolean) -> Unit) {
    val cols = if (tightWidth) 2 else columns
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (type, label) -> val sel = on(type); CyTile(label, sel, Modifier.weight(1f)) { onToggle(type, label, !sel) } }
                repeat(cols - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun CyTile(label: String, on: Boolean, modifier: Modifier = Modifier, role: Role = Role.Checkbox, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.height(52.dp + 14.dp * (androidx.compose.ui.platform.LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)).clip(shape).background(if (on) pal.accent else pal.surface).border(1.dp, if (on) pal.accent else pal.ctlLine, shape)
            .toggleable(on, role = role) { haptic.performHapticFeedback(if (on) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn); onClick() }.padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { FitText(label, TextStyle(fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = if (on) pal.accentInk else pal.ink), textAlign = TextAlign.Center, minSp = 9f, wrap = ' ' in label) }
}

/** Karta, która rozwija szczegóły po dotknięciu nagłówka. */
@Composable
internal fun CyMore(title: String, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    LekiCard {
        ExpandHeader(title, open) { open = !open }
        if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}
