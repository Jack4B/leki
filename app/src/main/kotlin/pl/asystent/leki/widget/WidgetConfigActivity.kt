package pl.asystent.leki.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.asystent.leki.BpWidget
import pl.asystent.leki.LekiApp
import pl.asystent.leki.LockController
import pl.asystent.leki.ProfileInfo
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Widgets
import pl.asystent.leki.ui.BodyText
import pl.asystent.leki.ui.Divider
import pl.asystent.leki.ui.LekiButton
import pl.asystent.leki.ui.LekiCard
import pl.asystent.leki.ui.LekiTheme
import pl.asystent.leki.ui.LockScreen
import pl.asystent.leki.ui.Text
import pl.asystent.leki.ui.ToggleChip
import pl.asystent.leki.ui.pal
import java.time.LocalDateTime

/** Ustawienia widżetu: przy dodawaniu i później (przytrzymanie widżetu → ustawienia). Pokazuje dane osób, więc obowiązuje tu blokada aplikacji. */
class WidgetConfigActivity : FragmentActivity() {
    private lateinit var lock: LockController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        // wyjście bez zapisu anuluje dodawanie widżetu
        setResult(RESULT_CANCELED, result)
        val provider = AppWidgetManager.getInstance(this)?.getAppWidgetInfo(id)?.provider
        if (provider == null || provider.packageName != packageName) { finish(); return }
        val isBp = provider.className == BpWidget::class.java.name
        val store = (application as LekiApp).store
        Thread { runCatching { store.bootstrap() } }.start()
        lock = LockController(this)
        val prefs = WidgetPrefs(this)
        val saved = prefs.config(id)
        setContent {
            val s by store.state.collectAsStateWithLifecycle()
            val people by store.profiles.collectAsStateWithLifecycle()
            val active by store.activeId.collectAsStateWithLifecycle()
            LekiTheme(s.settings.theme, s.settings.dynamicColor) {
                Box(Modifier.fillMaxSize().background(pal.bg)) {
                    if (!lock.locked) WidgetConfigScreen(isBp, people, active, saved, { store.profileState(it) }) { c ->
                        prefs.save(id, c)
                        setResult(RESULT_OK, result)
                        WidgetHost.refresh(this@WidgetConfigActivity)
                        finish()
                    } else LockScreen(lock)
                }
            }
        }
    }

    override fun onStart() { super.onStart(); if (::lock.isInitialized) lock.onStart() }
    override fun onStop() { super.onStop(); if (::lock.isInitialized) lock.onStop() }
}

@Composable
fun WidgetConfigScreen(isBp: Boolean, people: List<ProfileInfo>, active: String, saved: WidgetConfig, stateOf: (String) -> AppState?, now: LocalDateTime = LocalDateTime.now(), preview: Boolean = true, onSave: (WidgetConfig) -> Unit) {
    val isNew = saved.pid == null
    var pick by rememberSaveable { mutableStateOf(saved.pid?.takeIf { !saved.gone } ?: active) }
    val pid = pick.takeIf { p -> people.any { it.id == p } } ?: active
    var names by rememberSaveable { mutableStateOf(saved.options.names) }
    var person by rememberSaveable { mutableStateOf(saved.options.person) }
    var tick by rememberSaveable { mutableStateOf(saved.options.tick) }
    var value by rememberSaveable { mutableStateOf(saved.value) }
    val conf = WidgetConfig(pid, false, saved.options.copy(names = names, person = person, tick = tick), value)
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).widthIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (isBp) "Widżet: ciśnienie" else "Widżet: dawki", Modifier.padding(horizontal = 4.dp).semantics { heading() }, style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = pal.ink))
            if (preview) Preview(isBp, stateOf(pid), conf, people.firstOrNull { it.id == pid }?.name.orEmpty(), now)
            if (people.size > 1) {
                Label(if (isBp) "Czyje pomiary" else "Czyje dawki")
                FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    people.forEach { p -> ToggleChip(p.name, p.id == pid, Role.RadioButton) { pick = p.id } }
                }
            }
            LekiCard {
                if (isBp) Option("Pokaż wynik i wykres", "Ostatni pomiar i linia poprzednich. Widzi je każdy, kto patrzy na ekran.", value) { value = it }
                else {
                    Option("Nazwy leków", "Widzi je każdy, kto patrzy na ekran.", names) { names = it }
                    if (people.size > 1) { Divider(); Option("Imię osoby", "Przydatne, gdy masz dwa widżety.", person) { person = it } }
                    Divider()
                    Option("Odhaczanie bez otwierania", "Działa też przy włączonej blokadzie aplikacji.", tick) { tick = it }
                }
            }
            BodyText(
                if (isBp) "Dotknięcie plusa od razu otwiera dodawanie pomiaru."
                else "Przycisk „Wzięte” pojawia się godzinę przed porą. Dawki odhaczone z widżetu można na nim cofnąć.",
                Modifier.padding(horizontal = 4.dp),
            )
        }
        LekiButton(if (isNew) "Dodaj widżet" else "Zapisz", { onSave(conf) }, Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), primary = true)
    }
}

@Composable
private fun Label(t: String) = Text(t, Modifier.padding(horizontal = 4.dp), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))

@Composable
private fun Option(title: String, detail: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).toggleable(on, role = Role.Switch, onValueChange = set).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
            Text(detail, style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = pal.ink2))
        }
        Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, checkedThumbColor = pal.accentInk, uncheckedTrackColor = pal.surface, uncheckedThumbColor = pal.ink3, uncheckedBorderColor = pal.ctlLine))
    }
}

/** Podgląd to ten sam widok, który trafi na ekran główny; dotknięcia w nim nic nie robią. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@Composable
private fun Preview(isBp: Boolean, s: AppState?, conf: WidgetConfig, who: String, now: LocalDateTime) {
    val ctx = LocalContext.current
    val glance = remember { GlanceRemoteViews() }
    val h: Dp = if (isBp) 76.dp else 176.dp
    BoxWithConstraints(Modifier.fillMaxWidth().height(h).clearAndSetSemantics { contentDescription = "Podgląd widżetu" }) {
        val size = DpSize(maxWidth, h)
        var rv by remember { mutableStateOf<android.widget.RemoteViews?>(null) }
        LaunchedEffect(isBp, s, conf, who, size) {
            val colors = WidgetColors.of(ctx, s?.settings)
            rv = glance.compose(ctx, size) {
                if (isBp) BpContent(Widgets.bp(s, now.toLocalDate(), conf.value), colors, Intent(), Intent())
                else DosesContent(if (s == null) Widgets.locked else Widgets.doses(s, now, conf.options, who = who), colors, WidgetIntents(Intent(), { Intent() }, { Intent() }))
            }.remoteViews
        }
        AndroidView({ FrameLayout(it) }, Modifier.fillMaxSize()) { host ->
            val r = rv ?: return@AndroidView
            host.removeAllViews(); host.addView(r.apply(host.context, host))
        }
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
        })
    }
}
