package pl.asystent.leki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties

/**
 * Okno z pytaniem albo krótkim formularzem w stylu aplikacji (zamiast `AlertDialog` z Material 3): duże zaokrąglenie, pogrubiony tytuł i pełne
 * przyciski na całą szerokość. Treść przewija się sama, więc nie dawaj w niej drugiego przewijania. [buttons] = null: okno bez przycisków (praca w toku).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LekiDialog(title: String, onDismiss: () -> Unit, buttons: (@Composable RowScope.() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    // zrzuty i kontrola układu nie widzą osobnych okien: ta sama treść z tymi samymi marginesami, narysowana na miejscu
    if (LocalStillOpen.current != null) { Box(Modifier.padding(horizontal = 20.dp, vertical = 16.dp).widthIn(max = 440.dp).fillMaxWidth()) { DialogBody(title, buttons, content) }; return }
    BasicAlertDialog(onDismiss, Modifier.padding(horizontal = 20.dp, vertical = 16.dp).widthIn(max = 440.dp).fillMaxWidth(), DialogProperties(usePlatformDefaultWidth = false)) {
        DialogBody(title, buttons, content)
    }
}

/** Sama treść okna (osobno, bo podglądy w testach nie pokazują osobnych okien). */
@Composable
internal fun DialogBody(title: String, buttons: (@Composable RowScope.() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    Column(Modifier.clip(shape).background(pal.surface).border(1.dp, pal.line, shape).padding(top = 22.dp, bottom = if (buttons == null) 22.dp else 16.dp)) {
        Text(title, Modifier.padding(horizontal = 22.dp).semantics { heading() }, style = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = pal.ink))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        if (buttons != null) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = buttons)
    }
}

/** Przycisk okna; dłuższy napis dostaje więcej miejsca. */
@Composable
fun RowScope.DialogButton(text: String, onClick: () -> Unit, primary: Boolean = false, danger: Boolean = false, enabled: Boolean = true) {
    val bg = if (primary && danger) pal.dangerBg else if (primary) pal.accent else pal.sunken
    val fg = if (primary && danger) pal.danger else if (primary) pal.accentInk else pal.ink
    val a = if (enabled) 1f else 0.45f
    Box(
        Modifier.weight(text.length + 7f).heightIn(min = 50.dp).clip(GlassPill).background(bg.copy(alpha = a)).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { FitText(text, TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = fg.copy(alpha = if (enabled) 1f else 0.7f)), textAlign = TextAlign.Center, minSp = 11.5f, wrap = ' ' in text) }
}
