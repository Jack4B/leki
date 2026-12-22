package pl.asystent.leki.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Źródło rozmycia dla arkuszy: cały ekran pod warstwą [OverlayLayer]. */
val LocalScreenHaze = staticCompositionLocalOf<HazeState?> { null }

/**
 * Szklany arkusz od dołu (etap 2b). Rysowany przez [OverlayHost] w oknie aplikacji, bo w osobnym oknie (`ModalBottomSheet`) rozmycie nie widzi ekranu.
 * Zamyka go dotknięcie tła, gest Wstecz i przeciągnięcie za uchwyt w dół. [content] dostaje funkcję `close(potem)`: arkusz zjeżdża, a dopiero potem
 * wykonuje się podana czynność. Pola i przyciski na szkle mają pełne tło.
 */
@Composable
fun GlassSheet(
    title: String, onDismiss: () -> Unit, actions: @Composable RowScope.(close: (() -> Unit) -> Unit) -> Unit,
    content: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit,
) {
    val host = LocalOverlayHost.current
    if (host == null) {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { SheetBody(title, onDismiss, actions, content) }
        return
    }
    val key = remember { Any() }
    SideEffect { host.put(key, OverlayKind.Sheet) { SheetBody(title, onDismiss, actions, content) } }
    DisposableEffect(key) { onDispose { host.remove(key) } }
}

@Composable
private fun SheetBody(
    title: String, onDismiss: () -> Unit, actions: @Composable RowScope.(close: (() -> Unit) -> Unit) -> Unit,
    content: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit,
) {
    val still = LocalStillOpen.current
    val shown = remember { Animatable(still ?: 0f) }
    var height by remember { mutableIntStateOf(0) }
    var drag by remember { mutableFloatStateOf(0f) }
    var back by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismiss)
    val enter = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(Unit) { if (still == null) shown.animateTo(1f, enter) }
    // drugi dotyk w trakcie zamykania nie może wykonać czynności jeszcze raz
    fun close(then: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch { shown.animateTo(0f, tween(180)); then() }
    }
    androidx.activity.compose.PredictiveBackHandler(enabled = !closing) { events ->
        try {
            events.collect { back = it.progress }
            close { latestDismiss() }
        } finally { back = 0f }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = 0.42f * shown.value.coerceIn(0f, 1f)) }
                .pointerInput(Unit) { detectTapGestures { close { latestDismiss() } } },
        )
        val shape = RoundedCornerShape(34.dp)
        Column(
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 10.dp, vertical = 8.dp).widthIn(max = 560.dp).fillMaxWidth()
                // przesunięcie w fazie układu (nie graphicsLayer), żeby rozmycie nadążało za arkuszem
                .offset { IntOffset(0, if (height == 0) 10_000 else ((1f - shown.value) * (height + 200) + drag + back * 48.dp.toPx()).roundToInt()) }
                .onSizeChanged { height = it.height }
                .glass(LocalScreenHaze.current, shape, pal.glass.copy(alpha = 0.86f), floor = 0.8f)
                .pointerInput(Unit) {}
                .semantics { paneTitle = title; dismiss { close { latestDismiss() }; true } },
        ) {
            Column(
                Modifier.fillMaxWidth().draggable(
                    rememberDraggableState { drag = (drag + it).coerceAtLeast(0f) }, Orientation.Vertical,
                    onDragStopped = { v ->
                        if (drag > height * 0.28f || v > 1400f) close { latestDismiss() }
                        else androidx.compose.animation.core.animate(drag, 0f) { x, _ -> drag = x }
                    },
                ).padding(start = 20.dp, end = 20.dp, top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(width = 44.dp, height = 5.dp).background(pal.ink3, GlassPill))
                Text(title, Modifier.fillMaxWidth().padding(top = 14.dp).semantics { heading() }, style = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, color = pal.ink))
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content(::close) }
            // przyciski poza przewijaną częścią: przy dużej czcionce i klawiaturze zawsze widać całe „Zapisz”
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { actions(::close) }
        }
    }
}
