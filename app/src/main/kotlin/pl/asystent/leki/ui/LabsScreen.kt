package pl.asystent.leki.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.asystent.leki.Store
import pl.asystent.leki.core.labTimeline
import pl.asystent.leki.core.labFacts
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Lab
import pl.asystent.leki.core.Marker
import pl.asystent.leki.core.deleteLab
import pl.asystent.leki.core.deleteMarker
import pl.asystent.leki.core.labAxis
import pl.asystent.leki.core.labFlag
import pl.asystent.leki.core.labGroupSummary
import pl.asystent.leki.core.LabWindow
import pl.asystent.leki.core.labDays
import pl.asystent.leki.core.labGhost
import pl.asystent.leki.core.labTrend
import pl.asystent.leki.core.labWindow
import pl.asystent.leki.core.labsModel
import pl.asystent.leki.core.labsOf
import pl.asystent.leki.core.lnum
import pl.asystent.leki.core.markerUsed
import pl.asystent.leki.core.newId
import pl.asystent.leki.core.parseNum
import pl.asystent.leki.core.plDate
import pl.asystent.leki.core.plN
import pl.asystent.leki.core.deleteEcg
import pl.asystent.leki.core.rangeText
import pl.asystent.leki.core.saveEcg
import pl.asystent.leki.core.saveLab
import pl.asystent.leki.core.saveMarker
import java.time.LocalDate

@Composable
fun LabsScreen(s: AppState, store: Store, onImport: () -> Unit, modifier: Modifier = Modifier, listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(), initialMode: Int = 0, ui: LabsUi = rememberLabsUi(), initialOpen: String = "") {
    val toast = LocalToast.current
    val undo = LocalUndo.current
    var openId by rememberSaveable { mutableStateOf(initialOpen) }
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var labEdit by remember { mutableStateOf<Pair<Lab?, String>?>(null) } // (wynik do edycji lub null, id parametru)
    var markerEdit by remember { mutableStateOf<Marker?>(null) }
    var markerNew by remember { mutableStateOf(false) }
    var showNone by rememberSaveable { mutableStateOf(false) }
    var markersOpen by rememberSaveable { mutableStateOf(false) }
    var scan by remember { mutableStateOf(false) }
    var ecgDraft by remember { mutableStateOf<pl.asystent.leki.core.Ecg?>(null) }
    var ecgOpenId by rememberSaveable { mutableStateOf("") }
    var studyNew by remember { mutableStateOf(false) }
    var studyOpenId by rememberSaveable { mutableStateOf("") }
    val ecgImport = rememberEcgImporter { ecgDraft = it }
    val ecgHist = rememberHistoryState()
    val labHist = rememberHistoryState()
    val markerHist = rememberHistoryState()

    // data, której wyniki już nie istnieją (np. po usunięciu), wraca do „najnowszych”
    val labDays = s.labDays()
    val asOf = runCatching { LocalDate.parse(ui.asOf) }.getOrNull()?.takeIf { d -> labDays.any { it.first == d } }
    val today = LocalDate.now()
    val model = s.labsModel(ui.sortMode, asOf, ui.exact && asOf != null, ui.filter)
    fun openLab(l: Lab?, id: String) { if (s.markers.isEmpty()) toast("Najpierw dodaj parametr badania w Ustawieniach.") else labEdit = l to id }
    if (openId.isNotEmpty() && s.marker(openId) == null) openId = ""
    val open = s.marker(openId)
    // „wstecz” w szczegółach parametru wraca do listy badań, a nie do innej zakładki
    androidx.activity.compose.BackHandler(enabled = open != null) { openId = "" }

    val addAny = { openLab(null, model.order.firstOrNull() ?: s.markers.firstOrNull()?.id.orEmpty()) }
    val scanNow = { scan = true }

    if (open != null) {
        val row = pl.asystent.leki.core.LabRow(open, s.labsOf(open.id)); val list = row.list
        val ix = model.order.indexOf(open.id)
        // własne przewinięcie dla każdego parametru, więc powrót trafia w to samo miejsce listy
        val detailState = androidx.compose.runtime.key(open.id) { androidx.compose.foundation.lazy.rememberLazyListState() }
        // zakres czasu tylko przy wynikach z ponad roku i tylko taki, w którym coś jest
        val opts = remember(list, today) {
            if (list.size < 2 || java.time.temporal.ChronoUnit.DAYS.between(list.first().date, list.last().date) <= 366) listOf(LabWindow.All)
            else LabWindow.entries.filter { labWindow(list, it, today).isNotEmpty() }
        }
        val win = LabWindow.entries[ui.dwin.coerceIn(0, 2)].takeIf { it in opts } ?: LabWindow.All
        val ranges = if (opts.size < 2) null else ChartRanges(opts.map { if (it == LabWindow.All) "Całość" else it.label }, opts.indexOf(win)) { ui.dwin = opts[it].ordinal }
        val shown = remember(list, win, today) { labWindow(list, win, today) }
        val ghost = remember(list, shown) { if (shown.size >= 2) labGhost(list, shown.first().date, shown.last().date) else emptyList() }
        val timeline = remember(shown, ghost, open, ui.ghost) { labTimeline(shown, open, if (ui.ghost) ghost else emptyList()) }
        LabsFrame(ranges, detailState, modifier, detail = true, hero = {
            // stan wykresu (okno, celownik, pełny ekran) osobny dla każdego parametru
            androidx.compose.runtime.key(open.id) {
                LabDetailHero(row, ix, model.order.size, today, timeline?.let { labSpec(it, open, list.last()) }, ranges, if (ghost.isEmpty()) null else ui.ghost, { ui.ghost = it }, onBack = { openId = "" }, onStep = { openId = model.order[ix + it] })
            }
        }) {
            item {
                Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val facts = labFacts(shown, open)
                    if (facts != null && shown.size > 1) NumbersCard(listOf(
                        lnum(facts.min) to "najniższy", lnum(facts.max) to "najwyższy",
                        if (facts.ranged > 0) "${facts.inNorm} z ${facts.ranged}" to "w normie" else "${shown.size}" to plN(shown.size, "wynik", "wyniki", "wyników"),
                    ))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LekiButton("Dodaj wynik", { openLab(null, open.id) }, Modifier.weight(1f), primary = true, icon = Ph.Plus)
                        IconAction(if (open.pin) Ph.StarFill else Ph.Star, if (open.pin) "Odepnij parametr" else "Przypnij parametr na górze listy", {
                            store.update { st -> st.saveMarker(open.copy(pin = !open.pin)) }
                            toast(if (open.pin) "Odpięto parametr" else "Przypięto parametr na górze listy")
                        })
                        IconAction(Ph.Sliders, "Zmień nazwę lub zakres", { markerEdit = open })
                    }
                    val trend = labTrend(open, list)
                    if (trend != null) Hint("Tendencja: ${trend.text}. Opis dotyczy liczb, nie oceny zdrowotnej.")
                    if (ghost.isNotEmpty() && ui.ghost) Hint("Przerywana linia: wyniki sprzed roku, przesunięte o rok, żeby porównać ten sam okres.")
                    if (timeline?.bands?.isNotEmpty() == true) Hint("Jaśniejszy pas to norma: z danego badania, a gdy jej nie podano, z ustawień parametru (orientacyjna, bo laboratoria mają własne zakresy).")
                }
            }
            // do 12 wyników zwykła lista, dłuższą historię parametru dzieli widok Dni | Tygodnie | Miesiące
            if (list.size in 1..12) item {
                Column(Modifier.padding(top = 18.dp)) {
                    Text("Wyniki, od najnowszego", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.ink2), modifier = Modifier.padding(bottom = 6.dp))
                    LekiCard { LabResultRows(list.reversed(), open) { openLab(it, it.marker) } }
                }
            } else if (list.size > 12) historyList(
                "labm", "Wyniki, od najnowszego",
                list.reversed().let { l -> if (markerHist.flagOnly) l.filter { labFlag(it, open).isNotEmpty() } else l },
                markerHist, today, { it.date }, "Tylko poza zakresem", "Pokaż wszystkie", "Brak wyników poza zakresem odniesienia.",
                { labGroupSummary(it, listOf(open)) }, 365,
            ) { rows -> LabResultRows(rows, open) { openLab(it, it.marker) } }
        }
    } else LabsFrame(ChartRanges(LAB_TABS, mode) { mode = it }, listState, modifier, hero = {
        when {
            mode == 3 -> StudiesHero(s, today) { studyNew = true }
            mode == 2 -> EcgHero(s, today) { ecgImport() }
            labDays.isEmpty() -> HeroMessage("Dodaj pierwsze wyniki", "Zrób zdjęcie wydruku z laboratorium albo wczytaj plik PDF. Aplikacja odczyta liczby na telefonie, a Ty sprawdzisz je przed zapisaniem.", bottom = 6.dp) {
                HeroButton("Skanuj wyniki", true, scanNow, Ph.Scan); HeroButton("Dodaj ręcznie", false, addAny, Ph.Plus)
            }
            mode == 1 -> LabsCountHero(labDays.size, plN(labDays.size, "dzień z wynikami", "dni z wynikami", "dni z wynikami"), labDays.first().let { (d, n) -> "ostatni ${dayText(d, today)}, $n\u00A0${plN(n, "wynik", "wyniki", "wyników")}" }, action = { HeroIcon(Ph.Table, "Tabela: parametry i dni", selected = ui.table) { ui.table = !ui.table } }) { ScanButtons(scanNow, addAny) }
            else -> LabsOverviewHero(remember(model.withResults) { labAxis(model.withResults) }, asOf, today, ui.dot, ui.tools, { ui.dot = it }, { openId = it }, { ui.tools = !ui.tools }, scanNow, addAny)
        }
    }) {
        when (mode) {
            3 -> studiesSection(s, onOpen = { studyOpenId = it }, onDelete = { id -> s.study(id)?.let { deleteStudyWithUndo(store, it, undo, toast) } })
            2 -> ecgSection(s, ecgHist, today, onOpen = { ecgOpenId = it }, onDelete = { id -> s.ecg(id)?.let { e -> store.update { it.deleteEcg(id) }; undo("Usunięto EKG z ${plDate(e.date)}") { store.update { it.saveEcg(e) } } } })
            1 -> if (labDays.isNotEmpty()) {
                if (ui.table) item { LabMap(s, ui) { openId = it } } else labsByDate(s, labHist, today) { openLab(it, it.marker) }
            }
            else -> overview(s, model, ui, labDays, asOf?.toString().orEmpty(), today, showNone, { showNone = !showNone }, { openId = it }, { openLab(null, it) })
        }
        if (mode < 2) item {
            Column(Modifier.padding(top = 18.dp)) {
                LinkButton("Parametry badań: nazwy, jednostki, zakresy ›", { markersOpen = true })
                LinkButton("Dołącz wyniki z pliku (np. przygotowanego z Diagnostyki)", onImport)
            }
        }
    }

    if (scan) ScanDialog(s, store, onClose = { scan = false })
    ecgDraft?.let { EcgEditor(it, true, store) { ecgDraft = null } }
    s.ecg(ecgOpenId)?.let { EcgEditor(it, false, store) { ecgOpenId = "" } }
    if (studyNew) StudyEditor(null, store) { studyNew = false }
    s.study(studyOpenId)?.let { StudyEditor(it, store) { studyOpenId = "" } }
    labEdit?.let { (lab, markerId) ->
        LabEditor(s, lab, markerId, onSave = { store.update { st -> st.saveLab(it) }; labEdit = null; toast("Zapisano wynik") },
            onDelete = { id ->
                s.labs.firstOrNull { it.id == id }?.let { l ->
                    store.update { it.deleteLab(id) }; labEdit = null
                    undo("Usunięto wynik z ${plDate(l.date)}") { store.update { it.saveLab(l) } }
                }
            }, onDismiss = { labEdit = null })
    }
    if (markersOpen) MarkersDialog(s, onEdit = { markerEdit = it }, onNew = { markerNew = true }, onClose = { markersOpen = false })
    if (markerEdit != null || markerNew) MarkerEditor(s, markerEdit, onSave = { store.update { st -> st.saveMarker(it) }; markerEdit = null; markerNew = false; toast("Zapisano parametr") },
        onDelete = { id -> store.update { it.deleteMarker(id) }; markerEdit = null; markerNew = false; toast("Usunięto parametr") }, onDismiss = { markerEdit = null; markerNew = false })
}

@Composable
internal fun LabEditor(s: AppState, lab: Lab?, markerId: String, onSave: (Lab) -> Unit, onDelete: (String) -> Unit, onDismiss: () -> Unit) {
    var marker by remember { mutableStateOf(s.marker(markerId)?.id ?: s.markers.first().id) }
    var value by remember { mutableStateOf(lab?.let { lnum(it.value) } ?: "") }
    var date by remember { mutableStateOf(lab?.date ?: LocalDate.now()) }
    var note by remember { mutableStateOf(lab?.note ?: "") }
    var lo by remember { mutableStateOf(lab?.lo?.let { lnum(it) } ?: "") }
    var hi by remember { mutableStateOf(lab?.hi?.let { lnum(it) } ?: "") }
    var err by remember { mutableStateOf("") }
    val m = s.marker(marker)
    FullScreenDialog(if (lab != null) "Edycja wyniku" else "Nowy wynik", onDismiss) {
        DropdownField("Parametr", s.markers.map { it.id to it.name }, marker, { marker = it })
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LekiField("Wynik" + if (!m?.unit.isNullOrEmpty()) ", ${m!!.unit}" else "", value, { value = it }, Modifier.weight(1f), keyboard = KeyboardType.Decimal, mono = true)
            DateField("Data", date, { date = it }, Modifier.weight(1f))
        }
        LekiField("Notatka (opcjonalnie)", note, { note = it }, placeholder = "np. na czczo, laboratorium")
        Column {
            Text("Zakres z tego badania (opcjonalnie)", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2), modifier = Modifier.padding(bottom = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LekiField("", lo, { lo = it }, Modifier.weight(1f), placeholder = "od", keyboard = KeyboardType.Decimal, mono = true)
                LekiField("", hi, { hi = it }, Modifier.weight(1f), placeholder = "do", keyboard = KeyboardType.Decimal, mono = true)
            }
            Hint("Laboratoria i wiek zmieniają normy. Wpisz zakres z wyniku, jeśli różni się od zakresu parametru; ten wynik będzie oceniany według niego, a pozostałe według zakresu parametru.", Modifier.padding(top = 6.dp))
        }
        ErrorText(err)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LekiButton("Anuluj", onDismiss, Modifier.weight(1f))
            LekiButton("Zapisz", {
                val n = parseNum(value); val l = parseNum(lo); val h = parseNum(hi)
                err = when {
                    m == null -> "Wybierz parametr."
                    n == null || n < 0 || n > 100000 -> "Wpisz wynik jako liczbę, np. 4,2."
                    lo.isNotBlank() && l == null -> "Dolna granica zakresu musi być liczbą."
                    hi.isNotBlank() && h == null -> "Górna granica zakresu musi być liczbą."
                    l != null && h != null && l >= h -> "Dolna granica zakresu musi być mniejsza od górnej."
                    else -> ""
                }
                if (err.isEmpty()) onSave(Lab(lab?.id ?: newId(), date, marker, n!!, note.trim(), l, h))
            }, Modifier.weight(1f), primary = true)
        }
        if (lab != null) LinkButton("Usuń wynik", { onDelete(lab.id) }, danger = true)
    }
}

@Composable
fun MarkerEditor(s: AppState, m: Marker?, onSave: (Marker) -> Unit, onDelete: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(m?.name ?: "") }
    var unit by remember { mutableStateOf(m?.unit ?: "") }
    var grp by remember { mutableStateOf(m?.grp ?: "") }
    var lo by remember { mutableStateOf(m?.lo?.let { lnum(it) } ?: "") }
    var hi by remember { mutableStateOf(m?.hi?.let { lnum(it) } ?: "") }
    var pin by remember { mutableStateOf(m?.pin ?: false) }
    var err by remember { mutableStateOf("") }
    val used = m != null && s.markerUsed(m.id)
    FullScreenDialog(if (m != null) "Parametr badania" else "Nowy parametr", onDismiss) {
        LekiField("Nazwa", name, { name = it }, placeholder = "np. Ferrytyna")
        LekiField("Jednostka", unit, { unit = it }, placeholder = "np. mmol/l")
        LekiField("Grupa (opcjonalnie)", grp, { grp = it }, placeholder = "np. Lipidy")
        Column {
            Text("Zakres odniesienia (opcjonalnie)", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2), modifier = Modifier.padding(bottom = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LekiField("", lo, { lo = it }, Modifier.weight(1f), placeholder = "od", keyboard = KeyboardType.Decimal, mono = true)
                LekiField("", hi, { hi = it }, Modifier.weight(1f), placeholder = "do", keyboard = KeyboardType.Decimal, mono = true)
            }
            Hint("Przepisz zakres z wyniku z laboratorium, bo każde podaje własny. Aplikacja tylko oznacza wartości, ocenia lekarz.", Modifier.padding(top = 6.dp))
        }
        CheckRow("Przypnij na górze listy", pin, { pin = it }, subtitle = "Przypięte parametry są w Badania → Przegląd w osobnej karcie na górze.")
        ErrorText(err)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LekiButton("Anuluj", onDismiss, Modifier.weight(1f))
            LekiButton("Zapisz", {
                val l = parseNum(lo); val h = parseNum(hi)
                err = when {
                    name.isBlank() -> "Wpisz nazwę parametru."
                    lo.isNotBlank() && l == null -> "Dolna granica musi być liczbą."
                    hi.isNotBlank() && h == null -> "Górna granica musi być liczbą."
                    l != null && h != null && l >= h -> "Dolna granica musi być mniejsza od górnej."
                    else -> ""
                }
                if (err.isEmpty()) onSave(Marker(m?.id ?: ("m" + newId()), name.trim(), unit.trim(), l, h, grp.trim(), pin))
            }, Modifier.weight(1f), primary = true)
        }
        if (m != null) {
            if (used) BodyText("Parametr ma wyniki lub kontrole, więc nie można go usunąć.") else LinkButton("Usuń parametr", { onDelete(m.id) }, danger = true)
        }
    }
}

/** Lista parametrów badań (nazwa, jednostka, zakres, przypięcie) z dodawaniem i edycją; dawniej w Ustawieniach, teraz tam, gdzie się z nich korzysta. */
@Composable
internal fun MarkersDialog(s: AppState, onEdit: (Marker) -> Unit, onNew: () -> Unit, onClose: () -> Unit) {
    FullScreenDialog("Parametry badań", onClose, footer = { LekiButton("Dodaj parametr", onNew, Modifier.fillMaxWidth(), primary = true, icon = Ph.Plus) }) {
        BodyText("Nazwy, jednostki i zakresy odniesienia parametrów. Zakresy są orientacyjne: wpisz te z wyników swojego laboratorium. Dotknij parametru, żeby go zmienić albo przypiąć na górze Przeglądu.")
        LekiCard {
            s.markers.forEachIndexed { i, m ->
                if (i > 0) Divider()
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onEdit(m) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                        Hint(listOf(m.unit, rangeText(m).takeIf { it.isNotEmpty() }?.let { "zakres odniesienia $it" } ?: "bez zakresu", m.grp).filter { it.isNotEmpty() }.joinToString(", "))
                    }
                    if (m.pin) Icon(Ph.StarFill, contentDescription = "Przypięty parametr", modifier = Modifier.size(16.dp), tint = pal.accent)
                    Text("Edytuj", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.accent))
                }
            }
        }
    }
}
