package pl.asystent.leki.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.asystent.leki.BuildConfig
import pl.asystent.leki.Platform
import pl.asystent.leki.Store
import pl.asystent.leki.core.AiParts
import pl.asystent.leki.core.AiReport
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.BodyInfo
import pl.asystent.leki.core.DoctorReport
import pl.asystent.leki.core.EcgReport
import pl.asystent.leki.core.EcgSelection
import pl.asystent.leki.core.StudyParts
import pl.asystent.leki.core.StudySelection
import pl.asystent.leki.core.Markdown
import pl.asystent.leki.core.Period
import pl.asystent.leki.core.ReportParts
import pl.asystent.leki.core.firstDate
import pl.asystent.leki.core.hhmm
import pl.asystent.leki.core.plDate
import java.time.LocalDate

internal fun Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportScreen(s: AppState, store: Store, modifier: Modifier = Modifier, listState: LazyListState = rememberLazyListState(), initialMode: Int = 0) {
    val ctx = LocalContext.current
    val activeId by store.activeId.collectAsStateWithLifecycle()
    val revision by store.revision.collectAsStateWithLifecycle()
    val now by rememberNow()
    val today = now.toLocalDate()
    val toast = LocalToast.current
    val undo = LocalUndo.current
    var preset by rememberSaveable { mutableStateOf(30) }
    var fromStr by rememberSaveable { mutableStateOf("") }
    var toStr by rememberSaveable { mutableStateOf("") }
    var customRange by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var preview by remember { mutableStateOf(false) }
    var showAi by rememberSaveable { mutableStateOf(false) }
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf("") }
    val first = s.firstDate(today)
    val custom = if (fromStr.isNotEmpty() || toStr.isNotEmpty()) (fromStr.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) } to toStr.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }) else null
    val per = Period.resolve(preset, custom, today, first)
    // wyświetlamy stan z uwzględnieniem ukrytych modułów (ukryty moduł nie pokazuje swoich kart ani nie liczy się do „wybrano sekcje”)
    val rp = s.settings.effectiveRp()
    val ai = s.settings.effectiveAi()

    fun setRp(f: (ReportParts) -> ReportParts) = store.update { it.copy(settings = it.settings.copy(rp = f(it.settings.rp))) }
    fun setAi(f: (AiParts) -> AiParts) = store.update { it.copy(settings = it.settings.copy(ai = f(it.settings.ai))) }

    fun doc() = DoctorReport.document(DoctorReport.build(store.withSharedCykl(s, activeId), per, today, now), bw = s.settings.printBw)
    val printTitle = listOf("Raport", s.patient.trim(), today.toString()).filter { it.isNotEmpty() }.joinToString(" ")
    fun visit() {
        preset = 30; fromStr = ""; toStr = ""; customRange = false
        setRp { it.copy(bp = true, labs = true, labsPeriod = false, meds = true, plan = true, events = true, analysis = s.analyses.isNotEmpty(), ecg = true, studies = s.studies.isNotEmpty() && s.settings.labsOn, summary = true) }
        toast("Ustawiono ostatnie 30 dni i wszystkie dane")
    }
    // tekst dla AI powstaje tylko na jego karcie
    val aiText = if (mode == 1) remember(s, per, today, now.toLocalTime().hour, now.toLocalTime().minute, activeId, revision) {
        AiReport.build(store.withSharedCykl(s, activeId), per, today, now, BuildConfig.VERSION_NAME)
    } else ""

    val content: LazyListScope.() -> Unit = {
        item {
            Column(Modifier.padding(top = if (heroBeside) 0.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LekiCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardHead("Okres", shortRange(per), Ph.CalendarBlank, if (customRange) "Ukryj własny zakres dat" else "Wybierz własny zakres dat") { customRange = !customRange }
                    SegRow(listOf("7 dni", "14 dni", "30 dni", "Wszystko"), if (custom != null) -1 else listOf(7, 14, 30, 0).indexOf(preset),
                        { preset = listOf(7, 14, 30, 0)[it]; fromStr = ""; toStr = ""; customRange = false })
                    if (customRange) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DateField("Od", per.from, { fromStr = it.toString(); if (toStr.isEmpty()) toStr = per.to.toString() }, Modifier.weight(1f))
                        DateField("Do", per.to, { toStr = it.toString(); if (fromStr.isEmpty()) fromStr = per.from.toString() }, Modifier.weight(1f))
                    }
                }
            }
            if (mode == 0) LekiCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardHead("Układ", if (rp.compact) "zwarte tabele" else "każdy pomiar i wykresy")
                    SegRow(listOf("Oszczędny", "Pełny"), if (rp.compact) 0 else 1, { i -> setRp { it.copy(compact = i == 0) } }, Modifier.padding(top = 4.dp))
                    SwitchLine("Strona „w skrócie”", "Najważniejsze liczby i miejsce na notatki", rp.summary) { on -> setRp { it.copy(summary = on) } }
                    SwitchLine("Druk czarno-biały", "Drukarka laserowa, mniej tonera", s.settings.printBw) { on -> store.update { it.copy(settings = it.settings.copy(printBw = on)) } }
                }
            }
            }
        }
        if (mode == 0) {
            item {
                val bpCount = s.bp.count { it.date in per.from..per.to }
                val labCount = s.markers.count { m -> s.labs.any { it.marker == m.id && if (rp.labsPeriod) it.date in per.from..per.to else it.date <= per.to } }
                Column(Modifier.padding(top = 12.dp)) {
                    LekiCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val shown = listOfNotNull(
                                rp.bp.takeIf { s.settings.bpOn }, rp.labs.takeIf { s.settings.labsOn }, rp.meds, rp.plan, rp.events, rp.analysis, rp.ecg.takeIf { s.settings.labsOn },
                                rp.studies.takeIf { s.settings.labsOn && s.studies.isNotEmpty() }, rp.cykl.takeIf { s.settings.cyklOn && !store.cyklOf(activeId).isEmpty },
                            )
                            CardHead("Zawartość", "${shown.count { it }} z ${shown.size}")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                if (s.settings.bpOn) ToggleChip("Ciśnienie" + if (bpCount > 0) " ($bpCount)" else "", rp.bp) { setRp { it.copy(bp = !it.bp) } }
                                if (s.settings.labsOn) ToggleChip("Wyniki badań" + if (labCount > 0) " ($labCount)" else "", rp.labs) { setRp { it.copy(labs = !it.labs) } }
                                ToggleChip("Przyjmowanie leków", rp.meds) { setRp { it.copy(meds = !it.meds) } }
                                ToggleChip("Lista leków", rp.plan) { setRp { it.copy(plan = !it.plan) } }
                                ToggleChip("Kontrole", rp.events) { setRp { it.copy(events = !it.events) } }
                                ToggleChip("Analiza AI", rp.analysis) { setRp { it.copy(analysis = !it.analysis) } }
                                if (s.settings.labsOn) ToggleChip("EKG z zegarka", rp.ecg) { setRp { it.copy(ecg = !it.ecg) } }
                                if (s.settings.labsOn && s.studies.isNotEmpty()) ToggleChip("Badania opisowe (${s.studies.size})", rp.studies) { setRp { it.copy(studies = !it.studies) } }
                                if (s.settings.cyklOn && !store.cyklOf(activeId).isEmpty) ToggleChip("Podsumowanie cyklu", rp.cykl) { setRp { it.copy(cykl = !it.cykl) } }
                            }
                            if (rp.labs && s.settings.labsOn) {
                                ToggleChip("Badania tylko z wybranego okresu", rp.labsPeriod) { setRp { it.copy(labsPeriod = !it.labsPeriod) } }
                                Hint("Bez tego raport pokazuje całą historię wyników do końca okresu.")
                            }
                        }
                    }
                    if (rp.ecg) EcgPicker(s, rp, per, today, now, ctx, EcgSelection.AUTO_DOCTOR) { f -> setRp(f) }
                    if (rp.studies && s.settings.labsOn && s.studies.isNotEmpty()) StudyPicker(s, rp, per, true) { f -> setRp(f) }
                    if (rp.analysis || s.analyses.isNotEmpty()) {
                        Overline("Analiza AI jako uzupełnienie", Modifier.padding(top = 18.dp))
                        if (!rp.analysis) Hint("Analiza AI jest teraz wyłączona w raporcie (pigułka „Analiza AI” powyżej). Analizy możesz mimo to edytować i usuwać.", Modifier.padding(bottom = 6.dp))
                        val picked = s.reportAnalysis()
                        if (s.analyses.isEmpty()) {
                            BodyText("Wklej odpowiedź AI na raport z karty „Dla AI” albo wczytaj ją z pliku Markdown, a trafi na koniec raportu dla lekarza (opisana jako analiza AI).")
                        } else LekiCard {
                            s.analyses.sortedByDescending { it.date }.forEachIndexed { i, a ->
                                if (i > 0) Divider()
                                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        CheckRow(a.title, picked?.id == a.id, { setRp { it.copy(analysisId = a.id) } }, subtitle = plDate(a.date) + ", " + Markdown.selected(a.text, a.excluded).length + " z " + a.text.length + " znaków")
                                    }
                                    if (!snugWidth) LekiButton("Edytuj", { editId = a.id; editorOpen = true }, small = true)
                                    DeleteIcon("Usuń analizę: ${a.title}") { deleteAnalysisWithUndo(store, a, undo) }
                                }
                                if (snugWidth) LekiButton("Edytuj", { editId = a.id; editorOpen = true }, Modifier.padding(start = 48.dp, bottom = 10.dp), small = true)
                            }
                        }
                        LekiButton(if (s.analyses.isEmpty()) "Wklej lub wczytaj odpowiedź AI" else "Dodaj kolejną analizę", { editId = ""; editorOpen = true }, Modifier.padding(top = 10.dp), tonal = true, icon = Ph.Plus)
                    }
                }
            }
        } else {
            item {
                Column(Modifier.padding(top = 6.dp)) {
                    Overline("Co dołączyć", Modifier.padding(top = 12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        ToggleChip("Leki i harmonogram", ai.meds) { setAi { it.copy(meds = !it.meds) } }
                        ToggleChip("Zmiany dawek", ai.history) { setAi { it.copy(history = !it.history) } }
                        ToggleChip("Zgodność z planem", ai.adherence) { setAi { it.copy(adherence = !it.adherence) } }
                        if (s.settings.bpOn) ToggleChip("Ciśnienie", ai.bp) { setAi { it.copy(bp = !it.bp) } }
                        if (s.settings.labsOn) ToggleChip("Badania", ai.labs) { setAi { it.copy(labs = !it.labs) } }
                        ToggleChip("Kontrole", ai.events) { setAi { it.copy(events = !it.events) } }
                        ToggleChip("Moje notatki", ai.notes) { setAi { it.copy(notes = !it.notes) } }
                        if (s.settings.labsOn) ToggleChip("EKG z zegarka", ai.ecg) { setAi { it.copy(ecg = !it.ecg) } }
                        if (s.settings.labsOn && s.studies.isNotEmpty()) ToggleChip("Badania opisowe i obrazowe", ai.studies) { setAi { it.copy(studies = !it.studies) } }
                        if (s.settings.cyklOn && !store.cyklOf(activeId).isEmpty) ToggleChip("Podsumowanie cyklu", ai.cykl) { setAi { it.copy(cykl = !it.cykl) } }
                        if (BodyInfo.describe(s.settings, today) != null) ToggleChip("Wiek, masa, wzrost", ai.profile) { setAi { it.copy(profile = !it.profile) } }
                        ToggleChip("Imię i nazwisko", ai.name) { setAi { it.copy(name = !it.name) } }
                    }
                    if (ai.ecg && s.settings.labsOn) EcgPicker(s, s.settings.rp, per, today, now, ctx, EcgSelection.AUTO_AI) { f -> setRp(f) }
                    if (ai.studies && s.settings.labsOn && s.studies.isNotEmpty()) StudyPicker(s, s.settings.rp, per, false) { f -> setRp(f) }
                    Text("Szczegółowość odpowiedzi AI", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2), modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
                    SegRow(listOf("Krótko (ok. 1 strony)", "Szczegółowo"), ai.detail, { setAi { a -> a.copy(detail = it) } })
                    Hint("Polecenie prosi model o odpowiedź w stałym formacie (nagłówki, tabele, ramki Pilne i Do omówienia, plakietki ważności), który aplikacja ostyluje w raporcie dla lekarza.", Modifier.padding(top = 6.dp))
                    var context by remember(activeId, revision) { mutableStateOf(ai.context) }
                    LekiField("Kontekst medyczny (opcjonalnie)", context, { context = it.take(2000); setAi { a -> a.copy(context = it.take(2000)) } },
                        Modifier.padding(top = 18.dp), singleLine = false, minLines = 3, placeholder = "np. płeć, choroby, alergie, leki bez recepty i suplementy, godziny posiłków (wiek, masę ciała i wzrost podaj w Ustawieniach)")
                    Hint("Im więcej kontekstu, tym trafniejsza analiza. Nie wpisuj danych, których nie chcesz ujawniać. Imię jest domyślnie pomijane.", Modifier.padding(top = 6.dp))
                    LinkButton((if (showAi) "▾ " else "▸ ") + "Podgląd treści", { showAi = !showAi }, Modifier.padding(top = 4.dp))
                    if (showAi) LekiField("", aiText, {}, readOnly = true, singleLine = false, minLines = 8, mono = true)
                    LinkButton("Wklej lub wczytaj odpowiedź AI do raportu dla lekarza", { editId = ""; editorOpen = true }, Modifier.padding(top = 4.dp))
                    Hint("Długość: ${"%,d".format(java.util.Locale.forLanguageTag("pl"), aiText.length)} znaków (około ${Math.round(aiText.length / 3.5 / 100) * 100} tokenów). Odpowiedź AI to pomoc w przygotowaniu pytań do lekarza lub farmaceuty, a nie porada medyczna.")
                }
            }
        }
    }

    val open = { if (rp.any) preview = true }
    val switcher: @Composable () -> Unit = {
        RangesOnHero(ChartRanges(listOf("Dla lekarza", "Dla AI"), mode) { mode = it }, Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp), Role.Tab)
    }
    val hero: @Composable (Color, Dp) -> Unit = { below, sheets ->
        if (mode == 0) ReportHero(s, per, today, now, below, sheets, open, ::visit)
        else Column(Modifier.fillMaxWidth().background(pal.hero).padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Tekst do dowolnego modelu AI", Modifier.semantics { heading() }, style = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, color = pal.heroInk))
            Text("Polecenie i dane do analizy interakcji, pór dnia, dawek i badań. Powstaje na telefonie i opuszcza go dopiero, gdy go skopiujesz lub udostępnisz.", style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = pal.heroInk2))
        }
    }
    val glass = rememberHazeState()
    val pad = LocalBarPadding.current; val rail = LocalRailPadding.current
    val listBottom = 28.dp + ACTIONS_HEIGHT + pad
    Box(modifier.fillMaxSize()) {
        if (heroBeside) Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(0.46f).fillMaxHeight().background(pal.hero).padding(start = rail)) {
                switcher()
                BoxWithConstraints(Modifier.weight(1f)) {
                    // pigułka stoi na dole pola, więc strony dostają resztę wysokości
                    val h = (maxHeight - 45.dp - if (rail > 0.dp) 0.dp else pad).coerceAtLeast(120.dp)
                    Box(Modifier.verticalScroll(rememberScrollState())) { hero(pal.hero, h) }
                }
            }
            Box(Modifier.weight(0.54f)) {
                LazyColumn(Modifier.fillMaxSize().hazeSource(glass), listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = listBottom), content = content)
                BottomFade(Modifier.align(Alignment.BottomCenter), pad + ACTIONS_HEIGHT + 22.dp)
                Actions(mode, glass, rp.any, Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = pad + 10.dp), { open() }, { ctx.findActivity()?.let { a -> Platform.printHtml(a, printTitle, doc()) } },
                    { Platform.copyText(ctx, "Raport dla AI", aiText); toast("Skopiowano raport dla AI") }, { Platform.shareFile(ctx, "leki-raport-ai-$today.md", aiText, "text/markdown", "Raport dla AI") })
            }
        } else {
            Column(Modifier.fillMaxSize().hazeSource(glass)) {
                Box(Modifier.fillMaxWidth().background(pal.hero)) { switcher() }
                LazyColumn(Modifier.weight(1f), listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottom)) {
                    item(key = "pole") { Box(Modifier.fullBleed(16.dp)) { hero(pal.bg, 212.dp) } }
                    content()
                }
            }
            BottomFade(Modifier.align(Alignment.BottomCenter), pad + ACTIONS_HEIGHT + 22.dp)
            Actions(mode, glass, rp.any, Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = pad), { open() }, { ctx.findActivity()?.let { a -> Platform.printHtml(a, printTitle, doc()) } },
                { Platform.copyText(ctx, "Raport dla AI", aiText); toast("Skopiowano raport dla AI") }, { Platform.shareFile(ctx, "leki-raport-ai-$today.md", aiText, "text/markdown", "Raport dla AI") })
        }
    }

    if (editorOpen) AnalysisEditor(s.analysis(editId), store, today) { editorOpen = false; editId = "" }

    if (preview) {
        val html = remember(s, per, today, now.toLocalTime().hour, now.toLocalTime().minute, activeId, revision) {
            doc()
        }
        FullScreenDialog("Podgląd raportu", { preview = false }) {
            LekiButton("Drukuj / zapisz PDF", { ctx.findActivity()?.let { a -> Platform.printHtml(a, printTitle, html) } }, Modifier.fillMaxWidth(), primary = true, icon = Ph.Printer)
            ReportWebView(html, Modifier.fillMaxWidth())
        }
    }
}

/** Miejsce, które zajmują pływające przyciski nad paskiem nawigacji. */
internal val ACTIONS_HEIGHT = 62.dp

private fun shortRange(per: Period): String = (if (per.from.year == per.to.year) pl.asystent.leki.core.shortDate(per.from) else plDate(per.from)) + " – " + plDate(per.to)

/** Tytuł karty z krótką informacją po prawej; z [icon] informacja jest przyciskiem ([action] mówi czytnikowi ekranu, co robi). */
@Composable
private fun CardHead(title: String, info: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, action: String = "", onClick: () -> Unit = {}) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.semantics { heading() }.padding(end = 10.dp), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.ink))
        if (icon == null) Text(info, style = TextStyle(fontSize = 13.5.sp, fontFeatureSettings = TNUM, color = pal.ink2))
        else Row(
            Modifier.clip(GlassPill).background(pal.accentSoft).clickable(role = Role.Button, onClickLabel = action, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(info, style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = pal.accent))
            PhIcon(icon, size = 18.dp, tint = pal.accent)
        }
    }
}

/** Przełącznik z opisem; dotknąć można całego wiersza. */
@Composable
private fun SwitchLine(title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            Text(text, style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, color = pal.ink2))
        }
        Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, checkedThumbColor = pal.accentInk, uncheckedTrackColor = pal.sunken, uncheckedBorderColor = pal.ctlLine, uncheckedThumbColor = pal.ink3))
    }
}

/** Treść znika pod pływającymi przyciskami, zamiast wystawać między nimi. */
@Composable
private fun BottomFade(modifier: Modifier, height: Dp) =
    Box(modifier.fillMaxWidth().height(height).background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to pal.bg.copy(alpha = 0f), 0.45f to pal.bg.copy(alpha = 0.9f), 1f to pal.bg)))

/** Pływające przyciski: podgląd i druk albo udostępnienie i kopiowanie tekstu dla AI. */
@Composable
private fun Actions(mode: Int, haze: HazeState, enabled: Boolean, modifier: Modifier, onPreview: () -> Unit, onPrint: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit) {
    Row(modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mode == 0) {
            ActionPill("Podgląd", Ph.Eye, haze, Modifier.weight(1f), false, enabled, onPreview); ActionPill("Drukuj / PDF", Ph.Printer, haze, Modifier.weight(1.4f), true, enabled, onPrint)
        } else {
            ActionPill("Udostępnij", Ph.ShareNetwork, haze, Modifier.weight(1f), false, true, onShare); ActionPill("Kopiuj", Ph.Copy, haze, Modifier.weight(1f), true, true, onCopy)
        }
    }
}

@Composable
private fun ActionPill(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, haze: HazeState, modifier: Modifier, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val fg = (if (primary) pal.accentInk else pal.ink).copy(alpha = if (enabled) 1f else 0.55f)
    Row(
        // pod szkłem przewijają się karty z tekstem, więc krycie jest wyższe niż w pasku nawigacji
        modifier.shadow(8.dp, GlassPill).then(if (primary) Modifier.clip(GlassPill).background(pal.accent) else Modifier.glass(haze, GlassPill, pal.glass.copy(alpha = 0.88f), floor = 0.82f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (!tightWidth) { PhIcon(icon, Modifier.padding(end = 8.dp), size = 20.dp, tint = fg) }
        FitText(text, TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = fg), textAlign = androidx.compose.ui.text.style.TextAlign.Center, minSp = 11f, wrap = false)
    }
}

/** Podgląd raportu jako strona HTML (ta sama, którą drukujemy). */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ReportWebView(html: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth().height(600.dp),
        factory = { c ->
            WebView(c).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                setBackgroundColor(android.graphics.Color.WHITE)
            }
        },
        update = { it.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null) },
        onRelease = { it.destroy() },
    )
}

/**
 * Wybór zapisów EKG do raportów (dla lekarza i dla AI): domyślnie najnowsze z okresu, po dotknięciu zapisu przechodzi się do wyboru ręcznego,
 * np. tylko najgorszych zapisów. Przycisk PDF zapisuje pojedynczy zapis osobno.
 */
@Composable
private fun EcgPicker(s: AppState, rp: ReportParts, per: Period, today: LocalDate, now: java.time.LocalDateTime, ctx: Context, autoCount: Int, setRp: ((ReportParts) -> ReportParts) -> Unit) {
    val inPeriod = EcgSelection.inPeriod(s, per)
    if (inPeriod.isEmpty()) return
    val picked = EcgSelection.forReport(s, per, rp.ecgIds, autoCount).chosen.map { it.id }.toSet()
    Overline("EKG do raportu z wybranego okresu", Modifier.padding(top = 18.dp))
    LekiCard {
        inPeriod.forEachIndexed { i, e ->
            if (i > 0) Divider()
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    CheckRow(
                        plDate(e.date) + ", " + e.time.hhmm(), e.id in picked,
                        { setRp { r -> r.copy(ecgIds = EcgSelection.toggled(s, per, r.ecgIds, e.id, autoCount)) } },
                        subtitle = listOf(if (e.watchHr > 0) "tętno ${e.watchHr}/min" else "", e.watchNote).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { "zapis EKG" },
                    )
                }
                LekiButton("PDF", {
                    ctx.findActivity()?.let { a -> Platform.printHtml(a, "EKG ${plDate(e.date)} ${e.time.hhmm()}", EcgReport.document(s, e, today, now), landscape = true) }
                }, small = true, tonal = true, icon = Ph.Printer)
            }
        }
    }
    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LinkButton("Zaznacz wszystkie", { setRp { it.copy(ecgIds = inPeriod.map { e -> e.id }) } })
        if (rp.ecgIds != null) LinkButton("Automatycznie (najnowsze)", { setRp { it.copy(ecgIds = null) } })
    }
    Hint(
        if (rp.ecgIds == null) "Bez wyboru do raportu dla lekarza trafia do ${EcgSelection.AUTO_DOCTOR} najnowszych zapisów z okresu, a do raportu dla AI do ${EcgSelection.AUTO_AI}. Zaznacz zapisy, które mają wejść do obu raportów, np. tylko te najgorsze."
        else "Do obu raportów (dla lekarza i dla AI) trafiają tylko zaznaczone zapisy z okresu: ${picked.size} z ${inPeriod.size}. Przycisk PDF zapisuje pojedyncze EKG osobno, w skali papieru (A4 poziomo, 25 mm/s i 10 mm/mV).",
        Modifier.padding(top = 6.dp),
    )
}

/**
 * Wybór badań opisowych i obrazowych do raportów: bez wyboru do raportu trafiają najnowsze badania z okresu, po zaznaczeniu tylko zaznaczone, niezależnie od daty
 * (wybór jest wspólny dla raportu dla lekarza i dla AI). [forDoctor]: podpowiedź mówi, że zdjęcia są tylko w raporcie dla lekarza.
 */
@Composable
private fun StudyPicker(s: AppState, rp: ReportParts, per: Period, forDoctor: Boolean, setRp: ((ReportParts) -> ReportParts) -> Unit) {
    val all = StudySelection.all(s)
    val picked = StudySelection.forReport(s, per, rp.studyIds).chosen.map { it.id }.toSet()
    Overline("Badania opisowe i obrazowe do raportu", Modifier.padding(top = 18.dp))
    if (forDoctor) SegRow(StudyParts.entries.map { it.label }, rp.studyParts.ordinal, { i -> setRp { it.copy(studyParts = StudyParts.entries[i]) } }, Modifier.padding(top = 4.dp, bottom = 10.dp))
    LekiCard {
        all.forEachIndexed { i, st ->
            if (i > 0) Divider()
            CheckRow(
                st.title, st.id in picked,
                { setRp { r -> r.copy(studyIds = StudySelection.toggled(s, per, r.studyIds, st.id)) } },
                subtitle = listOf(plDate(st.date), st.kind.label, if (st.images.isNotEmpty()) "${st.images.size} zdj." else "", if (st.date in per.from..per.to) "" else "poza okresem").filter { it.isNotEmpty() }.joinToString(", "),
            )
        }
    }
    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LinkButton("Zaznacz wszystkie", { setRp { it.copy(studyIds = all.map { st -> st.id }) } })
        if (rp.studyIds != null) LinkButton("Automatycznie (z okresu)", { setRp { it.copy(studyIds = null) } })
    }
    Hint(
        (if (rp.studyIds == null) "Bez wyboru do raportu trafia do ${StudySelection.AUTO_MAX} najnowszych badań z okresu. " else "Do raportów trafiają tylko zaznaczone badania, niezależnie od daty: ${picked.size} z ${all.size}. ") +
            (if (forDoctor) when (rp.studyParts) {
                StudyParts.All -> "W raporcie są opis, wnioski i zdjęcia."
                StudyParts.Text -> "W raporcie są opis i wnioski, bez zdjęć."
                StudyParts.Images -> "W raporcie są zdjęcia z podpisami, bez opisu i wniosków. Badanie bez zdjęć ma tylko tytuł i datę."
            } + " Tekst dla AI ma te same badania, zawsze sam opis i wnioski."
            else "Do tekstu dla AI idzie sam opis i wnioski, bez zdjęć. Lista badań jest wspólna z raportem dla lekarza."),
        Modifier.padding(top = 6.dp),
    )
}
