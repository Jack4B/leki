package pl.asystent.leki.widget

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import pl.asystent.leki.R
import pl.asystent.leki.core.ArcState
import pl.asystent.leki.core.BpWidgetText
import pl.asystent.leki.core.DosesWidget
import pl.asystent.leki.core.WidgetAction
import pl.asystent.leki.core.WidgetMood
import pl.asystent.leki.core.WidgetRow

/** Co robią dotknięcia widżetu. */
class WidgetIntents(val open: Intent, val take: (slotId: String) -> Intent, val undo: (slotId: String) -> Intent)

/** Jeden gotowy widok widżetu (treść policzona wcześniej), składany od nowa przy każdym odświeżeniu przez [WidgetHost]. */
class OneWidget(private val content: @Composable () -> Unit) : GlanceAppWidget() {
    /** Dokładny rozmiar z ekranu głównego: układ i łuk dopasowują się do niego (osobno w pionie i w poziomie). */
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { content() }
}

/** Rozmiary układów; wspólne dla obu widżetów. */
enum class WidgetForm {
    /** Pasek 4×1. */ Bar, /** Pasek węższy niż trzy kratki: tylko godzina i ikona. */ Chip, /** 2×2. */ Small, /** 4×2. */ Medium, /** 4×4. */ Big;

    companion object {
        fun of(s: DpSize): WidgetForm = when {
            s.width < 230.dp -> if (s.height < 110.dp) Chip else Small
            s.height < 132.dp -> Bar
            s.height < 262.dp -> Medium
            else -> Big
        }
    }
}

/** Duża czcionka systemowa powiększa też widżet, ale najwyżej o 30%, bo jego rozmiar się nie zmienia. */
@Composable
private fun fs(): Float = LocalContext.current.resources.configuration.fontScale.coerceAtLeast(0.5f)
@Composable
private fun scaled(sp: Float): TextUnit = fs().let { (sp * minOf(it, 1.3f) / it).sp }
/** Wysokość wiersza tekstu po powiększeniu. */
@Composable
private fun line(dp: Float): Dp = (dp * minOf(fs(), 1.3f)).dp

@Composable
private fun T(text: String, size: Float, color: ColorProvider, bold: Boolean = false, center: Boolean = false, lines: Int = 1, modifier: GlanceModifier = GlanceModifier) =
    Text(text, modifier, TextStyle(color, scaled(size), if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = if (center) TextAlign.Center else TextAlign.Start), lines)

@Composable
private fun Icon(@DrawableRes res: Int, tint: ColorProvider, size: Dp = 20.dp) = Image(ImageProvider(res), null, GlanceModifier.size(size), colorFilter = ColorFilter.tint(tint))

/** Tło widżetu z zaokrągleniem systemu (Android 12+) albo własnym. */
@Composable
private fun Card(c: WidgetColors, open: Intent, content: @Composable () -> Unit) {
    val m = GlanceModifier.fillMaxSize().appWidgetBackground().background(ImageProvider(R.drawable.widget_card), ContentScale.FillBounds, ColorFilter.tint(c.bg))
        .clickable(actionStartActivity(open))
    Box(if (Build.VERSION.SDK_INT >= 31) m.cornerRadius(android.R.dimen.system_app_widget_background_radius) else m) { content() }
}

@Composable
private fun Pill(text: String, @DrawableRes icon: Int, c: WidgetColors, onClick: Action, describe: String, modifier: GlanceModifier, filled: Boolean = true) {
    val fg = if (filled) c.buttonInk else c.ink
    val bg = if (filled) modifier.background(ImageProvider(R.drawable.widget_pill), ContentScale.FillBounds, ColorFilter.tint(c.button))
    else modifier.background(ImageProvider(R.drawable.widget_pill_line), ContentScale.FillBounds, ColorFilter.tint(c.ink2))
    Row(
        bg.height(48.dp).cornerRadius(24.dp).clickable(onClick).semantics { contentDescription = describe }.padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, fg, 18.dp); Spacer(GlanceModifier.width(8.dp)); T(text, 16f, fg, bold = true)
    }
}

@Composable
private fun Round(@DrawableRes icon: Int, c: WidgetColors, onClick: Action, describe: String, filled: Boolean, face: Dp = 48.dp) {
    Box(GlanceModifier.size(48.dp).cornerRadius(24.dp).clickable(onClick).semantics { contentDescription = describe }, Alignment.Center) {
        Box(
            GlanceModifier.size(face).background(ImageProvider(if (filled) R.drawable.widget_pill else R.drawable.widget_pill_line), ContentScale.FillBounds, ColorFilter.tint(if (filled) c.button else c.ink2)),
            Alignment.Center,
        ) { Icon(icon, if (filled) c.buttonInk else c.ink) }
    }
}

// ---------- Dawki ----------

@Composable
fun DosesContent(w: DosesWidget, c: WidgetColors, i: WidgetIntents) {
    val size = LocalSize.current
    Card(c, i.open) {
        when (WidgetForm.of(size)) {
            WidgetForm.Chip -> Row(GlanceModifier.fillMaxSize().padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) { T(w.small, 17f, c.ink, true); T(w.subSmall, 13f, c.ink2) }
                Buttons(w, c, i, GlanceModifier, compact = true)
            }
            WidgetForm.Bar -> Row(GlanceModifier.fillMaxSize().padding(start = 18.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Badge(w, c)
                Column(GlanceModifier.defaultWeight()) { T(w.title, 17f, c.ink, true); T(w.subBar, 14f, c.ink2) }
                if (w.takeSlot != null || w.undoSlot != null) Spacer(GlanceModifier.width(8.dp))
                Buttons(w, c, i, GlanceModifier, compact = w.takeSlot == null)
            }
            WidgetForm.Small -> Small(w, c, i, size)
            WidgetForm.Medium -> Medium(w, c, i, size)
            WidgetForm.Big -> Big(w, c, i, size)
        }
    }
}

/** Ikona stanu po lewej: ostrzeżenie, koniec dnia, dzień bez leków, dane niedostępne. Zwykła pora jej nie ma. */
private fun badge(w: DosesWidget): Int? = when (w.mood) {
    WidgetMood.Slot -> null; WidgetMood.Late -> R.drawable.ic_w_warning; WidgetMood.Done -> R.drawable.ic_w_check
    WidgetMood.Empty -> R.drawable.ic_w_pill; WidgetMood.Locked -> R.drawable.ic_w_lock; WidgetMood.NoPerson -> R.drawable.ic_w_user
}

@Composable
private fun Badge(w: DosesWidget, c: WidgetColors, gap: Boolean = true) {
    val icon = badge(w) ?: return
    Box(GlanceModifier.size(40.dp).background(ImageProvider(R.drawable.widget_badge), ContentScale.FillBounds, ColorFilter.tint(c.ink)), Alignment.Center) { Icon(icon, if (w.mood == WidgetMood.Late) c.warn else c.ink, 22.dp) }
    if (gap) Spacer(GlanceModifier.width(12.dp))
}

/** „Wzięte” (z małym „Cofnij” obok, gdy przed chwilą odhaczono inną porę) albo samo „Cofnij”. */
@Composable
private fun Buttons(w: DosesWidget, c: WidgetColors, i: WidgetIntents, modifier: GlanceModifier, compact: Boolean = false, small: Boolean = false) {
    val take = w.takeSlot; val undo = w.undoSlot
    if (take == null && undo == null) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val wide = if (modifier === GlanceModifier) GlanceModifier else GlanceModifier.defaultWeight()
        if (take != null) {
            if (undo != null) { Round(R.drawable.ic_w_undo, c, actionSendBroadcast(i.undo(undo)), "Cofnij odhaczenie: ${w.undoName}", filled = false); Spacer(GlanceModifier.width(8.dp)) }
            val say = "Odhacz jako wzięte: ${w.takeName}"
            if (compact) Round(R.drawable.ic_w_check, c, actionSendBroadcast(i.take(take)), say, filled = true, face = 44.dp)
            else Pill("Wzięte", R.drawable.ic_w_check, c, actionSendBroadcast(i.take(take)), say, wide)
        } else if (undo != null) {
            val say = "Cofnij odhaczenie: ${w.undoName}"
            if (compact) Round(R.drawable.ic_w_undo, c, actionSendBroadcast(i.undo(undo)), say, filled = false)
            else Pill(if (small) "Cofnij" else "Cofnij: ${w.undoName}", R.drawable.ic_w_undo, c, actionSendBroadcast(i.undo(undo)), say, wide, filled = false)
        }
    }
}

/** Łuk dnia z tytułem w środku. [below]: ile miejsca pod łukiem zostaje na podpis. */
@Composable
private fun ArcBlock(w: DosesWidget, c: WidgetColors, width: Dp, height: Dp, title: String, titleSp: Float, sub: String, pad: Float, r: Float, below: Dp = 0.dp) {
    val arc = w.arc ?: return
    val art = WidgetArt.arc(LocalContext.current, arc, w.focusId, width, height - below, pad, r)
    Box(GlanceModifier.fillMaxWidth().height(height), Alignment.BottomCenter) {
        Box(GlanceModifier.fillMaxSize(), Alignment.TopCenter) {
            val m = GlanceModifier.fillMaxWidth().height(height - below)
            Image(ImageProvider(art.line), "Łuk dnia. " + arc.description, m, ContentScale.FillBounds, ColorFilter.tint(c.line))
            if (art.mark != null) Image(ImageProvider(art.mark), null, m, ContentScale.FillBounds, ColorFilter.tint(c.warn))
        }
        Column(GlanceModifier.fillMaxWidth().padding(horizontal = if (below > 0.dp) 8.dp else (pad + 30).dp), horizontalAlignment = Alignment.CenterHorizontally) {
            T(title, titleSp, c.ink, true, center = true); T(sub, 14f, c.ink2, center = true)
        }
    }
}

@Composable
private fun Message(w: DosesWidget, c: WidgetColors, title: String, sub: String, modifier: GlanceModifier) = Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Badge(w, c)
    Column(GlanceModifier.defaultWeight()) { T(title, 18f, c.ink, true); T(sub, 14f, c.ink2, lines = 2) }
}

@Composable
private fun Medium(w: DosesWidget, c: WidgetColors, i: WidgetIntents, size: DpSize) {
    val button = w.takeSlot != null || w.undoSlot != null
    val area = size.height - 14.dp - if (button) 58.dp else 8.dp
    Column(GlanceModifier.fillMaxSize().padding(bottom = 14.dp)) {
        // spóźnienie ma być widać od razu: zamiast łuku ikona i zdanie; łuk nie mieści się też na niskim widżecie z dużą czcionką
        if (w.arc != null && w.mood != WidgetMood.Late && area >= line(45f) + 36.dp) ArcBlock(w, c, size.width, area, w.title, 20f, w.sub, 26f, 9f)
        else Message(w, c, w.title, w.sub, GlanceModifier.defaultWeight().padding(horizontal = 18.dp))
        if (button) { Spacer(GlanceModifier.height(10.dp)); Buttons(w, c, i, GlanceModifier.fillMaxWidth().padding(horizontal = 14.dp)) }
    }
}

@Composable
private fun Small(w: DosesWidget, c: WidgetColors, i: WidgetIntents, size: DpSize) {
    val button = w.takeSlot != null || w.undoSlot != null
    val area = size.height - 12.dp - if (button) 54.dp else 10.dp
    val below = line(17f)
    Column(GlanceModifier.fillMaxSize().padding(bottom = 12.dp)) {
        val slot = w.mood == WidgetMood.Slot || w.mood == WidgetMood.Late
        if (slot && w.arc != null && area >= line(47f) + 14.dp) ArcBlock(w, c, size.width, area, w.small, 24f, w.subSmall, 20f, 7f, below)
        else Column(GlanceModifier.fillMaxWidth().defaultWeight().padding(start = 14.dp, end = 14.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!slot && area >= line(56f) + 54.dp) { Badge(w, c, gap = false); Spacer(GlanceModifier.height(8.dp)) }
            T(w.small, if (slot) 24f else 16f, c.ink, true, lines = if (slot) 1 else 2); T(w.subSmall, 13f, c.ink2, lines = if (slot) 1 else 2)
        }
        if (button) { Spacer(GlanceModifier.height(6.dp)); Buttons(w, c, i, GlanceModifier.fillMaxWidth().padding(horizontal = 12.dp), compact = w.takeSlot != null && w.undoSlot != null && size.width < 150.dp, small = true) }
    }
}

@Composable
private fun Big(w: DosesWidget, c: WidgetColors, i: WidgetIntents, size: DpSize) {
    if (w.rows.isEmpty()) { Message(w, c, w.title, w.sub, GlanceModifier.fillMaxSize().padding(horizontal = 20.dp)); return }
    val head = maxOf(108.dp, line(45f) + 56.dp)
    val room = size.height - head - 18.dp
    val n = (room / maxOf(50.dp, line(40f) + 6.dp)).toInt().coerceIn(1, minOf(w.rows.size, 9))
    val h = minOf(room / n, 64.dp)
    // gdy pory się nie mieszczą, widać okolice bieżącej
    val at = w.rows.indexOfFirst { it.now }.takeIf { it >= 0 } ?: w.rows.indexOfFirst { it.state != ArcState.Done && it.state != ArcState.Skipped }.coerceAtLeast(0)
    val from = (at - 1).coerceIn(0, w.rows.size - n)
    Column(GlanceModifier.fillMaxSize()) {
        ArcBlock(w, c, size.width, head, w.title, 20f, w.subBig, 26f, 9f)
        Spacer(GlanceModifier.height(10.dp))
        Column(GlanceModifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp)) {
            w.rows.subList(from, from + n).forEachIndexed { k, r -> Line(r, c, i, h, k > 0) }
        }
    }
}

@Composable
private fun Line(r: WidgetRow, c: WidgetColors, i: WidgetIntents, h: Dp, divider: Boolean) {
    Column(GlanceModifier.fillMaxWidth().height(h)) {
        if (divider) Image(ImageProvider(R.drawable.widget_divider), null, GlanceModifier.fillMaxWidth().height(1.dp), ContentScale.FillBounds, ColorFilter.tint(c.ink))
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            T(r.time, 16f, c.ink, true, modifier = GlanceModifier.width(line(54f)))
            Column(GlanceModifier.defaultWeight()) { T(r.name, 16f, c.ink, true); T(r.detail, 13f, c.ink2) }
            val what = "${r.time} ${r.name}"
            when (r.action) {
                WidgetAction.Take -> Round(R.drawable.ic_w_check, c, actionSendBroadcast(i.take(r.slotId)), "Odhacz jako wzięte: $what", filled = true, face = 40.dp)
                WidgetAction.Undo -> Round(R.drawable.ic_w_undo, c, actionSendBroadcast(i.undo(r.slotId)), "Cofnij odhaczenie: $what", filled = false, face = 40.dp)
                WidgetAction.None -> Box(GlanceModifier.size(48.dp), Alignment.Center) {
                    if (r.state == ArcState.Done) Icon(R.drawable.ic_w_check, c.line, 22.dp)
                    else Image(ImageProvider(if (r.state == ArcState.Skipped) R.drawable.widget_dash else R.drawable.widget_ring), null, GlanceModifier.size(26.dp), colorFilter = ColorFilter.tint(if (r.state == ArcState.Late) c.warn else c.ink2))
                }
            }
        }
    }
}

// ---------- Ciśnienie ----------

@Composable
fun BpContent(w: BpWidgetText, c: WidgetColors, open: Intent, add: Intent) {
    val size = LocalSize.current
    val ctx = LocalContext.current
    val form = WidgetForm.of(size)
    val title = w.value ?: w.title
    val say = if (w.value != null) "Ciśnienie ${w.value}, ${w.sub}" else "${w.title}. ${w.sub}"
    @Composable fun Plus() { if (w.canAdd) Round(R.drawable.ic_w_plus, c, actionStartActivity(add), "Dodaj pomiar ciśnienia", filled = true) }
    Card(c, open) {
        if (form == WidgetForm.Bar || form == WidgetForm.Chip) Row(GlanceModifier.fillMaxSize().padding(start = 20.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().semantics { contentDescription = say }) { T(title, if (w.value != null) 22f else 17f, c.ink, true); T(if (form == WidgetForm.Chip) w.sub.removePrefix("Ostatni pomiar ") else w.sub, 14f, c.ink2, lines = if (form == WidgetForm.Chip && !w.canAdd) 2 else 1) }
            if (w.sys.size > 1 && size.width >= 270.dp) {
                val sw = (size.width - 220.dp).coerceAtMost(180.dp); val sh = minOf(size.height - 20.dp, 56.dp)
                Image(ImageProvider(WidgetArt.spark(ctx, w.sys, w.dia, sw, sh)), null, GlanceModifier.width(sw).height(sh), colorFilter = ColorFilter.tint(c.line)); Spacer(GlanceModifier.width(12.dp))
            }
            Plus()
        } else Column(GlanceModifier.fillMaxSize().padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 14.dp)) {
            Column(GlanceModifier.fillMaxWidth().semantics { contentDescription = say }) { T(title, if (w.value != null) 26f else 17f, c.ink, true); T(w.sub, 14f, c.ink2, lines = 2) }
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val room = size.width - 32.dp - 60.dp
                val tall = size.height - 30.dp - line(if (w.value != null) 52f else 58f)
                if (w.sys.size > 1 && room >= 50.dp && tall >= 36.dp) {
                    val sh = if (form == WidgetForm.Small) minOf(tall, 64.dp) else tall
                    Image(ImageProvider(WidgetArt.spark(ctx, w.sys, w.dia, room, sh)), null, GlanceModifier.width(room).height(sh), colorFilter = ColorFilter.tint(c.line))
                } else if (tall >= 48.dp) Icon(R.drawable.ic_w_heart, c.ink2, 26.dp)
                Spacer(GlanceModifier.defaultWeight()); Plus()
            }
        }
    }
}
