package pl.asystent.leki.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Pełnoekranowy edytor z kobaltowym nagłówkiem, szklanym paskiem tytułu i szklaną stopką (etap 2b, makieta „Edycja leku”).
 *
 * [origin]: położenie dotkniętej karty; edytor rośnie z niej, a po [leaving] = true zwija się z powrotem i dopiero wtedy woła [onClosed]. To własne
 * przekształcenie warstwy, a nie `SharedTransitionLayout`: tamten mierzyłby dwa razy całą aplikację, bo lista i edytor są w różnych gałęziach drzewa.
 */
@Composable
fun HeroEditor(
    title: String, headline: String, sub: String, onClose: () -> Unit, origin: Rect?, leaving: Boolean, onClosed: () -> Unit, error: String = "",
    footer: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit,
) {
    val body = @Composable { HeroBody(title, headline, sub, onClose, origin, leaving, onClosed, error, footer, content) }
    val host = LocalOverlayHost.current
    if (host == null) {
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { body() }
        return
    }
    val key = remember { Any() }
    SideEffect { host.put(key, OverlayKind.Hero, body) }
    DisposableEffect(key) { onDispose { host.remove(key) } }
}

/** Górny fragment warstwy o wysokości [h] z zaokrąglonymi rogami: okno rosnące z karty. */
private class TopPart(val h: Float, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(RoundRect(0f, 0f, size.width, h, CornerRadius(radius)))
}

/** Pole z klawiaturą ma się wysunąć spod szklanego paska i stopki, a nie tylko wejść w obszar przewijania. */
@OptIn(ExperimentalFoundationApi::class)
private class InsetBringIntoView(val top: Float, val bottom: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val end = containerSize - bottom
        return when {
            offset >= top && offset + size <= end -> 0f
            offset < top || size > end - top -> offset - top
            else -> offset + size - end
        }
    }
}

private val OPEN = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroBody(
    title: String, headline: String, sub: String, onClose: () -> Unit, origin: Rect?, leaving: Boolean, onClosed: () -> Unit, error: String,
    footer: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit,
) {
    val still = LocalStillOpen.current
    val open = remember { Animatable(still ?: if (origin == null) 1f else 0f) }
    val latestClosed by rememberUpdatedState(onClosed)
    val latestClose by rememberUpdatedState(onClose)
    LaunchedEffect(leaving) {
        if (leaving) { open.animateTo(0f, tween(240)); latestClosed() } else if (still == null) open.animateTo(1f, tween(380, easing = OPEN))
    }
    var backProgress by remember { mutableFloatStateOf(0f) }
    var fromLeft by remember { mutableStateOf(true) }
    androidx.activity.compose.PredictiveBackHandler(enabled = !leaving) { events ->
        try {
            events.collect { e -> backProgress = e.progress; fromLeft = e.swipeEdge == androidx.activity.BackEventCompat.EDGE_LEFT }
            latestClose()
        } finally { backProgress = 0f }
    }
    val card = pal.surface
    val haze = rememberHazeState()
    val density = LocalDensity.current
    val edges = remember(density) { with(density) { InsetBringIntoView(96.dp.toPx(), 104.dp.toPx()) } }
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            val t = open.value
            if (origin != null && t < 1f) {
                val r = lerp(origin, Rect(0f, 0f, size.width, size.height), t)
                val k = (r.width / size.width).coerceAtLeast(0.01f)
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = k; scaleY = k; translationX = r.left; translationY = r.top
                shape = TopPart(r.height / k, 24.dp.toPx() * (1f - t) / k); clip = true
            } else if (backProgress > 0f) {
                transformOrigin = TransformOrigin.Center
                val k = 1f - 0.08f * backProgress
                scaleX = k; scaleY = k; translationX = (if (fromLeft) 1f else -1f) * 16.dp.toPx() * backProgress
                shape = RoundedCornerShape(28.dp * backProgress); clip = true
            }
        }.drawWithContent {
            drawContent()
            // na początku widać czystą kartę, z której dopiero wyłania się edytor
            val cover = 1f - open.value / 0.5f
            if (cover > 0f) drawRect(card, alpha = cover.coerceAtMost(1f))
        }.background(pal.bg).pointerInput(leaving) {
            // w trakcie zwijania edytor nie przyjmuje dotyku (drugie „Zapisz”)
            if (leaving) awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
        },
    ) {
        Box(Modifier.fillMaxSize().imePadding()) {
            CompositionLocalProvider(LocalBringIntoViewSpec provides edges) {
                Column(Modifier.fillMaxSize().hazeSource(haze).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        Modifier.fillMaxWidth().background(pal.hero).statusBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(start = 24.dp, end = 24.dp, top = 82.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(headline, Modifier.semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = pal.heroInk))
                        Text(sub, maxLines = 3, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = pal.heroInk2))
                    }
                    Column(
                        Modifier.offset(y = (-24).dp).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 14.dp).widthIn(max = 720.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp), content = content,
                    )
                    Spacer(Modifier.navigationBarsPadding().height(84.dp))
                }
            }
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(pal.hero))
            Row(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 14.dp, vertical = 8.dp).widthIn(max = 720.dp)
                    .fillMaxWidth().heightIn(min = 56.dp).glass(haze, GlassPill, androidx.compose.ui.graphics.lerp(pal.hero, pal.heroInk, 0.08f).copy(alpha = 0.9f), pal.heroInk.copy(alpha = 0.3f), floor = 0.9f).padding(start = 4.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose).semantics { contentDescription = "Zamknij" }, contentAlignment = Alignment.Center) { PhIcon(Ph.X, size = 21.dp, tint = pal.heroInk) }
                Column(Modifier.weight(1f).padding(start = 6.dp)) {
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = pal.heroInk))
                    // przy kilku osobach widać, czyje dane są zmieniane
                    LocalPersonName.current?.let { Text("Osoba: $it", maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 12.sp, color = pal.heroInk2)) }
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 14.dp, vertical = 10.dp).widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (error.isNotEmpty()) Box(Modifier.fillMaxWidth().shadow(6.dp, CardShape).background(pal.surface, CardShape).border(1.dp, pal.danger, CardShape).padding(14.dp)) { ErrorText(error) }
                Row(
                    Modifier.fillMaxWidth().shadow(10.dp, GlassPill).glass(haze, GlassPill, pal.glass.copy(alpha = 0.8f)).padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), content = footer,
                )
            }
        }
    }
}
