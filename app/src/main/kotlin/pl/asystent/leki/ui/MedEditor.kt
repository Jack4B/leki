package pl.asystent.leki.ui

import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.asystent.leki.core.stockForecast
import pl.asystent.leki.core.stockLevel
import pl.asystent.leki.core.StockLevel
import pl.asystent.leki.Store
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Defaults
import pl.asystent.leki.core.MedEdit
import pl.asystent.leki.core.MedSave
import pl.asystent.leki.core.Pl
import pl.asystent.leki.core.deleteMed
import pl.asystent.leki.core.deletePhase
import pl.asystent.leki.core.hhmm
import pl.asystent.leki.core.num
import pl.asystent.leki.core.parseNum
import pl.asystent.leki.core.phaseAt
import pl.asystent.leki.core.phaseText
import pl.asystent.leki.core.plDate
import pl.asystent.leki.core.MedDraft
import pl.asystent.leki.core.MedScan
import pl.asystent.leki.ocr.ScanPhoto
import androidx.compose.ui.focus.onFocusChanged
import pl.asystent.leki.core.saveMed
import pl.asystent.leki.core.plN
import pl.asystent.leki.core.stockLeft
import pl.asystent.leki.core.shortDate
import java.time.LocalDate

/** Edytor leku: nowy, edycja istniejącego albo zamiana na inny lek ([replaces]). Zmiana dawkowania dodaje nową fazę od wybranego dnia, a historia zostaje. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedEditor(s: AppState, store: Store, medId: String?, replaces: String?, onClose: () -> Unit, onReplace: (String) -> Unit, prefill: MedDraft? = null, photo: ScanPhoto? = null, origin: Rect? = null) {
    val today = LocalDate.now()
    val toast = LocalToast.current
    val m = medId?.let { s.med(it) }
    val oldMed = replaces?.let { s.med(it) }
    val init = remember(medId, replaces) {
        when {
            m != null -> { val p = m.phaseAt(today) ?: m.phases.first(); Triple(if (m.phases.first().from > today) m.phases.first().from else today, p.doses, p.dow) }
            oldMed != null -> { val p = oldMed.phaseAt(today) ?: oldMed.phases.first(); Triple(today, p.doses, p.dow) }
            else -> Triple(today, emptyMap(), Defaults.allDow)
        }
    }
    // prefill: propozycja ze zdjęcia opakowania (tylko dla nowego leku); użytkownik sprawdza i poprawia wszystko przed zapisem
    val pre = if (m == null && oldMed == null) prefill else null
    var name by remember(medId, replaces) { mutableStateOf(m?.name ?: pre?.fullName() ?: "") }
    var substance by remember(medId, replaces) { mutableStateOf(m?.substance ?: pre?.substance ?: "") }
    var note by remember(medId, replaces) { mutableStateOf(m?.note ?: "") }
    var unit by remember(medId, replaces) { mutableStateOf(m?.unit ?: oldMed?.unit ?: pre?.unit ?: "tabl.") }
    var timer by remember(medId, replaces) { mutableStateOf((m?.timerMin ?: 0).toString()) }
    var mmol by remember(medId, replaces) { mutableStateOf(if ((m?.mmol ?: 0.0) > 0) num(m!!.mmol) else "") }
    val stockInit = remember(medId, replaces) { m?.let { s.stockLeft(it, today) }?.let { num(it) } ?: "" }
    var stock by remember(medId, replaces) { mutableStateOf(if (stockInit.isEmpty()) pre?.count?.let { num(it) } ?: "" else stockInit) }
    var bpRelated by remember(medId, replaces) { mutableStateOf(m?.bpRelated ?: oldMed?.bpRelated ?: false) }
    var prn by remember(medId, replaces) { mutableStateOf(m?.prn ?: oldMed?.prn ?: false) }
    var prnDose by remember(medId, replaces) { mutableStateOf(m?.prnDose ?: oldMed?.prnDose ?: 1.0) }
    // pole, do którego trafia dotknięty napis z rozpoznanego tekstu (0 nazwa, 1 substancja, 2 wskazówka); ustawia je też fokus na polu
    var target by remember { mutableStateOf(0) }
    var pickPhoto by remember { mutableStateOf(false) }
    var end by remember(medId, replaces) { mutableStateOf(m?.end) }
    var stopEmpty by remember(medId, replaces) { mutableStateOf(m?.stopEmpty ?: false) }
    // nowe opakowanie w miejsce starego leku: recepta zwykle ta sama, termin ważności już nie
    var expires by remember(medId, replaces) { mutableStateOf(m?.expires) }
    var rxUntil by remember(medId, replaces) { mutableStateOf(m?.rxUntil ?: oldMed?.rxUntil) }
    var from by remember(medId, replaces) { mutableStateOf(init.first) }
    val doses = remember(medId, replaces) { mutableStateMapOf<String, Double>().also { it.putAll(init.second) } }
    val dow = remember(medId, replaces) { mutableStateListOf<Int>().also { it.addAll(init.third) } }
    var err by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    // edytor otwarty z karty leku zwija się z powrotem w kartę; dopiero po animacji znika naprawdę (onClose)
    var leaving by remember { mutableStateOf(false) }
    fun close() { if (origin != null) leaving = true else onClose() }

    fun put(t: Int, text: String) {
        when (t) {
            0 -> name = MedScan.asName(text, pre?.strength.orEmpty())
            1 -> substance = MedScan.asSubstance(text)
            else -> note = text.replace('\n', ' ').trim().take(120)
        }
        err = ""
    }

    fun edit(endOverride: LocalDate?, useEnd: Boolean) = MedEdit(
        id = medId, name = name, substance = substance, note = note, unit = unit, timerMin = timer.toIntOrNull() ?: 0, mmol = parseNum(mmol) ?: 0.0,
        end = if (useEnd) endOverride else end, from = from, doses = doses.toMap(), dow = dow.toList(), replaces = replaces,
        stockLeft = parseNum(stock)?.takeIf { it >= 0 }, stockEdited = stock.trim() != stockInit, today = today, bpRelated = bpRelated,
        prn = prn, prnDose = prnDose, expires = expires, rxUntil = rxUntil, stopEmpty = stopEmpty,
    )

    fun save(endOverride: LocalDate? = null, useEnd: Boolean = false, message: String? = null) {
        when (val r = s.saveMed(edit(endOverride, useEnd))) {
            is MedSave.Error -> err = r.message
            is MedSave.Ok -> { store.replace(r.state); toast(message ?: r.message); close() }
        }
    }

    val title = when { oldMed != null -> "Nowy lek w miejsce: ${oldMed.name}"; m == null -> "Nowy lek"; else -> "Edycja leku" }
    var advOpen by rememberSaveable { mutableStateOf((m?.timerMin ?: 0) > 0 || (m?.mmol ?: 0.0) > 0 || m?.end != null) }
    val weekdays = listOf(1, 2, 3, 4, 5)
    val dowMode = when {
        dow.toSet() == Defaults.allDow.toSet() -> 0
        dow.toSet() == weekdays.toSet() -> 1
        else -> 2
    }
    var customDowOpen by rememberSaveable { mutableStateOf(dowMode == 2) }

    val headline = if (m == null) "Nowy lek" else name.ifBlank { m.name }
    val sub = if (m != null) s.phaseText(m, m.phaseAt(today) ?: m.phases.first()) + (if (m.note.isNotEmpty()) ", " + m.note else "") else "Nazwa, dawkowanie i zapas"
    HeroEditor(if (m == null && oldMed == null) "Dodawanie leku" else title, headline, sub, ::close, origin, leaving, onClosed = onClose, error = err, footer = {
        PillButton("Anuluj", ::close, Modifier.weight(0.8f), plain = true)
        PillButton("Zapisz", { save() }, Modifier.weight(1.2f), primary = true)
    }) {
        if (oldMed != null) BodyText("Po zapisaniu ${oldMed.name} zostanie zakończony w dniu przed datą początku nowego leku. Jego historia i raporty zostają.")
        if (pre != null) {
            Notice("Dane odczytane ze zdjęcia opakowania. Sprawdź nazwę, moc i liczbę sztuk, a potem ustaw dawkowanie według zaleceń lekarza.")
            val chips = if (pre.lines.isNotEmpty()) pre.lines else pre.names
            LekiCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Rozpoznany tekst: dotknij napisu, żeby wstawić go do pola", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2))
                    SegRow(listOf("Nazwa", "Substancja", "Wskazówka"), target, { target = it })
                    Hint("Pole wybierasz tu albo dotykając go poniżej: wskazane pole dostaje dotknięty napis.")
                    if (chips.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        chips.forEach { l -> ToggleChip(l, false) { put(target, l) } }
                    }
                    if (photo != null) LekiButton("Zaznacz na zdjęciu", { pickPhoto = true }, Modifier.fillMaxWidth(), tonal = true, icon = Ph.Camera)
                }
            }
        }

        // nowy lek zaczyna się od nazwy; przy edycji najczęściej zmienia się dawkowanie i zapas, więc nazwa jest na końcu
        val basics: @Composable () -> Unit = {
        LekiCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Lek i wskazówka", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                LekiField("Nazwa", name, { name = it; err = "" }, Modifier.onFocusChanged { if (it.hasFocus) target = 0 }, placeholder = "np. nazwa i moc z opakowania")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LekiField("Substancja (opcjonalnie)", substance, { substance = it }, Modifier.weight(1.4f).onFocusChanged { if (it.hasFocus) target = 1 }, placeholder = "np. substancja")
                    LekiField("Jednostka", unit, { unit = it }, Modifier.weight(0.8f))
                }
                LekiField("Wskazówka przy dawce (opcjonalnie)", note, { note = it }, Modifier.onFocusChanged { if (it.hasFocus) target = 2 }, placeholder = "np. po posiłku, popić wodą")
            }
        }

        }

        // Harmonogram i dawki (stałe pory albo lek doraźny „w razie potrzeby”)
        val schedule: @Composable () -> Unit = {
        LekiCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Kiedy i ile bierzesz", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                ChoiceRow(
                    listOf("Stałe pory", "Doraźnie"),
                    if (prn) 1 else 0,
                    { prn = it == 1; err = "" },
                )
                Column {
                    DateField("Obowiązuje od", from, { from = it })
                    Hint(if (m == null) "Pierwszy dzień przyjmowania." else "Nowe dawkowanie zaczyna obowiązywać od tego dnia. Wcześniejsze dni zostają bez zmian.", Modifier.padding(top = 6.dp))
                }
                if (prn) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Domyślna dawka jednorazowa", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                            Hint("W ${unit.ifEmpty { "tabl." }}; przy zapisie można ją zmienić.")
                        }
                        Stepper("Dawka", num(prnDose), true, { prnDose = maxOf(0.5, Math.round((prnDose - 0.5) * 2) / 2.0); err = "" }, { prnDose = minOf(20.0, Math.round((prnDose + 0.5) * 2) / 2.0); err = "" })
                    }
                    Hint("Lek doraźny nie pojawia się w stałych porach dnia i nie liczy się jako pominięta dawka. Przyjęcia zapisujesz przyciskiem „Wzięto teraz” na ekranie Leki.")
                } else {
                    Column {
                        Text("Dni tygodnia", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2), modifier = Modifier.padding(bottom = 6.dp))
                        SegRow(
                            listOf("Codziennie", "Pn–Pt", "Wybrane dni"),
                            if (customDowOpen) 2 else dowMode,
                            { idx ->
                                when (idx) {
                                    0 -> { customDowOpen = false; dow.clear(); dow.addAll(Defaults.allDow); err = "" }
                                    1 -> { customDowOpen = false; dow.clear(); dow.addAll(weekdays); err = "" }
                                    else -> customDowOpen = true
                                }
                            },
                        )
                        if (customDowOpen || dowMode == 2) {
                            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Defaults.dowOrder.forEach { d -> Pill(Pl.dowShort[d], d in dow) { if (d in dow) dow.remove(d) else dow.add(d); err = "" } }
                            }
                        }
                    }
                    Divider()
                    s.sortedSlots().forEach { sl ->
                        val v = doses[sl.id] ?: 0.0
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f).padding(end = 6.dp)) {
                                FitText(sl.name, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                                Text(sl.time.hhmm(), style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink3))
                            }
                            Stepper(
                                sl.name, num(v), v > 0,
                                { val n = Math.round((v - 0.5) * 2) / 2.0; if (n > 0) doses[sl.id] = n else doses.remove(sl.id); err = "" },
                                { doses[sl.id] = minOf(20.0, Math.round((v + 0.5) * 2) / 2.0); err = "" },
                            )
                        }
                    }
                    Hint("Dawka w ${unit.ifEmpty { "tabl." }} na jedno przyjęcie. 0 oznacza, że w tej porze leku nie bierzesz.")
                }
            }
        }

        }

        // Zapas, terminy i zwijane opcje dodatkowe
        val supply: @Composable () -> Unit = {
        LekiCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Zapas i terminy", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                // zapisany stan z prognozą; pole poniżej go poprawia
                m?.takeIf { it.lastDay?.let { e -> e < today } != true }?.let { s.stockForecast(it, today) }?.let { f ->
                    val low = !stopEmpty && stockLevel(f, s.settings.stockWarnDays) != StockLevel.Ok
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
                        Text(buildAnnotatedString {
                            withStyle(SpanStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM)) { append(num(f.left)) }
                            withStyle(SpanStyle(fontSize = 14.sp, color = pal.ink2)) { append(" ${unit.ifEmpty { "tabl." }} zostało") }
                        }, style = TextStyle(color = pal.ink))
                        f.daysLeft?.let { d -> Text("około $d ${plN(d, "dzień", "dni", "dni")}", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (low) pal.warn else pal.ink2)) }
                    }
                    StockBar(f, s.settings.stockWarnDays)
                }
                Column {
                    LekiField("Ile zostało w opakowaniu, ${unit.ifEmpty { "tabl." }} (opcjonalnie)", stock, { stock = it }, keyboard = KeyboardType.Decimal, mono = true, placeholder = "np. 28")
                    Hint(if (prn) "Aplikacja odlicza zapisane przyjęcia i z przeciętnego zużycia z ostatnich tygodni szacuje, na ile dni starczy. Puste pole wyłącza śledzenie."
                        else "Aplikacja odlicza odhaczone dawki i ostrzega, gdy zapasu zostanie na kilka dni. Puste pole wyłącza śledzenie.", Modifier.padding(top = 6.dp))
                }
                // zapas śledzony: co ma się stać, gdy dojdzie do zera
                if ((parseNum(stock) ?: -1.0) >= 0) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Gdy zapas się skończy", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2))
                    ChoiceRow(listOf("Przypomnij o zakupie", "Zakończ lek"), if (stopEmpty) 1 else 0) { stopEmpty = it == 1; err = "" }
                    Hint(if (stopEmpty) "Po ostatniej dawce lek sam zniknie z planu. Dobre dla witamin i kuracji. Wróci, gdy wpiszesz nowe opakowanie."
                        else "Lek zostaje w planie, a aplikacja przypomina o zakupie. Tak ustaw leki brane na stałe.")
                }
                Column {
                    DateField("Termin ważności opakowania (opcjonalnie)", expires, { expires = it; err = "" }, placeholder = "nie podano")
                    if (expires != null) LinkButton("Usuń termin ważności", { expires = null })
                }
                Column {
                    DateField("Recepta ważna do (opcjonalnie)", rxUntil, { rxUntil = it; err = "" }, placeholder = "nie podano")
                    val warn = s.settings.expiryWarnDays
                    Hint(
                        if (warn > 0) "Przypomnienie przyjdzie $warn ${plN(warn, "dzień", "dni", "dni")} przed terminem (zmienisz to w Ustawieniach, w części o przypomnieniach)."
                        else "Przypomnienia o terminach są wyłączone w Ustawieniach.",
                        Modifier.padding(top = 6.dp),
                    )
                    if (rxUntil != null) LinkButton("Usuń datę recepty", { rxUntil = null })
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToggleChip("Lek na ciśnienie", bpRelated) { bpRelated = !bpRelated }
                    Hint("Wyróżnia ten lek na górze listy dawek przyjętych w oknie ±60 min przy pomiarach ciśnienia.")
                }
                LinkButton((if (advOpen) "▾ " else "▸ ") + "Stoper po dawce, potas w tabletce, data zakończenia", { advOpen = !advOpen })
                if (advOpen) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LekiField("Stoper po dawce, min", timer, { timer = it.filter { c -> c.isDigit() }.take(3) }, Modifier.weight(1f), keyboard = KeyboardType.Number, mono = true)
                            LekiField("Potas, mmol (opcj.)", mmol, { mmol = it }, Modifier.weight(1f), keyboard = KeyboardType.Decimal, mono = true, placeholder = "np. 10")
                        }
                        Hint("Stoper (0 = bez) odlicza czas od odhaczenia dawki, np. 30 min, przez które nie należy się kłaść. Potas pokaże dzienną sumę z leków.")
                        Column {
                            DateField("Ostatni dzień przyjmowania (opcjonalnie)", end, { end = it; err = "" }, placeholder = "bez końca")
                            Hint("Po tym dniu lek znika z planu dnia i trafia do zakończonych. Historia zostaje.", Modifier.padding(top = 6.dp))
                            if (end != null) LinkButton("Usuń datę końca", { end = null })
                        }
                    }
                }
            }
        }

        }
        if (m == null) { basics(); schedule(); supply() } else { schedule(); supply(); basics() }

        if (m != null) {
            val cur = m.phaseAt(today)
            LekiCard {
                Text("Historia dawkowania", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink), modifier = Modifier.padding(14.dp))
                m.phases.forEach { p ->
                    Divider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("od ${plDate(p.from)}" + if (p == cur) " (obecne)" else "", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = pal.ink))
                            Text(s.phaseText(m, p), style = TextStyle(fontSize = 12.5.sp, color = pal.ink2))
                        }
                        if (m.phases.size > 1) DeleteIcon("Usuń dawkowanie od ${plDate(p.from)}") { store.update { it.deletePhase(m.id, p.from) }; toast("Usunięto zmianę dawkowania") }
                    }
                }
            }

            // Cykl życia leku na dole ekranu (nie przed nazwą leku)
            val mEnd = m.lastDay
            LekiCard {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (mEnd != null) {
                        val emptied = m.emptyOn != null
                        Text(if (emptied) "Lek zakończony, zapas się skończył" else "Lek zakończony", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                        BodyText("Ostatni dzień przyjmowania: ${plDate(mEnd)}. Od następnego dnia lek nie pojawia się w planie, a historia zostaje." + if (emptied) " Żeby do niego wrócić, wpisz wyżej, ile jest w nowym opakowaniu, i zapisz." else "")
                        if (emptied) LekiButton("Wznów bez liczenia zapasu", { stock = ""; stopEmpty = false; save(null, true, "Wznowiono lek ${name.trim()}.") }, Modifier.fillMaxWidth(), tonal = true)
                        else LekiButton("Wznów lek", { save(null, true, "Wznowiono lek ${name.trim()}.") }, Modifier.fillMaxWidth(), tonal = true)
                    } else {
                        Text("Zakończenie lub zamiana leku", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                        BodyText("Zakończenie nie usuwa historii dawkowania ani wcześniejszych raportów.")
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val y = today.minusDays(1)
                            LekiButton("Do wczoraj ${shortDate(y)}", { save(y, true, "Zakończono ${name.trim()}. Ostatni dzień: ${plDate(y)}.") }, Modifier.weight(1f), small = true)
                            LekiButton("Do dziś ${shortDate(today)}", { save(today, true, "Zakończono ${name.trim()}. Ostatni dzień: ${plDate(today)}.") }, Modifier.weight(1f), small = true)
                        }
                        LekiButton("Zamień na inny lek", { onReplace(m.id) }, Modifier.fillMaxWidth(), tonal = true)
                    }
                }
            }
            LinkButton("Usuń lek razem z historią", { confirmDelete = true }, danger = true)
        }
        Hint("Dawkowanie zmieniaj zgodnie z zaleceniem lekarza.")
    }
    if (pickPhoto && photo != null) PhotoPickDialog(
        title = "Zaznacz na zdjęciu", bitmap = photo.bitmap, lines = photo.lines, targets = listOf("Nazwa", "Substancja", "Wskazówka"), initialTarget = target, closeOnResult = false,
        hint = "Dotknij obrysowanego napisu albo narysuj palcem prostokąt wokół tekstu: odczytam zaznaczony obszar dokładniej. Wybierz pole, do którego ma trafić tekst; możesz zaznaczyć kilka napisów po kolei.",
        onResult = { t, rows -> put(t, rows.joinToString(" ")); target = t; toast("Wstawiono: " + rows.joinToString(" ").take(60)) },
        onClose = { pickPhoto = false },
    )
    if (confirmDelete && m != null) ConfirmDialog(
        "Usunąć lek ${m.name}?", "Lek zniknie z planu, a odhaczenia tego leku zostaną usunięte z historii. Jeśli chcesz tylko przestać go brać, zamiast tego ustaw ostatni dzień przyjmowania.",
        "Usuń lek", onConfirm = { store.update { it.deleteMed(m.id) }; toast("Usunięto lek"); onClose() }, onDismiss = { confirmDelete = false }, danger = true,
    )
}

/** Dawka z okrągłymi przyciskami − i +; [label] trafia do opisu dla czytnika ekranu („Śniadanie: mniej”). */
@Composable
private fun Stepper(label: String, value: String, on: Boolean, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepBtn("−", "$label: mniej", on, onMinus)
        Text(value, Modifier.widthIn(min = 48.dp), textAlign = TextAlign.Center, style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = if (on) pal.accent else pal.ink2))
        StepBtn("+", "$label: więcej", on, onPlus)
    }
}

@Composable
private fun StepBtn(text: String, description: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(if (on) pal.accentSoft else pal.sunken).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, Modifier.clearAndSetSemantics {}, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = if (on) pal.accent else pal.ink)) }
}

/** Wybór jednej z kilku opcji połączonymi przyciskami; wybrany jest w pełnym kolorze. */
@Composable
private fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            val l = if (i == 0) 26.dp else 10.dp; val r = if (i == options.lastIndex) 26.dp else 10.dp
            Box(
                Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(topStart = l, bottomStart = l, topEnd = r, bottomEnd = r)).background(if (on) pal.accent else pal.accentSoft)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(i) }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) { FitText(o, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (on) pal.accentInk else pal.accent), textAlign = TextAlign.Center) }
        }
    }
}
