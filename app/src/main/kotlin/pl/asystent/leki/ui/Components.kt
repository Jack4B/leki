package pl.asystent.leki.ui

import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pl.asystent.leki.core.hhmm
import pl.asystent.leki.core.plDate
import pl.asystent.leki.core.parseNum
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Komunikat chwilowy (snackbar); dostarczany przez MainActivity. */
val LocalToast = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Komunikat z przyciskiem „Cofnij” po usunięciu pojedynczej pozycji: pierwszy argument to treść, drugi przywraca usuniętą pozycję. */
val LocalUndo = staticCompositionLocalOf<(String, () -> Unit) -> Unit> { { _, _ -> } }

val CardShape = RoundedCornerShape(22.dp)
val CtlShape = RoundedCornerShape(14.dp)

@Composable
fun LekiCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), shape = CardShape, color = pal.surface, border = BorderStroke(1.dp, pal.line)) {
        Column(content = content)
    }
}

/** Wiersz listy z kreską oddzielającą od poprzedniego. */
@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 24.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = pal.ink), modifier = Modifier.weight(1f, fill = false).semantics { heading() })
        if (action != null) action()
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier, live: Boolean = false) {
    Text(text, modifier = if (live) modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite } else modifier, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = pal.ink3))
}

@Composable
fun BodyText(text: String, modifier: Modifier = Modifier, color: Color = pal.ink2) {
    Text(text, modifier = modifier, style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = color))
}

@Composable
fun PhIcon(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 20.dp, tint: Color = pal.ink3) {
    Icon(icon, contentDescription = null, modifier = modifier.size(size), tint = tint)
}

@Composable
fun LekiButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    primary: Boolean = false, danger: Boolean = false, enabled: Boolean = true, icon: ImageVector? = null, small: Boolean = false, tonal: Boolean = false,
) {
    val bg = if (primary) pal.accent else if (danger && tonal) pal.dangerBg else if (tonal) pal.accentSoft else pal.surface
    val fg = if (primary) pal.accentInk else if (danger) pal.danger else if (tonal) pal.accent else pal.ink
    val border = if (primary) pal.accent else if (danger && tonal) pal.dangerLine else if (tonal) pal.accentSoft else pal.ctlLine
    Row(
        modifier = modifier
            .heightIn(min = if (small) 44.dp else 48.dp)
            .clip(GlassPill)
            .background(bg.copy(alpha = if (enabled) 1f else 0.45f))
            .border(1.dp, border.copy(alpha = if (enabled) 1f else 0.45f), GlassPill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (small) 15.dp else 18.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp), tint = fg); Spacer(Modifier.size(8.dp)) }
        FitText(
            text,
            TextStyle(fontSize = if (small) 13.5.sp else 15.5.sp, fontWeight = FontWeight.SemiBold, color = fg),
            textAlign = TextAlign.Center,
            minSp = if (small) 11.5f else 13f,
        )
    }
}

/** Nazwa pola. Jedno długie słowo („Rozkurczowe”) zmniejsza się zamiast łamać w środku; kilka słów przechodzi do nowego wiersza. */
@Composable
private fun FieldLabel(label: String) {
    if (label.isEmpty()) return
    val style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.ink2)
    if (' ' in label) Text(label, style = style, modifier = Modifier.padding(bottom = 6.dp)) else FitText(label, style, Modifier.padding(bottom = 6.dp), minSp = 9f, wrap = false)
}

/**
 * Krótka etykieta (przycisk, segment, pigułka, wartość), która ma się zmieścić w jednym wierszu: gdy jest za szeroka dla dostępnego miejsca,
 * zmniejsza czcionkę (do [minSp]), a dopiero potem łamie wiersze (albo, z [wrap] = false, zostaje w jednym). Dzięki temu na wąskim ekranie
 * albo przy dużej czcionce systemowej słowo nie rozrywa się w środku („Wszystk-o”). Szerokość tekstu jest mierzona od razu, w tym samym
 * przebiegu układu (bez pętli zwrotnej), więc wynik jest ten sam w pierwszej klatce i w zrzutach ekranu z testów.
 */
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, textAlign: TextAlign? = null, minSp: Float = 11f, wrap: Boolean = true) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val avail = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val full = measurer.measure(text, style.inter(), maxLines = 1, softWrap = false).size.width
        val floor = (minSp / style.fontSize.value).coerceAtMost(1f)
        val scale = if (full <= avail) 1f else (avail.toFloat() / full * 0.97f).coerceIn(floor, 1f)
        val fits = full * scale <= avail
        Text(
            text, style = style.copy(fontSize = style.fontSize * scale), textAlign = textAlign,
            maxLines = if (fits || !wrap) 1 else 3, softWrap = !fits && wrap,
        )
    }
}

@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false) {
    Text(
        text, modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically),
        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (danger) pal.danger else pal.accent),
    )
}

/** Pole tekstowe z etykietą nad nim, w stylu aplikacji. */
@Composable
fun LekiField(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    placeholder: String = "", keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, mono: Boolean = false,
    minLines: Int = 1, readOnly: Boolean = false, password: Boolean = false, error: Boolean = false,
    imeAction: androidx.compose.ui.text.input.ImeAction = androidx.compose.ui.text.input.ImeAction.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier) {
        FieldLabel(label)
        OutlinedTextField(
            value = value, onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().semantics { if (label.isNotEmpty()) contentDescription = label },
            singleLine = singleLine, minLines = minLines, readOnly = readOnly,
            isError = error,
            trailingIcon = trailing,
            textStyle = TextStyle(fontSize = 16.sp, color = pal.ink, fontFamily = if (mono && !singleLine) Mono else Inter, fontFeatureSettings = if (mono && singleLine) TNUM else null),
            placeholder = if (placeholder.isNotEmpty()) { { Text(placeholder, style = TextStyle(fontSize = 15.sp, color = pal.ink3)) } } else null,
            shape = CtlShape,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard, imeAction = imeAction),
            keyboardActions = keyboardActions,
            visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = pal.accent, unfocusedBorderColor = pal.ctlLine, focusedContainerColor = pal.surface, unfocusedContainerColor = pal.surface,
                cursorColor = pal.accent, errorBorderColor = pal.danger,
            ),
        )
    }
}

/** Pole na liczbę całkowitą w zakresie: wartość jest zatwierdzana na bieżąco, jeśli mieści się w zakresie, a po opuszczeniu pola poprawiana. */
@Composable
fun IntField(label: String, value: Int, onValue: (Int) -> Unit, range: IntRange, modifier: Modifier = Modifier, placeholder: String = "") {
    var text by remember(value) { mutableStateOf(value.toString()) }
    var hadFocus by remember { mutableStateOf(false) }
    Column(modifier) {
        FieldLabel(label)
        OutlinedTextField(
            value = text,
            onValueChange = { t ->
                val f = t.filter { it.isDigit() }.take(4)
                text = f
                f.toIntOrNull()?.let { if (it in range) onValue(it) }
            },
            modifier = Modifier.fillMaxWidth().semantics { if (label.isNotEmpty()) contentDescription = label }.onFocusChanged { st ->
                // poprawiamy wartość dopiero po utracie fokusu, a nie przy samym wyświetleniu pola (to wywoływało zbędny zapis przy otwarciu ekranu)
                if (st.isFocused) hadFocus = true
                else if (hadFocus) {
                    hadFocus = false
                    val n = (text.toIntOrNull() ?: value).coerceIn(range.first, range.last)
                    text = n.toString(); onValue(n)
                }
            },
            singleLine = true, shape = CtlShape,
            textStyle = TextStyle(fontSize = 16.sp, color = pal.ink, fontFamily = Inter, fontFeatureSettings = TNUM),
            placeholder = if (placeholder.isNotEmpty()) { { Text(placeholder, style = TextStyle(fontSize = 15.sp, color = pal.ink3)) } } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = pal.accent, unfocusedBorderColor = pal.ctlLine, focusedContainerColor = pal.surface, unfocusedContainerColor = pal.surface, cursorColor = pal.accent),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate?, onChange: (LocalDate) -> Unit, modifier: Modifier = Modifier, placeholder: String = "Wybierz datę") {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        FieldLabel(label)
        PickerBox(if (date != null) plDate(date) else placeholder, date == null, label) { open = true }
    }
    if (open) {
        val st = rememberDatePickerState(initialSelectedDateMillis = (date ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Anuluj") } },
        ) { DatePicker(state = st) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(label: String, time: LocalTime?, onChange: (LocalTime) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        FieldLabel(label)
        PickerBox(time?.hhmm() ?: "Wybierz godzinę", time == null, label) { open = true }
    }
    if (open) TimeDialog(time ?: LocalTime.now().withSecond(0).withNano(0), onDismiss = { open = false }, onPick = { onChange(it); open = false })
}

/** Wybór godziny. [quick]: gotowe godziny nad tarczą (np. „O czasie, 08:00” i „Teraz, 20:35”); dotknięcie od razu je zapisuje. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, title: String = "Godzina", quick: List<Pair<String, LocalTime>> = emptyList(), onPick: (LocalTime) -> Unit) {
    val st = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    LekiDialog(title, onDismiss, buttons = {
        DialogButton("Anuluj", onDismiss)
        DialogButton("Zapisz", { onPick(LocalTime.of(st.hour, st.minute)) }, primary = true)
    }) { TimePick(st, quick, onPick) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.TimePick(st: androidx.compose.material3.TimePickerState, quick: List<Pair<String, LocalTime>>, onPick: (LocalTime) -> Unit) {
    if (quick.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        quick.forEach { (label, t) -> LekiButton("$label, ${t.hhmm()}", { onPick(t) }, Modifier.weight(label.length + 6f), small = true, tonal = true) }
    }
    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) { TimePicker(state = st) }
}

@Composable
private fun PickerBox(text: String, placeholder: Boolean, label: String = "", onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CtlShape).border(1.dp, pal.ctlLine, CtlShape).background(pal.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (label.isNotEmpty()) contentDescription = "$label: $text" }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, style = TextStyle(fontSize = 16.sp, fontFeatureSettings = TNUM, color = if (placeholder) pal.ink3 else pal.ink))
        PhIcon(Ph.CaretRight, size = 14.dp, tint = pal.ink3)
    }
}

/** Kapsułowy rząd wyboru jednej opcji na wklęsłym tle (czytelne aktywne pole bez pionowych kresek tabeli). */
@Composable
fun SegRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val outer = GlassPill
    val inner = GlassPill
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(outer).background(pal.sunken).padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Box(
                // dłuższe etykiety dostają szerszy segment, żeby nie zmniejszać ich bez potrzeby
                Modifier.weight(o.length + 4f).heightIn(min = 42.dp).clip(inner)
                    .background(if (on) pal.accent else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(i) }).padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                // pojedyncze słowo zmniejsza się zamiast łamać w środku („Wszystk-o”) na wąskim ekranie i przy dużej czcionce
                FitText(o, TextStyle(fontSize = 13.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) pal.accentInk else pal.ink2), textAlign = TextAlign.Center, minSp = 9f, wrap = ' ' in o)
            }
        }
    }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() }),
        contentAlignment = Alignment.Center,
    ) { Box(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, if (selected) pal.accent else pal.ctlLine, RoundedCornerShape(20.dp))
            .background(if (selected) pal.accent else pal.surface).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { FitText(text, TextStyle(fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) pal.accentInk else pal.ink2)) } }
}

/** Wiersz z polem wyboru (lista opcji). */
@Composable
fun CheckRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null, indent: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Checkbox, onValueChange = { onChange(it) }).padding(start = if (indent) 42.dp else 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).border(2.dp, if (checked) pal.accent else pal.ink3, RoundedCornerShape(6.dp)).background(if (checked) pal.accent else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) { if (checked) Icon(Ph.Check, null, Modifier.size(14.dp), tint = pal.accentInk) }
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = pal.ink))
            if (subtitle != null) Text(subtitle, style = TextStyle(fontSize = 12.sp, color = pal.ink3))
        }
    }
}

@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier, valueColor: Color = pal.ink, mono: Boolean = true) {
    Column(modifier) {
        // wartości tekstowe (np. „umiarkowana”) są mniejsze, żeby nie łamały się w środku wyrazu
        FitText(
            value,
            TextStyle(fontSize = if (value.length > 7) 17.sp else 22.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = if (mono) TNUM else null, color = valueColor),
            minSp = 13f, wrap = false,
        )
        Text(label, style = TextStyle(fontSize = 12.sp, color = pal.ink3), modifier = Modifier.padding(top = 1.dp))
    }
}

/** Ostrzeżenie w treści ekranu (żółte tło, ikona): coś, co warto sprawdzić przed zapisem. */
@Composable
fun Notice(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(CardShape).background(pal.warnBg).border(1.dp, pal.warnLine, CardShape).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PhIcon(Ph.Warning, size = 20.dp, tint = pal.warn)
        Text(text, modifier = Modifier.weight(1f), style = TextStyle(fontSize = 13.5.sp, lineHeight = 19.sp, color = pal.ink2))
    }
}

@Composable
fun EmptyBox(text: String, modifier: Modifier = Modifier, action: (@Composable ColumnScope.() -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().clip(CardShape).border(1.dp, pal.line, CardShape).padding(horizontal = 16.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = TextStyle(fontSize = 14.sp, color = pal.ink3), textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(12.dp)); action() }
    }
}

@Composable
fun AlertBox(title: String, modifier: Modifier = Modifier, body: String? = null, content: (@Composable ColumnScope.() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().clip(CardShape).background(pal.warnBg).border(1.dp, pal.warnLine, CardShape).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PhIcon(Ph.CalendarCheck, size = 22.dp, tint = pal.warn)
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.warn))
            if (!body.isNullOrEmpty()) Text(body, style = TextStyle(fontSize = 13.5.sp, color = pal.ink2), modifier = Modifier.padding(top = 2.dp))
            if (content != null) content()
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmText: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = false) {
    LekiDialog(title, onDismiss, buttons = {
        DialogButton("Anuluj", onDismiss)
        DialogButton(confirmText, { onDismiss(); onConfirm() }, primary = true, danger = danger)
    }) { BodyText(text) }
}

/**
 * Miejsce w głównym oknie, w którym rysowane są pełnoekranowe edytory. Osobne okno dialogu na części telefonów (Android 15, nawigacja
 * gestami) wychodziło poza ekran i chowało przyciski na dole; w głównym oknie marginesy pasków systemowych i klawiatury działają tak samo
 * jak na zwykłych ekranach.
 */
/** Rodzaj warstwy: zwykły edytor, edytor z kobaltowym nagłówkiem (jasne ikony paska stanu) albo szklany arkusz (rozmywa ekran pod spodem). */
enum class OverlayKind { Full, Hero, Sheet }

class OverlayHost {
    class Entry(val key: Any, val kind: OverlayKind, val content: @Composable () -> Unit)
    val entries = mutableStateListOf<Entry>()

    /** Najwyższa warstwa zasłaniająca ekran w całości; null, gdy ekran pod spodem widać. */
    val cover: OverlayKind? get() = entries.lastOrNull { it.kind != OverlayKind.Sheet }?.kind
    val sheetOpen: Boolean get() = entries.any { it.kind == OverlayKind.Sheet }

    fun put(key: Any, kind: OverlayKind = OverlayKind.Full, content: @Composable () -> Unit) {
        val i = entries.indexOfFirst { it.key == key }
        if (i < 0) entries.add(Entry(key, kind, content)) else entries[i] = Entry(key, kind, content)
    }

    fun remove(key: Any) { entries.removeAll { it.key == key } }
}

val LocalOverlayHost = staticCompositionLocalOf<OverlayHost?> { null }

/** Rysuje zarejestrowane edytory nad całą aplikacją. */
@Composable
fun OverlayLayer(host: OverlayHost) {
    host.entries.toList().forEach { e -> androidx.compose.runtime.key(e.key) { e.content() } }
}

/** Edytor na całym ekranie z paskiem tytułu; [hero] = kobaltowy pasek, pod którym treść zaczyna się kobaltowym polem. */
@Composable
fun FullScreenDialog(title: String, onClose: () -> Unit, footer: (@Composable () -> Unit)? = null, hero: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val host = LocalOverlayHost.current
    if (host == null) {
        // bez hosta (np. testy renderowania): zwykłe okno dialogu
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            FullScreenBody(title, onClose, footer, hero, content)
        }
        return
    }
    val key = remember { Any() }
    SideEffect { host.put(key, if (hero) OverlayKind.Hero else OverlayKind.Full) { FullScreenBody(title, onClose, footer, hero, content) } }
    DisposableEffect(key) { onDispose { host.remove(key) } }
}

/** Imię wybranej osoby, gdy w aplikacji jest więcej niż jedna (null przy jednej osobie). */
val LocalPersonName = staticCompositionLocalOf<String?> { null }

@Composable
fun FullScreenBody(title: String, onClose: () -> Unit, footer: (@Composable () -> Unit)?, hero: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    // przewidywany gest Wstecz: w trakcie przeciągania okno lekko się zmniejsza i odsuwa od krawędzi (widać ekran pod spodem),
    // po puszczeniu zamyka się, a po wycofaniu gestu wraca na miejsce
    var backProgress by remember { mutableFloatStateOf(0f) }
    var fromLeft by remember { mutableStateOf(true) }
    val latestClose by rememberUpdatedState(onClose)
    androidx.activity.compose.PredictiveBackHandler { events ->
        try {
            events.collect { e -> backProgress = e.progress; fromLeft = e.swipeEdge == androidx.activity.BackEventCompat.EDGE_LEFT }
            latestClose()
        } finally {
            backProgress = 0f
        }
    }
    val corner = 28.dp * backProgress
    Surface(
        Modifier.fillMaxSize()
            .graphicsLayer {
                val k = 1f - 0.08f * backProgress
                scaleX = k; scaleY = k
                translationX = (if (fromLeft) 1f else -1f) * 16.dp.toPx() * backProgress
                shape = RoundedCornerShape(corner)
                clip = backProgress > 0f
            }
            .pointerInput(Unit) {},
        color = pal.bg,
    ) {
        val ink = if (hero) pal.heroInk else pal.ink
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            Row(Modifier.fillMaxWidth().background(if (hero) pal.hero else pal.bg).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = "Zamknij" }, contentAlignment = Alignment.Center) {
                    PhIcon(Ph.X, size = 22.dp, tint = ink)
                }
                // przy kilku osobach w pełnoekranowym edytorze widać, czyje dane są zmieniane
                Column(Modifier.padding(start = 8.dp).weight(1f)) {
                    Text(title, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = ink))
                    LocalPersonName.current?.let { Text("Osoba: $it", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = TextStyle(fontSize = 12.sp, color = if (hero) pal.heroInk2 else pal.ink3)) }
                }
            }
            if (!hero) Divider()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = if (hero) 0.dp else 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
            if (footer != null) {
                Divider()
                Box(Modifier.fillMaxWidth().background(pal.surface).padding(horizontal = 16.dp, vertical = 12.dp)) { footer() }
            }
        }
    }
}

/** Pasek postępu (np. udział przyjętych dawek). */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(pal.sunken)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(pal.accent))
    }
}

@Composable
fun ErrorText(text: String) {
    if (text.isNotEmpty()) Text(text, modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }, style = TextStyle(fontSize = 13.sp, color = pal.danger))
}

fun parseDecimal(s: String): Double? = parseNum(s)

/** Lista rozwijana z jednym wyborem (np. parametr badania). */
@Composable
fun DropdownField(label: String, options: List<Pair<String, String>>, selectedId: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        FieldLabel(label)
        Box {
            val chosen = options.firstOrNull { it.first == selectedId }?.second ?: "Wybierz"
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CtlShape).border(1.dp, pal.ctlLine, CtlShape).background(pal.surface)
                    .clickable(role = Role.DropdownList) { open = true }
                    .semantics { if (label.isNotEmpty()) contentDescription = "$label: $chosen" }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(chosen, style = TextStyle(fontSize = 16.sp, color = pal.ink), modifier = Modifier.weight(1f))
                PhIcon(Ph.CaretRight, size = 16.dp)
            }
            androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (id, text) ->
                    androidx.compose.material3.DropdownMenuItem(text = { Text(text, color = pal.ink) }, onClick = { onSelect(id); open = false })
                }
            }
        }
    }
}

/** Przełączana pigułka z ptaszkiem (wybór wielu opcji). */
@Composable
fun ToggleChip(text: String, selected: Boolean, role: Role = Role.Checkbox, onClick: () -> Unit) {
    // zewnętrzny obszar dotyku ma 48 dp, widoczny „chip” jest niższy
    Box(Modifier.heightIn(min = 48.dp).toggleable(value = selected, role = role, onValueChange = { onClick() }), contentAlignment = Alignment.CenterStart) {
        Row(
            Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, if (selected) pal.accent else pal.ctlLine, RoundedCornerShape(20.dp))
                .background(if (selected) pal.accentSoft else pal.surface).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) { Icon(Ph.Check, null, Modifier.size(15.dp), tint = pal.accent); Spacer(Modifier.size(6.dp)) }
            Text(text, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = TextStyle(fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) pal.accent else pal.ink2))
        }
    }
}

/** Mały nagłówek grupy nad listą. */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier = modifier.padding(bottom = 8.dp).semantics { heading() }, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.ink3, letterSpacing = 0.8.sp))
}

/** Przycisk z samą ikoną (np. kalendarz, wstecz); [hero]: na kobaltowym polu, w tym samym stylu co przyciski wykresu. */
@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tonal: Boolean = true, selected: Boolean = false, hero: Boolean = false) {
    if (hero) { HeroIcon(icon, description, modifier, onClick); return }
    Box(
        modifier.size(48.dp).clip(CircleShape).background(if (selected) pal.accent else if (tonal) pal.accentSoft else Color.Transparent).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description; if (selected) stateDescription = "Otwarte" },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), tint = if (selected) pal.accentInk else if (tonal) pal.accent else pal.ink) }
}

/** Usuwanie w wierszu listy: spokojna ikona kosza (pole dotyku 48 dp), żeby czerwone napisy nie konkurowały z danymi. */
@Composable
fun DeleteIcon(description: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Icon(Ph.Trash, null, Modifier.size(20.dp), tint = pal.ink3)
    }
}

/** Ikona w kolorowym kółku, np. przy wierszu ustawień. */
@Composable
fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(pal.accentSoft), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = pal.accent) }
}

/** Okno wyboru daty uruchamiane samą ikoną kalendarza. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerButton(date: LocalDate, onChange: (LocalDate) -> Unit, modifier: Modifier = Modifier, button: @Composable (open: () -> Unit) -> Unit = { IconAction(Ph.CalendarBlank, "Wybierz datę", it, modifier) }) {
    var open by remember { mutableStateOf(false) }
    button { open = true }
    if (open) {
        val st = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { st.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }; open = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Anuluj") } },
        ) { DatePicker(state = st) }
    }
}

/**
 * Przewijany poziomo rząd pigułek wyboru podsekcji (nie ściska 5 zakładek na wąskim ekranie 320 dp i przy czcionce 130%). Wybrana zakładka
 * sama wsuwa się w pole widzenia; [bleed]: margines ekranu, pod którym rząd ma się przewijać (urwana pigułka przy krawędzi mówi, że jest ich więcej).
 */
@Composable
fun ScrollPills(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, bleed: Dp = 0.dp) {
    val scroll = rememberScrollState()
    val edges = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val target = edges[selected]
    LaunchedEffect(selected, target, scroll.viewportSize) {
        val (l, r) = target ?: return@LaunchedEffect
        val view = scroll.viewportSize
        if (view == 0) return@LaunchedEffect
        val at = scroll.value; val gap = view * 0.12f
        // zostawiamy brzeg sąsiedniej pigułki, żeby było widać, że rząd się przewija
        if (r + gap > at + view) scroll.animateScrollTo((r + gap - view).toInt()) else if (l - gap < at) scroll.animateScrollTo((l - gap).toInt().coerceAtLeast(0))
    }
    Row(
        modifier.then(if (bleed > 0.dp) Modifier.fullBleed(bleed) else Modifier).fillMaxWidth().horizontalScroll(scroll).padding(horizontal = bleed).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.onGloballyPositioned { c -> val x = c.positionInParent().x; val e = x to x + c.size.width; if (edges[i] != e) edges[i] = e }
                    .heightIn(min = 48.dp).selectable(selected = on, role = Role.Tab, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.heightIn(min = 38.dp).clip(CircleShape)
                        .border(1.dp, if (on) pal.accent else pal.ctlLine, CircleShape)
                        .background(if (on) pal.accent else pal.surface)
                        .padding(horizontal = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, maxLines = 1,
                        style = TextStyle(fontSize = 13.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) pal.accentInk else pal.ink2),
                    )
                }
            }
        }
    }
}

/** Koło postępu dnia (np. przyjęte dawki leków) z ułamkiem pośrodku. */
@Composable
fun ProgressRing(done: Int, total: Int, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val track = pal.sunken
    val active = pal.accent
    val frac = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
            if (frac > 0f) {
                drawArc(
                    active, -90f, 360f * frac, useCenter = false, topLeft = topLeft, size = arcSize,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }
        FitText(
            "$done/$total",
            TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TNUM, color = pal.ink),
            wrap = false, minSp = 9f,
        )
    }
}

/** Wizualny pasek zakresu odniesienia badania: pole [0,20..0,80] to norma, kropka pokazuje położenie wyniku, a granice są podpisane pod końcami pola. */
@Composable
fun RangeBar(fraction: Float, out: Boolean, loText: String, hiText: String, modifier: Modifier = Modifier, openLow: Boolean = false) {
    val track = pal.sunken
    val band = pal.accentSoft
    val edge = pal.accent
    val dot = if (out) pal.warn else pal.accent
    val surface = pal.surface
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val h = 8.dp.toPx()
            val y = (size.height - h) / 2f
            val r = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f)
            drawRoundRect(track, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Size(size.width, h), r)
            val bandStart = if (openLow) 0f else 0.20f
            drawRoundRect(band, androidx.compose.ui.geometry.Offset(size.width * bandStart, y), androidx.compose.ui.geometry.Size(size.width * (0.80f - bandStart), h), r)
            val tick = 1.5.dp.toPx()
            listOf(0.20f to loText, 0.80f to hiText).forEach { (x, label) ->
                if (label.isNotEmpty()) drawRect(edge, androidx.compose.ui.geometry.Offset(size.width * x - tick / 2f, y), androidx.compose.ui.geometry.Size(tick, h), alpha = 0.55f)
            }
            val cx = (fraction.coerceIn(0.03f, 0.97f) * size.width)
            val rad = 5.5.dp.toPx()
            drawCircle(surface, rad + 2.dp.toPx(), androidx.compose.ui.geometry.Offset(cx, size.height / 2f))
            drawCircle(dot, rad, androidx.compose.ui.geometry.Offset(cx, size.height / 2f))
        }
        val style = TextStyle(fontSize = 11.5.sp, fontFeatureSettings = TNUM, color = pal.ink3)
        // podpis wyśrodkowany pod swoją granicą
        androidx.compose.ui.layout.Layout({ Text(loText, style = style); Text(hiText, style = style) }, Modifier.fillMaxWidth()) { m, c ->
            val p = m.map { it.measure(c.copy(minWidth = 0)) }
            layout(c.maxWidth, p.maxOf { it.height }) {
                listOf(0.20f, 0.80f).forEachIndexed { i, x -> p[i].placeRelative((c.maxWidth * x - p[i].width / 2f).toInt().coerceIn(0, (c.maxWidth - p[i].width).coerceAtLeast(0)), 0) }
            }
        }
    }
}

/** Zwięzła plakietka stanu lub informacji pomocniczej ("ok", "warn", "danger", "neutral"). */
@Composable
fun StatusPill(text: String, kind: String = "neutral", modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val (bg, fg) = when (kind) {
        "ok" -> pal.accentSoft to pal.accent
        "warn" -> pal.warnBg to pal.warn
        "danger" -> pal.dangerBg to pal.danger
        else -> pal.sunken to pal.ink2
    }
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp), tint = fg)
        Text(text, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = fg))
    }
}

/** Dotknięcie z rolą przycisku. */
internal fun Modifier.clickableButton(onClick: () -> Unit): Modifier = clickable(role = Role.Button, onClick = onClick)

/** Jeden opis zamiast treści pola (np. dzień w kalendarzu), z zachowanym wyborem i dotknięciem dla czytnika ekranu. */
internal fun Modifier.clearAndSetSemanticsKeepingClick(text: String, selected: Boolean, onClick: () -> Unit): Modifier = clearAndSetSemantics {
    contentDescription = text; this.selected = selected; role = Role.Button; onClick { onClick(); true }
}

/** Nagłówek karty, który ją rozwija i zwija. */
@Composable
fun ExpandHeader(title: String, open: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onToggle).semantics { stateDescription = if (open) "rozwinięte" else "zwinięte" }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
        Icon(Ph.CaretRight, null, Modifier.size(16.dp).rotate(if (open) -90f else 90f), tint = pal.ink3)
    }
}
