package pl.asystent.leki.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import pl.asystent.leki.Platform
import pl.asystent.leki.Store
import pl.asystent.leki.core.CyAnalysis
import pl.asystent.leki.core.CyMode
import pl.asystent.leki.core.CySettings
import pl.asystent.leki.core.Cykl
import pl.asystent.leki.core.CyklData
import pl.asystent.leki.core.Pl
import pl.asystent.leki.core.plN
import java.time.LocalDate

private val MODES = listOf(
    Triple(CyMode.Normal, "Zwykły cykl", "prognoza okresu i okna płodnego"),
    Triple(CyMode.Hormonal, "Antykoncepcja hormonalna", "prognoza krwawienia, bez okna płodnego"),
    Triple(CyMode.Pause, "Ciąża, połóg lub karmienie", "bez prognoz"),
)

@Composable
internal fun CyDataHero(a: CyAnalysis) {
    val n = a.db.entries.size; val c = a.hist.cycles.size; val first = a.db.entries.minOfOrNull { it.date }
    HeroMessage(
        if (n == 0) "Pusty dziennik" else "$n ${plN(n, "wpis", "wpisy", "wpisów")}, $c ${plN(c, "cykl", "cykle", "cykli")}",
        if (first == null) "Wczytaj plik z dziennikiem albo zacznij od zakładki Dziś." else "od ${Pl.months[first.monthValue - 1]} ${first.year}, tylko na tym telefonie",
    )
}

@Composable
internal fun CyDataBody(a: CyAnalysis, cykl: CyklData, store: Store, edit: CyEditor, open: (String) -> Unit, onOpenReport: () -> Unit) {
    val toast = LocalToast.current; val undo = LocalUndo.current
    var confirm by remember { mutableStateOf(false) }
    val s = a.db.settings
    Column(Modifier.padding(top = if (heroBeside) 0.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Group("Prognoza") {
            Line(Ph.Sliders, "Tryb: " + MODES.first { it.first == s.mode }.second.replaceFirstChar { it.lowercase() }, "zwykły, antykoncepcja, ciąża i karmienie") { open("tryb") }
            Divider()
            Line(Ph.CalendarBlank, "Wiek i faza lutealna", "${CySettings.bandLabel(s.ageBand)}, ${s.lutealDays} dni") { open("wiek") }
        }
        Group("Raport") {
            Line(Ph.Stethoscope, "Raport dla lekarza z wykresami", "w zakładce Raport, do druku lub PDF", onOpenReport)
            Divider()
            Line(Ph.FileText, "Krótki raport tekstowy", "podgląd, kopiowanie i plik, także dla AI") { open("raport") }
            Divider()
            Line(Ph.Flask, "Choroby, leki, TSH, morfologia", if (HEALTH.any { s.health(it.first).isNotBlank() }) "wpisane, dołączane do raportu" else "opcjonalnie, dołączane do raportu") { open("zdrowie") }
        }
        Group("Dziennik") {
            Line(Ph.DownloadSimple, "Kopia i wczytywanie", "plik JSON: połącz albo zastąp") { open("kopia") }
            if (a.db.entries.isNotEmpty()) { Divider(); Line(Ph.Trash, "Usuń cały dziennik cyklu", "poprzednią wersję można przywrócić", danger = true) { confirm = true } }
        }
        Hint("Kopia całej aplikacji (Ustawienia → Kopie zapasowe i dane) zawiera też dziennik cyklu.")
    }
    if (confirm) ConfirmDialog(
        "Usunąć cały dziennik cyklu?", (if (store.cyklOwner(edit.person) != edit.person) "Dziennik jest wspólny z inną osobą, więc zniknie także u niej. " else "") + "Wpisy znikną z ekranów i raportów. Ostatnia wersja zostanie w „Kopia i wczytywanie”, skąd można ją przywrócić.",
        "Usuń dziennik", onConfirm = {
            confirm = false
            if (store.readOnly) toast("Aplikacja działa teraz tylko do odczytu. Nic nie zmieniono.") else {
                store.updateCykl(edit.person) { c -> CyklData(db = "", prev = c.db.ifEmpty { c.prev }) }
                undo("Usunięto dziennik cyklu") { store.updateCykl(edit.person) { cykl } }
            }
        }, onDismiss = { confirm = false }, danger = true,
    )
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column { Overline(title); LekiCard { content() } }
}

@Composable
private fun Line(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) = Line(icon, title, sub, false, onClick)

@Composable
private fun Line(icon: ImageVector, title: String, sub: String, danger: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (danger) androidx.compose.foundation.layout.Box(Modifier.clip(RoundedCornerShape(12.dp)).background(pal.dangerBg).padding(9.dp)) { PhIcon(icon, size = 22.dp, tint = pal.danger) } else IconBadge(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = if (danger) pal.danger else pal.ink))
            Text(sub, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = pal.ink3))
        }
        PhIcon(Ph.CaretRight, size = 16.dp)
    }
}

private val HEALTH = listOf(
    Triple("conditions", "Choroby rozpoznane", "np. choroba A, choroba B"), Triple("meds", "Leki", "np. lek X"),
    Triple("tsh", "Ostatnie TSH", "wynik i data"), Triple("labs", "Morfologia, ferrytyna", "np. Hb, ferrytyna, data"),
)

/** Arkusze zakładki Dane: [which] to „tryb”, „wiek”, „raport”, „zdrowie” albo „kopia”. */
@Composable
internal fun CyDataSheet(which: String, a: CyAnalysis, store: Store, edit: CyEditor, onClose: () -> Unit) {
    val ctx = LocalContext.current; val toast = LocalToast.current; val s = a.db.settings
    fun set(key: String, v: JsonPrimitive) = edit.change(null) { d -> d.withSettings(d.settings.with(key, v)) }
    when (which) {
        "tryb" -> GlassSheet("Tryb prognoz", onClose, actions = { close -> LekiButton("Gotowe", { close(onClose) }, Modifier.weight(1f), primary = true) }) {
            MODES.forEach { (m, name, sub) ->
                val on = s.mode == m; val shape = RoundedCornerShape(18.dp)
                Column(Modifier.fillMaxWidth().clip(shape).background(if (on) pal.accent else pal.surface).border(1.dp, if (on) pal.accent else pal.ctlLine, shape).selectable(on, role = Role.RadioButton) { set("mode", JsonPrimitive(m.id)) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(name, style = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = if (on) pal.accentInk else pal.ink))
                    Text(sub, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = if (on) pal.accentInk else pal.ink2))
                }
            }
            Text("Zmiana trybu nie usuwa wpisów.", style = TextStyle(fontSize = 13.sp, color = pal.ink2))
        }
        "wiek" -> GlassSheet("Wiek i faza lutealna", onClose, actions = { close -> LekiButton("Gotowe", { close(onClose) }, Modifier.weight(1f), primary = true) }) {
            CyTiles(CySettings.BANDS.map { it to CySettings.bandLabel(it) }, { it == s.ageBand }, 2) { b, _, _ -> set("ageBand", JsonPrimitive(b)) }
            Text("Od wieku zależy próg regularności, ostrożność prognozy i opis fazy przejściowej.", style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = pal.ink2))
            Text("Faza lutealna (dni od owulacji do okresu)", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            SegRow((12..16).map { it.toString() }, (12..16).indexOf(s.lutealDays), { set("lutealDays", JsonPrimitive(12 + it)) })
            Text("Typowo 14. Zmień tylko wtedy, gdy znasz swoją długość, np. z testów LH.", style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = pal.ink2))
        }
        "zdrowie" -> {
            val v = HEALTH.map { (k, _, _) -> rememberSaveable(k) { mutableStateOf(s.health(k)) } }
            GlassSheet("Leki i choroby do raportu", onClose, actions = { close ->
                LekiButton("Zapisz", { close { onClose(); val m = HEALTH.mapIndexed { i, h -> h.first to v[i].value }.toMap(); if (m.any { (k, x) -> s.health(k) != x.trim() }) edit.change("Zapisano dane do raportu") { d -> d.withSettings(d.settings.withHealth(m)) } } }, Modifier.weight(1f), primary = true)
            }) {
                HEALTH.forEachIndexed { i, h -> LekiField(h.second, v[i].value, { v[i].value = it.take(300) }, placeholder = h.third) }
            }
        }
        "raport" -> {
            var sex by rememberSaveable { mutableStateOf(false) }
            val text = remember(a, sex) { a.brief(sex) }
            val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
                if (uri != null) toast(if (runCatching { Platform.writeToUri(ctx, uri, text) }.isSuccess) "Zapisano raport" else "Nie udało się zapisać pliku.")
            }
            GlassSheet("Krótki raport tekstowy", onClose, actions = {
                LekiButton("Kopiuj", { toast(if (Platform.copyText(ctx, "Raport cyklu", text)) "Skopiowano raport" else "Nie udało się skopiować.") }, Modifier.weight(1f), primary = true, icon = Ph.Copy)
                LekiButton("Do pliku", { saver.launch("cykl-raport-${a.today}.txt") }, Modifier.weight(1f), tonal = true, icon = Ph.DownloadSimple)
            }) {
                LekiCard { CheckRow("Dołącz informacje o stosunkach", sex, { sex = it }, "Domyślnie wyłączone. Wpisy solo nigdy nie trafiają do raportu.") }
                LekiCard { androidx.compose.foundation.text.selection.SelectionContainer { Text(text, Modifier.padding(14.dp), style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = pal.ink)) } }
            }
        }
        "kopia" -> GlassSheet("Kopia i wczytywanie", onClose, actions = { close -> LekiButton("Gotowe", { close(onClose) }, Modifier.weight(1f), tonal = true) }) { CyklFileTools(store, edit.person, paste = true) }
    }
}

/** Zapis dziennika do pliku, wczytanie (połącz albo zastąp) i przywrócenie poprzedniej wersji. Wspólne dla Ustawień i zakładki Dane. */
@Composable
fun CyklFileTools(store: Store, person: String, paste: Boolean = false) {
    val ctx = LocalContext.current; val toast = LocalToast.current; val undo = LocalUndo.current; val scope = rememberCoroutineScope()
    val rev by store.revision.collectAsStateWithLifecycle()
    val people by store.profiles.collectAsStateWithLifecycle()
    val cy = remember(rev, person) { store.cyklOf(person) }
    val here = remember(cy.db) { Cykl.summary(cy.db)?.entries ?: 0 }
    var incoming by remember { mutableStateOf<Cykl.Incoming?>(null) }
    fun blocked(): Boolean { if (store.readOnly) toast("Aplikacja działa teraz tylko do odczytu. Nic nie zmieniono."); return store.readOnly }
    fun read(text: String) { scope.launch {
        val r = withContext(Dispatchers.Default) { Cykl.readIncoming(text) }
        if (r == null) toast("To nie jest dziennik cyklu (potrzebna lista wpisów z typem i datą).") else incoming = r
    } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val bytes = withContext(Dispatchers.IO) { runCatching { Platform.readBytesLimited(ctx, uri, Cykl.MAX_CHARS) }.getOrNull() }
            when {
                bytes == null -> toast("Nie można otworzyć pliku.")
                bytes.size > Cykl.MAX_CHARS -> toast("Plik jest za duży na dziennik cyklu.")
                else -> read(bytes.toString(Charsets.UTF_8))
            }
        }
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) toast(if (runCatching { Platform.writeToUri(ctx, uri, Cykl.exportText(store.cyklOf(person).db)) }.isSuccess) "Zapisano dziennik cyklu" else "Nie udało się zapisać pliku.")
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (here > 0) LekiButton("Zapisz dziennik do pliku (JSON)", { saver.launch("cykl-baza-${LocalDate.now()}.json") }, Modifier.fillMaxWidth(), primary = paste, tonal = !paste, icon = Ph.DownloadSimple)
        LekiButton("Wczytaj plik z dziennikiem (JSON)", { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }, Modifier.fillMaxWidth(), tonal = true, icon = Ph.UploadSimple)
        if (paste) LekiButton("Wklej dziennik ze schowka", { val t = Platform.pasteText(ctx); if (t.isBlank()) toast("Schowek jest pusty.") else if (t.length > Cykl.MAX_CHARS) toast("Tekst jest za długi na dziennik cyklu.") else read(t) }, Modifier.fillMaxWidth(), tonal = true, icon = Ph.Copy)
        if (cy.prev.isNotEmpty()) LekiButton("Przywróć poprzednią wersję dziennika", {
            if (!blocked()) {
                val old = store.cyklOf(person)
                store.updateCykl(person) { c -> c.copy(db = c.prev, prev = c.db) }
                undo("Przywrócono poprzednią wersję dziennika") { store.updateCykl(person) { old } }
            }
        }, Modifier.fillMaxWidth(), tonal = true)
        Text("Przy wczytaniu wybierasz: połączyć z istniejącymi wpisami albo zastąpić. Plik zawiera cały dziennik, także wpisy intymne i dane o zdrowiu.", style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = pal.ink2))
    }
    incoming?.let { inc ->
        AlertDialog(
            onDismissRequest = { incoming = null },
            title = { Text("Wczytać ${inc.entries} ${plN(inc.entries, "wpis", "wpisy", "wpisów")}" + (if (people.size > 1) " do dziennika osoby: " + (people.firstOrNull { it.id == person }?.name ?: "") else "") + "?", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = pal.ink)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BodyText("Teraz w aplikacji: $here ${plN(here, "wpis", "wpisy", "wpisów")}." + if (inc.skipped > 0) " Pominięto ${inc.skipped} ${plN(inc.skipped, "wpis", "wpisy", "wpisów")} ze złą datą lub bez typu." else "")
                    LekiButton("Połącz (dodaj brakujące)", {
                        if (incoming == null) return@LekiButton            // drugie dotknięcie przed zamknięciem okna nic nie robi
                        val old = store.cyklOf(person)
                        val m = Cykl.merge(old.db, inc.db)
                        incoming = null
                        if (blocked()) return@LekiButton
                        if (m == null || m.db.length > Cykl.MAX_CHARS) toast("Nie udało się połączyć danych (po połączeniu baza byłaby za duża).") else {
                            store.updateCykl(person) { c -> Cykl.merge(c.db, inc.db)?.let { r -> c.copy(db = r.db) } ?: c }
                            undo("Dodano ${m.added} ${plN(m.added, "nowy wpis", "nowe wpisy", "nowych wpisów")}") { store.updateCykl(person) { old } }
                        }
                    }, Modifier.fillMaxWidth(), primary = true)
                    LekiButton("Zastąp wszystko", {
                        if (incoming == null) return@LekiButton
                        val old = store.cyklOf(person)
                        incoming = null
                        if (blocked()) return@LekiButton
                        // poprzednia baza zostaje jako zapas
                        store.updateCykl(person) { c -> CyklData(db = inc.db, prev = c.db.ifEmpty { c.prev }) }
                        undo("Wczytano ${inc.entries} ${plN(inc.entries, "wpis", "wpisy", "wpisów")}") { store.updateCykl(person) { old } }
                    }, Modifier.fillMaxWidth(), tonal = true)
                    LinkButton("Anuluj", { incoming = null })
                }
            },
            confirmButton = {},
            containerColor = pal.surface,
        )
    }
}
