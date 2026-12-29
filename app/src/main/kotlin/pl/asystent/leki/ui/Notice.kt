package pl.asystent.leki.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Treść komunikatu na dole ekranu. [actionLabel]: główna czynność („Cofnij”), [alt]: druga, obok niej (np. „O czasie, 08:00”),
 * [warn]: coś się nie udało i trzeba to zauważyć.
 */
class NoticeData(
    override val message: String,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long,
    val alt: Pair<String, () -> Unit>? = null,
    val warn: Boolean = false,
) : SnackbarVisuals {
    override val withDismissAction: Boolean get() = false
}

/** Pokazuje komunikat [NoticeData]; druga funkcja wykonuje się po dotknięciu [NoticeData.actionLabel]. */
val LocalNotice = staticCompositionLocalOf<(NoticeData, () -> Unit) -> Unit> { { _, _ -> } }

/** Czas komunikatu z czynnością w Material 3 ([SnackbarDuration.Long]); usługi dostępności mogą go wydłużyć. */
private const val LONG_MS = 10_000L

/** Miejsce na komunikaty: kolejka, czas i ogłaszanie przez czytnik ekranu z Material 3, wygląd własny ([NoticePill]). */
@Composable
fun NoticeHost(state: SnackbarHostState, haze: HazeState?, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
        val n = data.visuals as? NoticeData ?: NoticeData(data.visuals.message, data.visuals.actionLabel, data.visuals.duration)
        val left = remember(data) { Animatable(1f) }
        val access = LocalAccessibilityManager.current
        LaunchedEffect(data) {
            if (n.duration != SnackbarDuration.Long) return@LaunchedEffect
            val ms = access?.calculateRecommendedTimeoutMillis(LONG_MS, containsIcons = true, containsText = true, containsControls = true) ?: LONG_MS
            // „bez limitu czasu” w ustawieniach dostępności: komunikat nie znika sam, więc nie odliczamy
            // odliczanie to informacja, nie ozdoba: idzie prawdziwym czasem także przy zmienionej skali animacji w systemie
            if (ms < 3_600_000L) withContext(object : MotionDurationScale { override val scaleFactor = 1f }) { left.animateTo(0f, tween(ms.toInt(), easing = LinearEasing)) }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            NoticePill(n, { left.value }, haze, onAction = { data.performAction() }, onDismiss = { data.dismiss() })
        }
    }
}

/**
 * Komunikat: szklana pigułka tak szeroka jak jej treść, z czynnością w małym polu. Pierścień wokół znaku pokazuje, ile czasu zostało na cofnięcie.
 * Przesunięcie w bok zamyka. Pole dotyku przycisków ma 48 dp, choć widać niższe.
 */
@Composable
fun NoticePill(n: NoticeData, left: () -> Float, haze: HazeState?, onAction: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val away = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.toPx() }
    val back = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val shape = RoundedCornerShape(26.dp)
    // ciemna pigułka w obu motywach: w jasnym odcina się od treści, w ciemnym nie razi jasną plamą
    val body = if (pal.dark) pal.sunken else pal.ink
    val fg = if (pal.dark) pal.ink else pal.bg
    val act = if (n.warn) pal.heroWarn else pal.snackAction
    val track = fg.copy(alpha = 0.22f)
    Row(
        modifier
            .offset { IntOffset(drag.value.roundToInt(), 0) }
            .alpha((1f - abs(drag.value) / (away * 4f)).coerceIn(0.2f, 1f))
            .draggable(rememberDraggableState { d -> scope.launch { drag.snapTo(drag.value + d) } }, Orientation.Horizontal, onDragStopped = { v ->
                if (abs(drag.value) > away || abs(v) > 1200f) onDismiss() else drag.animateTo(0f, back)
            })
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
            .glass(haze, shape, body.copy(alpha = 0.88f), line = Color.White.copy(alpha = if (pal.dark) 0.16f else 0.10f), floor = 0.86f)
            .widthIn(max = 520.dp).heightIn(min = 48.dp)
            .semantics { liveRegion = if (n.warn) LiveRegionMode.Assertive else LiveRegionMode.Polite; dismiss { onDismiss(); true } }
            .padding(start = 12.dp, end = if (n.actionLabel == null) 18.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (n.warn) PhIcon(Ph.Warning, size = 20.dp, tint = act)
        else if (n.actionLabel != null) Box(
            Modifier.size(24.dp).drawBehind {
                val w = 2.2.dp.toPx(); val o = Offset(w / 2, w / 2); val sz = Size(size.width - w, size.height - w)
                drawArc(track, 0f, 360f, false, o, sz, style = Stroke(w))
                drawArc(act, -90f, 360f * left().coerceIn(0f, 1f), false, o, sz, style = Stroke(w, cap = StrokeCap.Round))
            },
            contentAlignment = Alignment.Center,
        ) { PhIcon(Ph.Check, size = 12.dp, tint = act) }
        val text: @Composable (Modifier) -> Unit = { m -> Text(n.message, m, style = MESSAGE_TEXT.copy(color = fg)) }
        val actions: @Composable () -> Unit = {
            if (n.actionLabel != null) Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                n.alt?.let { (label, run) -> NoticeAction(label, act, filled = true) { onDismiss(); run() } }
                NoticeAction(n.actionLabel, act, filled = n.alt == null, onClick = onAction)
            }
        }
        // gdy obok czynności tekst zająłby więcej niż wiersz (przy jednej czynności: niż dwa), stoi nad przyciskami
        if (n.actionLabel != null && !beside(n)) Column(Modifier.weight(1f, fill = false)) { text(Modifier.padding(top = 11.dp, end = 10.dp)); actions() }
        else { text(Modifier.weight(1f, fill = false).padding(vertical = 9.dp)); actions() }
    }
}

/** Czy tekst komunikatu mieści się obok czynności na tym ekranie. */
@Composable
private fun beside(n: NoticeData): Boolean {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val conf = androidx.compose.ui.platform.LocalConfiguration.current; val density = androidx.compose.ui.platform.LocalDensity.current
    return remember(n, conf, density) {
        with(density) {
            fun w(t: String, st: TextStyle) = measurer.measure(t, st.inter(), maxLines = 1, softWrap = false).size.width.toDp()
            // marginesy pigułki i ekranu, pierścień z odstępami, wypełnienie przycisków
            val used = 28.dp + 18.dp + 24.dp + 16.dp + w(n.actionLabel.orEmpty(), ACTION_TEXT) + (if (n.alt == null) 26.dp else 46.dp + w(n.alt.first, ACTION_TEXT))
            val room = minOf(conf.screenWidthDp.dp, 548.dp) - used
            w(n.message, MESSAGE_TEXT) <= room * (if (n.alt == null) 1.8f else 1f)
        }
    }
}

private val MESSAGE_TEXT = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TNUM)
private val ACTION_TEXT = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM)

@Composable
private fun NoticeAction(text: String, color: Color, filled: Boolean, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(GlassPill).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.heightIn(min = 32.dp).clip(GlassPill).background(if (filled) color.copy(alpha = 0.18f) else Color.Transparent).padding(horizontal = if (filled) 12.dp else 9.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, maxLines = 1, softWrap = false, style = ACTION_TEXT.copy(color = color)) }
    }
}
