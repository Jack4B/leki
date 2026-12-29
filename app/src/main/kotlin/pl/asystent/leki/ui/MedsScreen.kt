package pl.asystent.leki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.asystent.leki.Store
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Item
import pl.asystent.leki.core.Skipped
import pl.asystent.leki.core.clearSkip
import pl.asystent.leki.core.clearTimer
import pl.asystent.leki.core.dayStats
import pl.asystent.leki.core.eventLab
import pl.asystent.leki.core.eventResult
import pl.asystent.leki.core.daysBetween
import pl.asystent.leki.core.Med
import pl.asystent.leki.core.deletePrnDose
import pl.asystent.leki.core.hhmm
import pl.asystent.leki.core.isActive
import pl.asystent.leki.core.logPrnDose
import pl.asystent.leki.core.longDay
import pl.asystent.leki.core.endWhenEmpty
import pl.asystent.leki.core.keepWhenEmpty
import pl.asystent.leki.core.isOutOfStock
import pl.asystent.leki.core.offerOnTime
import pl.asystent.leki.core.stockLeft
import pl.asystent.leki.core.markAll
import pl.asystent.leki.core.scheduleFor
import pl.asystent.leki.core.minutes
import pl.asystent.leki.core.num
import pl.asystent.leki.core.plDate
import pl.asystent.leki.core.resetDay
import pl.asystent.leki.core.setDayNote
import pl.asystent.leki.core.setDoseTime
import pl.asystent.leki.core.setEventResult
import pl.asystent.leki.core.setWater
import pl.asystent.leki.core.stepWater
import pl.asystent.leki.core.plN
import pl.asystent.leki.core.skipDose
import pl.asystent.leki.core.stockForecast
import pl.asystent.leki.core.stockOverview
import pl.asystent.leki.core.stockText
import pl.asystent.leki.core.toggleDose
import pl.asystent.leki.core.unmarkDoses
import kotlinx.coroutines.launch
import pl.asystent.leki.core.ArcNode
import pl.asystent.leki.core.ArcState
import pl.asystent.leki.core.DayRec
import pl.asystent.leki.core.dayArc
import pl.asystent.leki.core.TodoItem
import pl.asystent.leki.core.TodoKind
import pl.asystent.leki.core.openDoses
import pl.asystent.leki.core.todoItems
import java.time.LocalDate
import java.time.LocalTime

private val SKIP_REASONS = listOf("Zapomniano o dawce", "Złe samopoczucie", "Brak leku", "Zalecenie lekarza", "Inny powód")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedsScreen(s: AppState, store: Store, nav: Nav, onGoData: () -> Unit, modifier: Modifier = Modifier, listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState()) {
    val recovered by store.recovered.collectAsStateWithLifecycle()
    val now by rememberNow()
    val today = now.toLocalDate()
    val toast = LocalToast.current
    val undo = LocalUndo.current
    val notice = LocalNotice.current
    val haptic = LocalHapticFeedback.current
    var selStr by rememberSaveable { mutableStateOf(today.toString()) }
    val sel = LocalDate.parse(selStr)
    fun select(d: LocalDate) { selStr = d.toString() }

    var skipFor by remember { mutableStateOf<Item?>(null) }
    var timeFor by remember { mutableStateOf<Item?>(null) }
    var prnDialogFor by remember { mutableStateOf<Med?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    val st = s.dayStats(sel)
    val rec = s.day(sel)
    val nowMin = now.toLocalTime().minutes
    val arc = s.dayArc(sel, today, nowMin)
    val todo = if (sel == today) s.todoItems(today, nowMin) else emptyList()
    var todoOpen by rememberSaveable { mutableStateOf(false) }
    // zamknięte pory są zwinięte do jednej linii; dotknięcie rozwija (zmiana godziny, cofnięcie)
    var openedSlots by rememberSaveable(selStr) { mutableStateOf(emptyList<String>()) }
    val pill = when {
        sel != today -> HeroPill("Przeglądasz inny dzień", "Dziś jest ${longDay(today).replaceFirstChar { it.lowercase() }}", "Dziś", false) { select(today) }
        todo.isNotEmpty() -> HeroPill("Do załatwienia: ${todo.size}", todo.joinToString(", ") { if (it.kind == TodoKind.Expiry) "Termin: ${it.title}" else it.title }, if (todoOpen) "Ukryj" else "Pokaż", todo.any { it.urgent }) { todoOpen = !todoOpen }
        else -> null
    }
    /** „Zakończ lek” przy zerowym zapasie: lek schodzi z planu od dnia po ostatniej wziętej dawce. */
    fun endEmptied(id: String) {
        val m = s.med(id) ?: return
        store.update { it.endWhenEmpty(id) }
        undo("Zakończono: ${m.name}") { store.update { it.keepWhenEmpty(id) } }
    }

    /**
     * Odhaczenie dawek [keys] i komunikat z „Cofnij”. [onTime]: wzięte o porze z planu. Gdy właśnie poszła ostatnia sztuka, komunikat od razu proponuje
     * zakończenie leku, a po spóźnionym odhaczeniu jednej dawki zamianę godziny na tę z planu. [quiet]: bez komunikatu, gdy nie ma nic takiego do powiedzenia.
     */
    fun takeDoses(name: String, keys: List<String>, onTime: Boolean, quiet: Boolean = false, day: LocalDate = sel) {
        val items = s.scheduleFor(day).filter { it.key in keys }
        if (items.isEmpty()) return
        fun mark(a: AppState, asPlanned: Boolean) = keys.fold(a) { x, k -> if (k in x.day(day).taken) x else x.toggleDose(day, k, today, now, asPlanned) }
        fun unmark(a: AppState) = a.unmarkDoses(day, keys).let { x -> if (items.any { it.med.timerMin > 0 && it.med.name == x.timerMed }) x.clearTimer() else x }
        val next = mark(s, onTime)
        store.update { mark(it, onTime) }
        val ended = next.meds.filter { m -> m.emptyOn != null && s.med(m.id)?.emptyOn == null }
        val gone = next.meds.filter { m -> !m.stopEmpty && next.isOutOfStock(m, today) && !s.isOutOfStock(m, today) }
        val one = items.singleOrNull()
        when {
            ended.isNotEmpty() -> undo("Koniec zapasu, lek zakończony: ${ended.joinToString(", ") { it.name }}") { store.update(::unmark) }
            gone.size == 1 -> notice(NoticeData("Zapas się skończył: ${gone[0].name}", "Cofnij", alt = "Zakończ lek" to { endEmptied(gone[0].id) })) { store.update(::unmark) }
            !onTime && one != null && offerOnTime(day, one.slot.time, today, now.toLocalTime()) ->
                notice(NoticeData("Wzięte ${now.toLocalTime().hhmm()}", "Cofnij", alt = "O czasie, ${one.slot.time.hhmm()}" to {
                    store.update { mark(unmark(it), true) }
                    undo("Wzięte o czasie, ${one.slot.time.hhmm()}") { store.update(::unmark) }
                })) { store.update(::unmark) }
            !quiet -> undo("Odhaczono: $name" + if (onTime) ", ${items[0].slot.time.hhmm()}" else "") { store.update(::unmark) }
        }
    }
    val hour = now.hour
    val hero: @Composable (Modifier, Color) -> Unit = { m, below -> DayHero(arc, sel, today, night = hour >= 20 || hour < 6, onSelect = ::select, onAdd = nav.newMed, pill = pill, modifier = m, below = below) }
    // telefon poziomo: łuk w osobnej kolumnie po lewej (pod pływającym paskiem bocznym), oś czasu po prawej
    val wide = heroBeside

    Row(modifier.fillMaxSize()) {
    if (wide) Box(Modifier.weight(0.48f).fillMaxHeight().background(pal.hero).verticalScroll(rememberScrollState()).padding(start = LocalRailPadding.current, bottom = 8.dp)) { hero(Modifier, pal.hero) }
    LazyColumn(Modifier.weight(0.52f), state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (wide) 8.dp else 0.dp, bottom = 28.dp + LocalBarPadding.current)) {
        if (!wide) item(key = "hero") { hero(Modifier.fullBleed(16.dp), pal.bg) }
        item { StorageProblemBanner(store, Modifier.padding(top = 6.dp)) }
        if (recovered.isNotEmpty() && !store.readOnly) item {
            AlertBox(
                "Plik danych był uszkodzony",
                body = "Uszkodzone pliki zachowano w pamięci aplikacji jako ${recovered.values.joinToString(", ")}; dotknięte osoby startują puste. " +
                    "Do czasu decyzji automatyczna kopia zapasowa jest wstrzymana. Wczytaj ostatnią kopię w Ustawieniach albo zacznij od nowa.",
                modifier = Modifier.padding(top = 8.dp),
                content = { LinkButton("Zaczynam od nowa", onClick = { store.acknowledgeRecovery() }) },
            )
        }

        // „Do załatwienia” (core/Todo.kt): spóźnione pory, kończący się zapas, terminy ważności i recepty, kopia zapasowa; każda sprawa z jedną akcją.
        // Tylko w widoku dzisiejszego dnia (to sprawy na teraz, a nie na przeglądany dzień).
        // Licznik i skrót są w szklanej pigułce na łuku ([HeroPill]); lista rozwija się po dotknięciu.
        if (todoOpen) {
            if (todo.isNotEmpty()) item(key = "todo") {
                TodoCard(todo) { t, second ->
                    when (t.kind) {
                        TodoKind.LateDoses -> {
                            val slot = s.slot(t.slotId ?: return@TodoCard) ?: return@TodoCard
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            takeDoses(slot.name, s.openDoses(today, slot.id).map { it.key }, onTime = !second, day = today)
                        }
                        TodoKind.Stock, TodoKind.Expiry -> t.medId?.let { if (second) endEmptied(it) else nav.editMed(it) }
                        TodoKind.Backup -> onGoData()
                    }
                }
            }
        }

        if (st.tot > 0 && (st.hasMmol || s.settings.waterGoal > 0)) item {
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (st.hasMmol) StatusPill("Potas: ${num(st.mmolTaken)}/${num(st.mmolPlan)} mmol")
                if (s.settings.waterGoal > 0) StatusPill("Woda: ${num(rec.water * s.settings.glassMl / 1000.0)} l")
            }
        }

        // najbliższe kontrole (do 14 dni), bez duplikowania bloku „za 1–3 dni”
        val soonEvents = s.events.filter { it.date >= today && it.date <= today.plusDays(14) && daysBetween(sel, it.date) !in 1..3 && it.date != sel }.sortedBy { it.date }
        if (soonEvents.isNotEmpty()) item {
            Column(Modifier.padding(top = 12.dp)) {
                LekiCard {
                    soonEvents.take(3).forEachIndexed { i, e ->
                        if (i > 0) Divider()
                        val n = daysBetween(today, e.date)
                        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = nav.showEvents).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconBadge(Ph.Stethoscope)
                            Column(Modifier.weight(1f)) {
                                Text(e.title, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                                Text(if (n == 0) "dziś" else if (n == 1) "jutro" else "za $n ${plN(n, "dzień", "dni", "dni")}, " + plDate(e.date), style = TextStyle(fontSize = 12.5.sp, color = pal.ink3))
                            }
                            PhIcon(Ph.CaretRight, size = 15.dp)
                        }
                    }
                }
            }
        }

        // kontrole w wybranym dniu i nadchodzące za 1–3 dni
        items(s.events.filter { it.date == sel }, key = { "ev" + it.id }) { e ->
            val done = s.eventResult(e)
            var text by remember(e.id, selStr) { mutableStateOf(done.orEmpty()) }
            var editing by remember(e.id, selStr) { mutableStateOf(false) }
            val fromLabs = s.eventLab(e) != null
            if (done != null && (e.field.isNotEmpty() || fromLabs) && !editing) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp).clip(CardShape).border(1.dp, pal.line, CardShape).background(pal.surface).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PhIcon(Ph.Check, size = 22.dp, tint = pal.accent)
                    Column(Modifier.weight(1f)) {
                        Text(e.title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                        Text("Wynik zapisany: $done" + if (fromLabs) " (w Badaniach)" else "", style = TextStyle(fontSize = 13.5.sp, color = pal.ink2))
                    }
                    if (!fromLabs) LinkButton("Zmień", { text = done; editing = true })
                }
            } else AlertBox(e.title, body = e.note.ifEmpty { null }, modifier = Modifier.padding(top = 12.dp)) {
                if (e.field.isNotEmpty()) LekiField(
                    e.field, text, { text = it; editing = true; store.update { st2 -> st2.setEventResult(e.id, it) } },
                    modifier = Modifier.padding(top = 10.dp), keyboard = KeyboardType.Decimal, mono = true,
                )
            }
        }
        val upcoming = s.events.filter { val d = daysBetween(sel, it.date); d in 1..3 }.sortedBy { it.date }
        if (upcoming.isNotEmpty()) item {
            Column(Modifier.padding(top = 10.dp)) {
                upcoming.forEach { e ->
                    val d = daysBetween(sel, e.date)
                    Hint("Za $d ${if (d == 1) "dzień" else "dni"}: ${e.title}")
                }
            }
        }

        // Lista pór dnia albo ekran startowy (pusty stan)
        if (s.meds.isEmpty()) item {
            LekiCard(Modifier.padding(top = 20.dp)) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconBadge(Ph.Pill)
                    Text("Nie dodano jeszcze żadnych leków", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = pal.ink), textAlign = TextAlign.Center)
                    BodyText("Dodaj pierwszy lek (ręcznie albo ze zdjęcia opakowania) lub wczytaj kopię zapasową w Ustawieniach.", color = pal.ink3)
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LekiButton("Dodaj lek", nav.newMed, Modifier.weight(1f), primary = true, icon = Ph.Plus)
                        LekiButton("Wczytaj kopię", onGoData, Modifier.weight(1f), tonal = true, icon = Ph.UploadSimple)
                    }
                }
            }
        } else if (st.tot == 0) item {
            EmptyBox("Na ten dzień nie zaplanowano żadnych leków.", Modifier.padding(top = 20.dp))
        } else {
            arc.nodes.forEachIndexed { idx, node ->
                val items = st.items.filter { it.slot.id == node.slotId }
                val openKeys = items.filter { it.key !in rec.taken && it.key !in rec.skipped }.map { it.key }
                // bieżąca pora (następna albo spóźniona) ma duży przycisk, zamknięta zwija się do jednej linii
                val current = node.state == ArcState.Next || node.state == ArcState.Late
                fun take(onTime: Boolean) {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    takeDoses(node.name, openKeys, onTime)
                }
                item(key = "slot" + node.slotId) {
                    TimelineRow(node, first = idx == 0, last = idx == arc.nodes.lastIndex, Modifier.padding(top = if (idx == 0) 16.dp else 0.dp).animateItem()) {
                        if (openKeys.isEmpty() && node.slotId !in openedSlots) ClosedSlot(node, items, rec) { openedSlots = openedSlots + node.slotId }
                        else SlotCard(node, current, onCollapse = if (openKeys.isEmpty()) ({ openedSlots = openedSlots - node.slotId }) else null) {
                            items.forEachIndexed { i, x ->
                                if (i > 0) Divider()
                                DoseRow(
                                    x, sel, today, s, on = x.key in rec.taken, time = rec.times[x.key], skipped = rec.skipped[x.key],
                                    onToggle = {
                                        if (sel > today) toast("Nie można odhaczać dawek z przyszłości.")
                                        else {
                                            val on = x.key in rec.taken
                                            haptic.performHapticFeedback(if (on) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                                            if (on) store.update { it.toggleDose(sel, x.key, today, now) }
                                            // ostatnia dawka zwija porę, więc cofnięcie musi być od razu pod ręką
                                            else takeDoses(node.name, listOf(x.key), onTime = false, quiet = openKeys != listOf(x.key))
                                        }
                                    },
                                    onSkip = { skipFor = x }, onTime = { timeFor = x }, onRefill = { nav.editMed(x.med.id) }, onEnd = { endEmptied(x.med.id) },
                                    // pytanie o koniec zapasu raz na lek, przy pierwszej otwartej dawce dnia
                                    ask = st.items.firstOrNull { it.med.id == x.med.id && it.key !in rec.taken && it.key !in rec.skipped }?.key == x.key,
                                )
                            }
                            if (sel <= today && openKeys.isNotEmpty() && (current || openKeys.size > 1)) {
                                // po porze: osobno „wzięte o czasie, tylko nie zaznaczone” i „wzięte dopiero teraz”
                                if (offerOnTime(sel, node.time, today, now.toLocalTime())) TakeChoice(openKeys.size, node.time.hhmm(), now.toLocalTime().hhmm(), ::take)
                                else BigTakeButton(
                                    if (openKeys.size == 1) "Wzięte" else if (openKeys.size == 2) "Weź obie" else "Weź wszystkie (${openKeys.size})",
                                    Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp).fillMaxWidth(), primary = current,
                                ) { take(false) }
                            }
                        }
                    }
                }
            }
            if (sel <= today && arc.nodes.count { it.open > 0 } > 1) item(key = "all") {
                LinkButton(if (sel == today) "Wszystkie minione pory wzięte o czasie" else "Wszystkie dawki tego dnia wzięte o czasie", {
                    val keys = (s.markAll(sel, today, now).day(sel).taken - rec.taken).toList()
                    if (keys.isEmpty()) toast("Żadna pora jeszcze nie minęła.")
                    else { store.update { it.markAll(sel, today, now) }; undo("Odhaczono dawki: ${keys.size}, godziny z planu") { store.update { it.unmarkDoses(sel, keys) } } }
                })
            }
        }

        // Leki doraźne („w razie potrzeby”): szybkie „Wzięto teraz” + wpisane przyjęcia w tym dniu
        val activePrn = s.meds.filter { it.prn && it.isActive(sel) }
        if (activePrn.isNotEmpty() || rec.prn.isNotEmpty()) item {
            Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Leki doraźne (w razie potrzeby)", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                LekiCard {
                    activePrn.forEachIndexed { i, m ->
                        if (i > 0) Divider()
                        // dwa przyciski obok nazwy zostawiałyby jej na telefonie około 100 dp, dlatego stoją pod opisem
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(m.name, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                                val sub = buildList {
                                    add("${num(m.prnDose)} ${m.unit}")
                                    if (m.note.isNotEmpty()) add(m.note)
                                    s.stockForecast(m, today)?.let { f -> add("zostało ${num(f.left)} ${m.unit}") }
                                }.joinToString(" · ")
                                Text(sub, style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink3))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LekiButton(
                                    "Wzięto",
                                    {
                                        if (sel > today) {
                                            toast("Nie można zapisywać dawek z przyszłości.")
                                        } else {
                                            val before = s
                                            val t = now.toLocalTime().withSecond(0).withNano(0)
                                            store.update { it.logPrnDose(sel, m.id, t, m.prnDose, "", today = today, now = now) }
                                            undo("Zapisano doraźnie: ${m.name} (${num(m.prnDose)} ${m.unit})") {
                                                store.replace(before)
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f), small = true, primary = true, icon = Ph.Check,
                                )
                                LekiButton(
                                    "Więcej",
                                    {
                                        if (sel > today) toast("Nie można zapisywać dawek z przyszłości.")
                                        else prnDialogFor = m
                                    },
                                    modifier = Modifier.weight(1f), small = true,
                                )
                            }
                        }
                    }
                    if (rec.prn.isNotEmpty()) {
                        if (activePrn.isNotEmpty()) Divider()
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Przyjęte w tym dniu (${rec.prn.size})", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.ink2))
                            rec.prn.forEachIndexed { idx, p ->
                                if (idx > 0) Divider()
                                val m = s.med(p.medId)
                                val unit = m?.unit ?: "tabl."
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(pal.sunken).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                        Text(p.time.hhmm(), style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = pal.ink2))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text("${m?.name ?: p.medId} · ${num(p.dose)} $unit", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = pal.ink))
                                        if (p.note.isNotEmpty()) Hint(p.note)
                                    }
                                    LinkButton("Usuń", {
                                        val before = s
                                        store.update { it.deletePrnDose(sel, p.id) }
                                        undo("Usunięto wpis doraźny: ${m?.name ?: ""}") { store.replace(before) }
                                    }, danger = true)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Ergonomiczna karta nawodnienia (przyciski − / + szklanka oraz pasek objętości i krople)
        val goal = s.settings.waterGoal
        if (goal > 0) item {
            LekiCard(Modifier.padding(top = 20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PhIcon(Ph.Drop, size = 18.dp, tint = pal.accent)
                                Text("Woda", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink))
                            }
                            Text(
                                "${num(rec.water * s.settings.glassMl / 1000.0)} l z ${num(goal * s.settings.glassMl / 1000.0)} l (${rec.water}/$goal, szklanka ${s.settings.glassMl}\u00a0ml)",
                                style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink3),
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            LekiButton(
                                "−",
                                { if (sel > today) toast("Nie można zapisywać wody z przyszłości.") else store.update { it.stepWater(sel, -1) } },
                                small = true, enabled = rec.water > 0,
                            )
                            LekiButton(
                                "+1",
                                { if (sel > today) toast("Nie można zapisywać wody z przyszłości.") else store.update { it.stepWater(sel, 1) } },
                                small = true, primary = true, icon = Ph.Drop,
                            )
                        }
                    }
                    if (goal > 12) ProgressBar(rec.water.toFloat() / goal)
                    else {
                        // równe rzędy na całą szerokość: dziesiąta szklanka nie zostaje sama w drugim wierszu
                        BoxWithConstraints {
                            val fit = ((maxWidth + 4.dp) / 29.dp).toInt().coerceAtLeast(1)
                            val cols = (goal + (goal + fit - 1) / fit - 1) / ((goal + fit - 1) / fit)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { (1..goal).chunked(cols).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in row) {
                                val on = i <= rec.water
                                Box(
                                    Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(9.dp))
                                        .border(1.dp, if (on) pal.accent else pal.ctlLine, RoundedCornerShape(9.dp))
                                        .background(if (on) pal.accentSoft else pal.surface)
                                        .clickable(role = Role.Button) { if (sel > today) toast("Nie można zapisywać wody z przyszłości.") else store.update { it.setWater(sel, i) } }
                                        .semantics { contentDescription = "$i ${plN(i, "szklanka", "szklanki", "szklanek")}"; stateDescription = if (on) "wypite" else "niewypite" },
                                    contentAlignment = Alignment.Center,
                                ) { PhIcon(Ph.Drop, size = 14.dp, tint = if (on) pal.accent else pal.ink3) }
                            }
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                            } } }
                        }
                    }
                }
            }
        }

        if (s.meds.isNotEmpty()) item {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                LinkButton("Dodaj lek ›", nav.newMed)
                LinkButton(if (s.stockOverview(today).isNotEmpty()) "Leki i zapasy ›" else "Wszystkie leki ›", nav.showMeds)
            }
        }
        item {
            var note by remember(selStr) { mutableStateOf(rec.note) }
            Column(Modifier.padding(top = 20.dp)) {
                LekiField("Notatka dnia", note, { note = it; store.update { st2 -> st2.setDayNote(sel, it) } }, singleLine = false, minLines = 3, placeholder = "Samopoczucie, objawy, uwagi")
                LinkButton("Wyczyść odhaczenia z tego dnia", { confirmReset = true })
            }
        }
    }
    }

    skipFor?.let { x ->
        SkipDialog(x, sel, rec.skipped[x.key], onSave = { r, n -> store.update { it.skipDose(sel, x.key, r, n) }; skipFor = null; toast("Zapisano pominięcie dawki") },
            onClear = { store.update { it.clearSkip(sel, x.key) }; skipFor = null }, onEditMed = { skipFor = null; nav.editMed(x.med.id) }, onDismiss = { skipFor = null })
    }
    timeFor?.let { x ->
        TimeDialog(rec.times[x.key] ?: x.slot.time, onDismiss = { timeFor = null }, title = x.med.name,
            quick = listOfNotNull("O czasie" to x.slot.time, ("Teraz" to now.toLocalTime().withSecond(0).withNano(0)).takeIf { sel == today }), onPick = { t -> store.update { it.setDoseTime(sel, x.key, t) }; timeFor = null })
    }
    prnDialogFor?.let { m ->
        PrnLogDialog(
            med = m,
            initialTime = now.toLocalTime().withSecond(0).withNano(0),
            onSave = { dose, time, note ->
                val before = s
                store.update { it.logPrnDose(sel, m.id, time, dose, note, today = today, now = now) }
                prnDialogFor = null
                undo("Zapisano doraźnie: ${m.name} (${num(dose)} ${m.unit})") { store.replace(before) }
            },
            onEditMed = { prnDialogFor = null; nav.editMed(m.id) },
            onDismiss = { prnDialogFor = null },
        )
    }
    if (confirmReset) ConfirmDialog(
        "Wyczyścić ten dzień?", "Odhaczone leki, leki doraźne, woda, notatka i wyniki kontroli z dnia ${plDate(sel)} zostaną usunięte. Pomiary ciśnienia zostają.", "Wyczyść",
        onConfirm = { store.update { it.resetDay(sel) }; toast("Wyczyszczono wybrany dzień") }, onDismiss = { confirmReset = false }, danger = true,
    )
}

@Composable
internal fun PrnLogDialog(
    med: Med,
    initialTime: LocalTime,
    onSave: (Double, LocalTime, String) -> Unit,
    onEditMed: () -> Unit,
    onDismiss: () -> Unit,
) {
    var doseText by remember(med.id) { mutableStateOf(num(med.prnDose)) }
    var time by remember(med.id) { mutableStateOf(initialTime) }
    var note by remember(med.id) { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    LekiDialog("${med.name} (doraźnie)", onDismiss, buttons = {
        DialogButton("Anuluj", onDismiss)
        DialogButton("Zapisz", primary = true, onClick = {
            val d = parseDecimal(doseText)
            if (d == null || d <= 0.0 || d > 100.0) err = "Wpisz poprawną dawkę większą od 0."
            else onSave(d, time, note)
        })
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LekiField("Dawka (${med.unit})", doseText, { doseText = it; err = "" }, Modifier.weight(1f), keyboard = KeyboardType.Decimal, mono = true)
            TimeField("Godzina", time, { time = it }, Modifier.weight(1f))
        }
        LekiField("Powód / notatka (opcjonalnie)", note, { note = it }, placeholder = "np. ból głowy, skok ciśnienia")
        ErrorText(err)
        LinkButton("Edytuj lek ›", onEditMed)
    }
}

/** Rozciąga element listy na całą szerokość ekranu mimo poziomego marginesu listy ([margin]). */
internal fun Modifier.fullBleed(margin: Dp): Modifier = layout { m, c ->
    val e = margin.roundToPx()
    val p = m.measure(c.copy(minWidth = c.maxWidth + 2 * e, maxWidth = c.maxWidth + 2 * e))
    layout(c.maxWidth, p.height) { p.place(-e, 0) }
}

/** Wiersz osi czasu: godzina i znacznik stanu po lewej (kształt, nie tylko kolor), linia łącząca pory i treść po prawej. */
@Composable
private fun TimelineRow(n: ArcNode, first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
    val col = 48.dp * scale
    val done = n.state == ArcState.Done || n.state == ArcState.Skipped
    val warn = n.state == ArcState.Late || n.state == ArcState.Missed
    val main = if (warn) pal.warn else if (done || n.state == ArcState.Next) pal.accent else pal.ctlLine
    val rest = pal.line; val inside = pal.accentInk; val bg = pal.bg
    // wąski ekran albo duża czcionka: godzina i znacznik nad kartą zamiast kolumny z boku, żeby karta dostała całą szerokość
    val tight = tightWidth
    val timeStyle = TextStyle(fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = if (warn || n.state == ArcState.Next) main else pal.ink2)
    val marks = Modifier.drawBehind {
            val x = if (tight) 12.dp.toPx() else (col / 2).toPx(); val r = 11.dp.toPx(); val cy = if (tight) 13.dp.toPx() else 20.sp.toPx() + 6.dp.toPx() + r
            val gap = 4.dp.toPx(); val w = 3.dp.toPx()
            if (!last && !tight) drawLine(if (done) main else rest, Offset(x, cy + r + gap), Offset(x, size.height), w)
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            when {
                n.state == ArcState.Done -> { drawCircle(main, r, Offset(x, cy)); drawPath(Path().apply { moveTo(x - 4.6.dp.toPx(), cy + 0.3.dp.toPx()); relativeLineTo(3.2.dp.toPx(), 3.2.dp.toPx()); relativeLineTo(6.dp.toPx(), -6.4.dp.toPx()) }, inside, style = line) }
                n.state == ArcState.Skipped -> { drawCircle(main, r, Offset(x, cy)); drawLine(inside, Offset(x - 4.dp.toPx(), cy), Offset(x + 4.dp.toPx(), cy), 2.dp.toPx(), StrokeCap.Round) }
                warn -> { drawCircle(main, r, Offset(x, cy)); drawLine(bg, Offset(x, cy - 5.dp.toPx()), Offset(x, cy + 1.dp.toPx()), 2.4.dp.toPx(), StrokeCap.Round); drawCircle(bg, 1.5.dp.toPx(), Offset(x, cy + 4.8.dp.toPx())) }
                else -> drawCircle(main, r - 2.dp.toPx(), Offset(x, cy), style = Stroke((if (n.state == ArcState.Next) 4.5.dp else 3.dp).toPx()))
            }
        }
    if (tight) Column(modifier.fillMaxWidth().then(marks).padding(bottom = 14.dp)) {
        Text(n.time.hhmm(), Modifier.padding(start = 32.dp, bottom = 4.dp).heightIn(min = 26.dp), style = timeStyle)
        content()
    } else Row(modifier.fillMaxWidth().then(marks)) {
        Text(n.time.hhmm(), Modifier.width(col), style = timeStyle, textAlign = TextAlign.Center)
        Box(Modifier.weight(1f).padding(start = 10.dp, bottom = 14.dp).heightIn(min = 50.dp)) { content() }
    }
}

/** Zamknięta pora w jednej linii: co i kiedy wzięto; dotknięcie rozwija kartę z dawkami. */
@Composable
private fun ClosedSlot(n: ArcNode, items: List<Item>, rec: DayRec, onOpen: () -> Unit) {
    val skipped = items.count { it.key in rec.skipped }
    val times = items.mapNotNull { rec.times[it.key] }.distinct().sorted()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(CtlShape).clickable(role = Role.Button, onClickLabel = "Pokaż dawki", onClick = onOpen).padding(start = 4.dp, end = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(n.name + if (skipped > 0) ": pominięte $skipped z ${items.size}" else ": komplet", style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            val at = when { times.isEmpty() -> ""; times.first() == times.last() -> ", ${times.first().hhmm()}"; else -> ", ${times.first().hhmm()}–${times.last().hhmm()}" }
            Text(items.joinToString(", ") { it.med.name } + at, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = TNUM, color = pal.ink3), maxLines = 2)
        }
        PhIcon(Ph.CaretRight, size = 15.dp)
    }
}

/** Karta pory z dawkami; bieżąca pora ma cień i podpis, spóźniona obramowanie ostrzeżenia. */
@Composable
private fun SlotCard(n: ArcNode, current: Boolean, onCollapse: (() -> Unit)?, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth().then(if (current) Modifier.shadow(10.dp, shape, ambientColor = pal.accent, spotColor = pal.accent) else Modifier).clip(shape).background(pal.surface)
            .border(1.dp, if (n.state == ArcState.Late) pal.warnLine else if (current) pal.accentSoft else pal.line, shape),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(n.name, Modifier.weight(1f), style = TextStyle(fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = pal.ink))
            if (onCollapse != null) LinkButton("Zwiń", onCollapse)
            else when (n.state) {
                ArcState.Next -> Text("następna", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.accent))
                ArcState.Late -> Text("spóźniona", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.warn))
                ArcState.Missed -> Text("bez odhaczenia: ${n.open}", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.warn))
                else -> {}
            }
        }
        content()
    }
}

/** Główne działanie pory: 52 dp wysokości, żeby trafić kciukiem bez celowania. */
@Composable
private fun BigTakeButton(text: String, modifier: Modifier, primary: Boolean, onClick: () -> Unit) {
    val fg = if (primary) pal.accentInk else pal.accent
    Row(
        modifier.heightIn(min = if (primary) 52.dp else 46.dp).clip(GlassPill)
            .background(if (primary) pal.accent else pal.accentSoft).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        PhIcon(Ph.Check, size = 18.dp, tint = fg)
        FitText(text, TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = fg), textAlign = TextAlign.Center, minSp = 12f, wrap = false)
    }
}

/** Przycisk z godziną pod opisem: na telefonie 360 dp „O czasie, 14:00” w jednym wierszu się nie mieści, a godzina jest tu najważniejsza. */
@Composable
private fun TimeButton(label: String, time: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val fg = if (primary) pal.accentInk else pal.accent
    Column(
        modifier.heightIn(min = 60.dp).clip(RoundedCornerShape(24.dp)).background(if (primary) pal.accent else pal.accentSoft)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FitText(label, TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, color = fg), textAlign = TextAlign.Center, wrap = false)
        FitText(time, TextStyle(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = fg), textAlign = TextAlign.Center, wrap = false)
    }
}

/** Po porze: dawka wzięta o czasie (tylko niezaznaczona) albo dopiero teraz. Obie godziny są na przyciskach, więc widać, co trafi do zapisu. */
@Composable
private fun TakeChoice(count: Int, planned: String, now: String, onTake: (onTime: Boolean) -> Unit) {
    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (count == 1) "Kiedy wzięta?" else "Kiedy wzięte? Dawek: $count", Modifier.padding(start = 4.dp), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeButton("O czasie", planned, primary = true, Modifier.weight(1f)) { onTake(true) }
            TimeButton("Teraz", now, primary = false, Modifier.weight(1f)) { onTake(false) }
        }
    }
}

/** Mały przycisk drugiego planu w wierszu dawki. */
@Composable
private fun SmallPill(text: String, onClick: () -> Unit, min: Dp = 36.dp) {
    Box(
        Modifier.heightIn(min = min).clip(GlassPill).border(1.dp, pal.line, GlassPill).background(pal.surface).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.ink2)) }
}

@Composable
private fun DoseRow(
    x: Item, sel: LocalDate, today: LocalDate, s: AppState, on: Boolean, time: LocalTime?, skipped: Skipped?,
    onToggle: () -> Unit, onSkip: () -> Unit, onTime: () -> Unit, onRefill: () -> Unit, onEnd: () -> Unit, ask: Boolean,
) {
    // przesunięcie w prawo: wzięte (albo cofnięcie), w lewo: pominięcie z powodem; dotknięcie i przycisk „Pomiń” działają jak dotąd
    val swipe = sel <= today
    // stan nie jest zapisywany (zwykłe remember): wiersz przywrócony w połowie gestu nie może wykonać akcji drugi raz
    val swipeState = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { it * 0.4f } }
    val scope = rememberCoroutineScope()
    val latestToggle by rememberUpdatedState(onToggle)
    val latestSkip by rememberUpdatedState(onSkip)
    // ta sama funkcja przez cały czas życia wiersza: SwipeToDismissBox wywołuje onDismiss ponownie, gdy funkcja się zmieni, zanim wiersz wróci na miejsce,
    // a odhaczenie odświeża ekran, więc zwykła lambda odhaczyłaby dawkę i od razu ją cofnęła
    val onSwiped: (SwipeToDismissBoxValue) -> Unit = remember(swipeState) {
        { v ->
            if (v == SwipeToDismissBoxValue.StartToEnd) latestToggle() else if (v == SwipeToDismissBoxValue.EndToStart) latestSkip()
            scope.launch { swipeState.reset() }
        }
    }
    SwipeToDismissBox(
        state = swipeState,
        backgroundContent = {
            val dir = swipeState.dismissDirection
            val toRight = dir == SwipeToDismissBoxValue.StartToEnd
            Row(
                Modifier.fillMaxSize().background(if (toRight) pal.accentSoft else pal.sunken).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (toRight) Arrangement.Start else Arrangement.End,
            ) {
                when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        PhIcon(Ph.Check, size = 20.dp, tint = pal.accent)
                        Text(if (on) "  Cofnij" else "  Wzięte", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.accent))
                    }
                    SwipeToDismissBoxValue.EndToStart -> Text("Pomiń", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink2))
                    else -> {}
                }
            }
        },
        enableDismissFromStartToEnd = swipe,
        enableDismissFromEndToStart = swipe && !on,
        gesturesEnabled = swipe,
        onDismiss = onSwiped,
    ) {
    val rowBg = if (on) pal.accentSoft.copy(alpha = if (pal.dark) 0.25f else 0.35f) else androidx.compose.ui.graphics.Color.Transparent
    val outOfStock = !x.med.stopEmpty && s.isOutOfStock(x.med, today)
    // nieprzezroczyste tło, żeby przy przesuwaniu nie prześwitywał pasek akcji pod spodem
    Column(Modifier.fillMaxWidth().background(pal.surface).background(rowBg)) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle() }).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.padding(top = 1.dp).size(28.dp).clip(CircleShape).border(2.dp, if (on) pal.accent else pal.ink3, CircleShape)
                .background(if (on) pal.accent else androidx.compose.ui.graphics.Color.Transparent)
                .semantics { contentDescription = x.med.name + ", " + num(x.dose) + " " + x.med.unit },
            contentAlignment = Alignment.Center,
        ) { if (on) PhIcon(Ph.Check, size = 16.dp, tint = pal.accentInk) }
        // przycisk stoi obok samej nazwy, a zapas i uwagi mają całą szerokość; na wąskim ekranie przycisk schodzi pod opis
        val action: (@Composable () -> Unit)? = if (on) ({
            Box(
                Modifier.heightIn(min = 36.dp).clip(GlassPill).background(pal.surface).border(1.dp, pal.line, GlassPill).clickable(role = Role.Button, onClickLabel = "Zmień godzinę przyjęcia", onClick = onTime).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(time?.hhmm() ?: "--:--", style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = pal.ink2))
            }
        }) else if (sel <= today) ({ SmallPill(if (skipped != null) "Zmień" else "Pomiń", onSkip, min = 38.dp) }) else null
        val below = action != null && snugWidth
        val wideSub = x.med.substance.length > 20 // dłuższa nazwa substancji pod przyciskiem, na całą szerokość
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = if (on) pal.ink2 else pal.ink)) { append(x.med.name) }
                            append("  ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFeatureSettings = TNUM, color = pal.accent)) { append((num(x.dose) + " " + x.med.unit).replace(' ', '\u00a0')) }
                        },
                        style = TextStyle(fontSize = 15.sp),
                    )
                    if (!wideSub) Substance(x.med.substance)
                }
                if (!below) action?.invoke()
            }
            if (wideSub) Substance(x.med.substance)
            if (outOfStock) {
                Text("Zapas się skończył", style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = pal.warn), modifier = Modifier.padding(top = 2.dp))
            } else if (x.med.stopEmpty && x.med.emptyOn == null) s.stockLeft(x.med, today)?.let { left ->
                Text("Zostało ${num(left)} ${x.med.unit}, potem lek się zakończy", style = TextStyle(fontSize = 12.5.sp, color = pal.ink3), modifier = Modifier.padding(top = 2.dp))
            } else if (x.med.emptyOn != null) Text("Ostatnia dawka, zapas się skończył", style = TextStyle(fontSize = 12.5.sp, color = pal.ink3), modifier = Modifier.padding(top = 2.dp))
            else s.stockForecast(x.med, today)?.let { f ->
                val dl = f.daysLeft
                val lowNow = dl != null && s.settings.stockWarnDays > 0 && dl <= s.settings.stockWarnDays
                Text("Zapas: " + stockText(f, x.med.unit), style = TextStyle(fontSize = 12.5.sp, fontWeight = if (lowNow) FontWeight.SemiBold else FontWeight.Normal, color = if (lowNow) pal.warn else pal.ink3), modifier = Modifier.padding(top = 2.dp))
            }
            x.med.end?.let { end ->
                Text("Dzień ${daysBetween(x.med.phases.first().from, sel) + 1} z ${daysBetween(x.med.phases.first().from, end) + 1}", style = TextStyle(fontSize = 12.5.sp, fontFeatureSettings = TNUM, color = pal.ink2))
            }
            when {
                skipped != null && !on -> Text("Pominięta: " + skipped.reason + if (skipped.note.isNotEmpty()) ", " + skipped.note else "", style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = pal.ink2), modifier = Modifier.padding(top = 2.dp))
            }
            if (x.med.note.isNotEmpty()) Text(x.med.note, style = TextStyle(fontSize = 12.5.sp, color = pal.ink3), modifier = Modifier.padding(top = 3.dp))
            if (below) Box(Modifier.padding(top = 8.dp)) { action?.invoke() }
        }
    }
    if (outOfStock && ask) FlowRow(Modifier.padding(start = if (tightWidth) 14.dp else 54.dp, end = 14.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallPill("Uzupełnij", onRefill, min = 40.dp)
        SmallPill("Zakończ lek", onEnd, min = 40.dp)
    }
    }
    }
}

@Composable
private fun Substance(text: String) { if (text.isNotEmpty()) Text(text, style = TextStyle(fontSize = 13.sp, color = pal.ink2)) }

/** Karta „Do załatwienia”: każda sprawa z ikoną, opisem i jedną akcją (wzięcie spóźnionej pory, edycja leku, kopia zapasowa). */
@Composable
internal fun TodoCard(items: List<TodoItem>, onAction: (TodoItem, second: Boolean) -> Unit) {
    LekiCard(Modifier.padding(top = 12.dp)) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Do załatwienia", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.ink), modifier = Modifier.weight(1f))
                StatusPill("${items.size}", kind = if (items.any { it.urgent }) "warn" else "ok")
            }
            items.forEachIndexed { i, t ->
                if (i > 0) Divider()
                // przyciski zawsze pod opisem, żeby tekst się nie ściskał
                val two = when { t.kind == TodoKind.LateDoses -> "O czasie" to "Teraz"; t.empty -> "Uzupełnij" to "Zakończ lek"; else -> null }
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(if (t.urgent) pal.warnBg else pal.sunken), contentAlignment = Alignment.Center) {
                        val icon = when (t.kind) { TodoKind.LateDoses -> Ph.Clock; TodoKind.Stock -> Ph.Pill; TodoKind.Expiry -> Ph.CalendarBlank; TodoKind.Backup -> Ph.FloppyDisk }
                        PhIcon(icon, size = 18.dp, tint = if (t.urgent) pal.warn else pal.ink2)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (t.urgent) pal.warn else pal.ink))
                        Text(t.detail, style = TextStyle(fontSize = 12.5.sp, color = pal.ink2), maxLines = 5, overflow = TextOverflow.Ellipsis)
                        FlowRow(Modifier.padding(top = 6.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LekiButton(two?.first ?: when (t.kind) { TodoKind.Expiry -> "Zmień"; TodoKind.Backup -> "Zrób kopię"; else -> "Uzupełnij" }, { onAction(t, false) }, small = true, primary = t.kind == TodoKind.LateDoses, tonal = t.kind != TodoKind.LateDoses)
                            if (two != null) LekiButton(two.second, { onAction(t, true) }, small = true)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkipDialog(x: Item, d: LocalDate, cur: Skipped?, onSave: (String, String) -> Unit, onClear: () -> Unit, onEditMed: () -> Unit, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf(cur?.reason.orEmpty()) }
    var note by remember { mutableStateOf(cur?.note.orEmpty()) }
    GlassSheet("Pominięta dawka", onDismiss, actions = { close ->
        PillButton("Anuluj", { close(onDismiss) }, Modifier.weight(0.8f))
        PillButton("Zapisz", { close { onSave(reason, note) } }, Modifier.weight(1.2f), primary = true)
    }) { close ->
        BodyText("${x.med.name}, ${num(x.dose)} ${x.med.unit}, ${x.slot.name}, ${plDate(d)}. Zapisane powody trafią do raportu dla lekarza.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SKIP_REASONS.forEach { r -> Pill(r, reason == r) { reason = if (reason == r) "" else r } }
        }
        LekiField("Notatka (opcjonalnie)", note, { note = it })
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            LinkButton("Edytuj lek i zapas ›", onEditMed)
            if (cur != null) LinkButton("Cofnij pominięcie", { close(onClear) }, danger = true)
        }
    }
}
