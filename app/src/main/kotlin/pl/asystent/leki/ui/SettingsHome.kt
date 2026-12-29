package pl.asystent.leki.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import pl.asystent.leki.BuildConfig
import pl.asystent.leki.LocalLock
import pl.asystent.leki.ProfileInfo
import pl.asystent.leki.Store
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.AppStatus
import pl.asystent.leki.core.NotifyState
import pl.asystent.leki.core.StatusItem
import pl.asystent.leki.core.StatusKind
import pl.asystent.leki.core.appStatus
import pl.asystent.leki.core.daysBetween
import pl.asystent.leki.core.expiryAlerts
import pl.asystent.leki.core.isActive
import pl.asystent.leki.core.lowStock
import pl.asystent.leki.core.plN
import pl.asystent.leki.reminders.Reminders
import java.time.LocalDate
import java.time.ZoneId

/** Kafelek Ustawień; [alert] zamiast podsumowania mówi, co jest do zrobienia. */
private class Tile(val page: String, val icon: ImageVector, val title: String, val sub: String, val alert: String = "")

/**
 * Strona główna Ustawień (makieta zaakceptowana w 0.39): osoby i stan aplikacji na kobaltowym polu, a pod nimi kafelki. Na szerokim ekranie
 * pole ma osobną kolumnę. [onPage] dostaje nazwę podstrony.
 */
@Composable
internal fun SettingsHome(s: AppState, store: Store, profiles: List<ProfileInfo>, activeId: String, state: LazyListState, modifier: Modifier, onPage: (String) -> Unit) {
    val ctx = LocalContext.current
    val now by rememberNow(); val today = now.toLocalDate()
    // po powrocie z ustawień telefonu zgody mogą być inne
    var tick by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose {} }
    val notify = remember(tick, s.settings.remindOn) {
        if (!s.settings.remindOn) NotifyState.Ok
        else runCatching {
            if (!Reminders.canNotify(ctx) || Reminders.channelBlocked(ctx)) NotifyState.Blocked else if (!Reminders.canScheduleExact(ctx)) NotifyState.Late else NotifyState.Ok
        }.getOrDefault(NotifyState.Ok)
    }
    val lock = LocalLock.current
    val status = remember(s, now, notify, lock?.enabled, lock?.graceIndex) { s.appStatus(now, ZoneId.systemDefault(), notify, lock?.takeIf { it.enabled }?.graceIndex) }
    val tiles: LazyListScope.() -> Unit = {
        item { TileGrid("Plan", planTiles(s, today), onPage) }
        item {
            TileGrid("Aplikacja", listOf(
                Tile("Look", Ph.Palette, "Wygląd", lookSummary(s.settings)), Tile("General", Ph.Sliders, "Ogólne", "imię, woda, progi, notatki"),
                Tile("Data", Ph.FloppyDisk, "Kopie i dane", "plik, folder, CSV, szyfrowanie"), Tile("About", Ph.Info, "O aplikacji", BuildConfig.VERSION_NAME.replace("-preview", " (testowa)").let { "wersja $it" }),
            ), onPage)
        }
    }
    val top: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            People(store, profiles, activeId) { onPage("People") }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).semantics(mergeDescendants = true) { heading() }) {
                Text(status.title, style = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = pal.heroInk))
                Text(status.sentence, style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = pal.heroInk2))
            }
        }
    }
    val card: @Composable (HazeState) -> Unit = { StatusCard(status, it, onPage) }
    val pad = LocalBarPadding.current; val rail = LocalRailPadding.current
    if (heroBeside) Row(modifier.fillMaxSize()) {
        Column(Modifier.weight(0.5f).fillMaxHeight().background(pal.hero).padding(start = rail).verticalScroll(rememberScrollState()).padding(bottom = 14.dp + if (rail > 0.dp) 0.dp else pad)) {
            HeroWithCard(pal.hero, content = top, card = card)
        }
        LazyColumn(Modifier.weight(0.5f), state, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp + pad), content = tiles)
    } else LazyColumn(modifier.fillMaxSize(), state, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp + pad)) {
        item(key = "pole") { Box(Modifier.fullBleed(16.dp)) { HeroWithCard(pal.bg, content = top, card = card) } }
        tiles()
    }
}

private fun planTiles(s: AppState, today: LocalDate): List<Tile> {
    val active = s.meds.count { it.isActive(today) }
    val low = s.lowStock(today).size; val old = s.expiryAlerts(today).size
    val alert = listOfNotNull("zapas".takeIf { low > 0 }, "termin".takeIf { old > 0 }).joinToString(" i ").let { if (it.isEmpty()) "" else "sprawdź $it (${low + old})" }
    val next = s.events.filter { it.date >= today }.minByOrNull { it.date }
    val c = s.settings
    return listOfNotNull(
        Tile("Meds", Ph.Pill, "Leki", if (active == 0) "brak aktywnych" else "$active ${plN(active, "aktywny", "aktywne", "aktywnych")}", alert),
        Tile("Slots", Ph.Clock, "Pory dnia", s.slots.size.let { "$it ${plN(it, "pora", "pory", "pór")}" }),
        Tile("Events", Ph.Stethoscope, "Kontrole", next?.let { when (val n = daysBetween(today, it.date)) { 0 -> "najbliższa dziś"; 1 -> "najbliższa jutro"; else -> "najbliższa za $n dni" } } ?: "brak terminów"),
        Tile("Modules", Ph.Table, "Moduły", listOfNotNull("ciśnienie".takeIf { c.bpOn }, "badania".takeIf { c.labsOn }, "cykl".takeIf { c.cyklOn }).joinToString(", ").ifEmpty { "tylko leki i raport" }),
        if (c.cyklOn) Tile("Cykl", Ph.CalendarBlank, "Moduł Cykl", "dziennik, wczytanie i zapis pliku") else null,
    )
}

/** Osoby jako pigułki: dotknięcie przełącza, wybrana i „+” otwierają listę osób. */
@Composable
private fun People(store: Store, profiles: List<ProfileInfo>, activeId: String, onManage: () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        profiles.forEach { p ->
            val on = p.id == activeId
            HeroChip(p.name, on, Modifier.selectable(on, role = Role.RadioButton) { if (on) onManage() else store.switchTo(p.id) }) { PersonAvatar(p.name, size = 28) }
        }
        HeroIcon(Ph.Plus, "Osoby: dodaj lub usuń", onClick = onManage)
    }
}

/** Pigułka na kobaltowym polu; wybrana ma pełne tło. [lead] = znak przed napisem. */
@Composable
internal fun HeroChip(text: String, selected: Boolean, click: Modifier, lead: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.heightIn(min = 44.dp).clip(CircleShape).background(if (selected) pal.heroInk else pal.heroInk.copy(alpha = 0.14f)).border(1.dp, pal.heroInk.copy(alpha = 0.28f), CircleShape).then(click).padding(start = if (lead == null) 15.dp else 8.dp, end = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        lead?.invoke()
        Text(text, maxLines = 1, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (selected) (if (pal.dark) pal.bg else pal.hero) else pal.heroInk))
    }
}

@Composable
private fun StatusCard(st: AppStatus, haze: HazeState, onPage: (String) -> Unit) {
    // ostrzeżenie o kopii i szare podpisy leżą na szkle, więc krycie nie schodzi poniżej bezpiecznego
    Column(Modifier.fillMaxWidth().glass(haze, RoundedCornerShape(28.dp), pal.glass.copy(alpha = 0.90f), floor = 0.84f)) {
        st.items.forEachIndexed { i, x -> if (i > 0) Divider(); StatusRow(x) { onPage(when (x.kind) { StatusKind.Reminders -> "Reminders"; StatusKind.Backup -> "Data"; StatusKind.Lock -> "Security" }) } }
    }
}

@Composable
private fun StatusRow(x: StatusItem, onClick: () -> Unit) {
    val (icon, title) = when (x.kind) { StatusKind.Reminders -> Ph.Bell to "Przypomnienia"; StatusKind.Backup -> Ph.FloppyDisk to "Kopia zapasowa"; StatusKind.Lock -> Ph.LockKey to "Blokada aplikacji" }
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!tightWidth) Box(Modifier.size(38.dp).clip(CircleShape).background(if (x.ok) pal.accentSoft else pal.warnBg), contentAlignment = Alignment.Center) { PhIcon(icon, size = 20.dp, tint = if (x.ok) pal.accent else pal.warn) }
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            Text(x.text, style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = if (x.ok) FontWeight.Normal else FontWeight.SemiBold, color = if (x.ok) glassInk2 else pal.warn))
        }
        if (x.ok) PhIcon(Ph.CaretRight, size = 16.dp)
        else Box(Modifier.heightIn(min = 38.dp).clip(CircleShape).background(pal.accent).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(x.action, maxLines = 1, style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = pal.accentInk))
        }
    }
}

@Composable
private fun TileGrid(title: String, tiles: List<Tile>, onPage: (String) -> Unit) {
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.padding(start = 4.dp).semantics { heading() }, style = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = pal.ink))
        // kafelki w rzędzie mają wysokość wyższego z nich; nieparzysty ostatni zajmuje całą szerokość
        tiles.chunked(2).forEach { r ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) { r.forEach { t -> TileCard(t, Modifier.weight(1f).fillMaxHeight()) { onPage(t.page) } } }
        }
    }
}

@Composable
private fun TileCard(t: Tile, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.heightIn(min = 104.dp).clip(shape).background(pal.surface).border(1.dp, pal.line, shape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        PhIcon(t.icon, size = 26.dp, tint = pal.accent)
        Column(Modifier.padding(top = 10.dp)) {
            Text(t.title, style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            Text(t.alert.ifEmpty { t.sub }, maxLines = 3, overflow = TextOverflow.Ellipsis, style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = if (t.alert.isEmpty()) FontWeight.Normal else FontWeight.SemiBold, color = if (t.alert.isEmpty()) pal.ink3 else pal.warn))
        }
    }
}
