package pl.asystent.leki.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.compose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.asystent.leki.BpWidget
import pl.asystent.leki.DoseActions
import pl.asystent.leki.LekiApp
import pl.asystent.leki.MainActivity
import pl.asystent.leki.Store
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.WidgetTick
import pl.asystent.leki.core.Widgets
import pl.asystent.leki.reminders.Reminders
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Odświeżanie widżetów: po każdym zapisie danych, po odhaczeniu, po zmianie rozmiaru, zegara i restarcie oraz w chwilach, w których zmienia się treść
 * ([Widgets.refreshAt]). Widok składa Glance ([compose]) w naszym procesie; nie używamy sesji Glance, które działają przez WorkManager
 * (zbędne uprawnienia i opóźnienie między dotknięciem a zmianą widżetu).
 */
object WidgetHost {
    private const val TAG = "Widgets"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private var queued: Job? = null

    /** Zleca odświeżenie wszystkich widżetów; kilka próśb naraz łączy się w jedno odświeżenie. Nie wolno czekać na wynik w wątku głównym. */
    @Synchronized
    fun refresh(context: Context): Job {
        val ctx = context.applicationContext
        queued?.let { if (it.isActive) return it }
        val j = scope.launch {
            mutex.withLock {
                synchronized(this@WidgetHost) { queued = null }     // dane czytamy dopiero teraz, więc późniejsza zmiana musi zlecić kolejne odświeżenie
                try { render(ctx) } catch (e: Exception) { Log.e(TAG, "Nie udało się odświeżyć widżetów: ${e.javaClass.simpleName}") }
            }
        }
        queued = j
        return j
    }

    private fun ids(ctx: Context, m: AppWidgetManager, c: Class<*>): IntArray = m.getAppWidgetIds(ComponentName(ctx, c)) ?: IntArray(0)

    private fun store(ctx: Context): Store? = (ctx.applicationContext as? LekiApp)?.store

    private suspend fun render(ctx: Context) {
        val m: AppWidgetManager = AppWidgetManager.getInstance(ctx) ?: return
        val doses = ids(ctx, m, DosesWidgetReceiver::class.java); val bp = ids(ctx, m, BpWidget::class.java)
        if (doses.isEmpty() && bp.isEmpty()) { cancelAlarm(ctx); return }
        val store = store(ctx); val prefs = WidgetPrefs(ctx)
        val people = if (store == null || store.readOnly) emptyList() else store.allStates()
        val active = store?.activeId?.value
        val colors = WidgetColors.of(ctx, store?.state?.value?.settings)
        val now = LocalDateTime.now()
        var next = Widgets.DAY
        for (id in doses) guarded(id) {
            val conf = prefs.config(id)
            val person = person(id, conf, people.map { it.first.id }, active, prefs)?.let { pid -> people.first { it.first.id == pid } }
            val w = when {
                people.isEmpty() -> Widgets.locked
                person == null -> Widgets.noPerson
                else -> Widgets.doses(person.second, now, conf.options, prefs.ticks(person.first.id, now.toLocalDate()), person.first.name)
            }
            next = minOf(next, w.refreshAt)
            val i = if (person != null) intents(ctx, id, person.first.id, now.toLocalDate()) else WidgetIntents(if (people.isEmpty()) openApp(ctx, null) else setup(ctx, id), { Intent() }, { Intent() })
            put(ctx, m, id) { DosesContent(w, colors, i) }
        }
        for (id in bp) guarded(id) {
            val conf = prefs.config(id)
            val pid = person(id, conf, people.map { it.first.id }, active, prefs)
            val s: AppState? = people.firstOrNull { it.first.id == pid }?.second
            val w = if (people.isNotEmpty() && s == null) Widgets.bp(null, now.toLocalDate(), false).copy(sub = "Dotknij, żeby wybrać osobę") else Widgets.bp(s, now.toLocalDate(), conf.value)
            val add = openApp(ctx, pid).setAction(MainActivity.ACTION_ADD_BP)
            // całe pole dodaje pomiar, tak jak od początku istnienia tego widżetu
            val open = if (people.isNotEmpty() && s == null) setup(ctx, id) else if (w.canAdd) add else openApp(ctx, pid)
            put(ctx, m, id) { BpContent(w, colors, open, add) }
        }
        schedule(ctx, now, next)
    }

    /** Osoba widżetu albo null, gdy jej już nie ma (zapamiętane na stałe, patrz [WidgetPrefs.markGone]). */
    private fun person(id: Int, c: WidgetConfig, people: List<String>, active: String?, prefs: WidgetPrefs): String? {
        if (people.isEmpty()) return null
        val pid = c.pid ?: return active
        if (c.gone) return null
        if (pid !in people) { prefs.markGone(id); return null }
        return pid
    }

    /** Awaria jednego widżetu (np. usuniętego w tej chwili) nie zatrzymuje pozostałych. */
    private inline fun guarded(id: Int, f: () -> Unit) {
        try { f() } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.e(TAG, "Widżet $id: ${e.javaClass.simpleName}") }
    }

    private suspend fun put(ctx: Context, m: AppWidgetManager, id: Int, content: @Composable () -> Unit) {
        val gid = GlanceAppWidgetManager(ctx).getGlanceIdBy(id)
        // kompozycja w wątku głównym jak w samej bibliotece (stan Compose jest wspólny z ekranem aplikacji)
        val rv = withTimeoutOrNull(5_000) { withContext(Dispatchers.Main) { OneWidget(content).compose(ctx, gid, m.getAppWidgetOptions(id)) } }
        if (rv != null) m.updateAppWidget(id, rv) else Log.e(TAG, "Widżet $id: przekroczony czas")
    }

    // ---------- dotknięcia ----------

    private fun openApp(ctx: Context, pid: String?): Intent = Intent(ctx, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_MEDS).putExtra(MainActivity.EXTRA_PID, pid)
        .setData(Uri.parse("leki://widget/open/${pid.orEmpty()}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    private fun setup(ctx: Context, id: Int): Intent = Intent(ctx, WidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        .setData(Uri.parse("leki://widget/setup/$id")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Adres zawiera dzień i porę, więc każdy przycisk ma własny, niezmienny komunikat: stary przycisk nigdy nie odhaczy innej pory. */
    private fun intents(ctx: Context, id: Int, pid: String, day: LocalDate): WidgetIntents {
        fun act(action: String, slot: String) = Intent(ctx, WidgetActionReceiver::class.java).setAction(action).setData(Uri.Builder().scheme("leki").authority("widget").appendPath(action).appendPath("$id").appendPath(pid).appendPath("$day").appendPath(slot).build())
            .putExtra("id", id).putExtra("pid", pid).putExtra("date", day.toString()).putExtra("slot", slot)
        return WidgetIntents(openApp(ctx, pid), { act(WidgetActionReceiver.TAKE, it) }, { act(WidgetActionReceiver.UNDO, it) })
    }

    @Volatile private var lastTake = -10_000L

    /** Wykonuje dotknięcie przycisku i czeka, aż widżet pokaże wynik. */
    internal suspend fun act(ctx: Context, i: Intent) {
        if (i.action == WidgetActionReceiver.TAKE || i.action == WidgetActionReceiver.UNDO) withContext(Dispatchers.IO) {
            val store = store(ctx) ?: return@withContext
            val id = i.getIntExtra("id", 0); val pid = i.getStringExtra("pid") ?: return@withContext; val slot = i.getStringExtra("slot") ?: return@withContext
            val date = runCatching { LocalDate.parse(i.getStringExtra("date")) }.getOrNull() ?: return@withContext
            val prefs = WidgetPrefs(ctx); val conf = prefs.config(id)
            // widżet sprzed północy albo z ustawieniami zmienionymi w międzyczasie: tylko odświeżamy
            if (date != LocalDate.now() || !conf.options.tick || conf.gone || (conf.pid ?: store.activeId.value) != pid) return@withContext
            if (i.action == WidgetActionReceiver.TAKE) {
                // po odhaczeniu w tym samym miejscu może pojawić się „Wzięte” kolejnej pory: podwójne dotknięcie nie może odhaczyć dwóch
                val t = SystemClock.elapsedRealtime()
                if (t - lastTake in 0..1500) return@withContext
                lastTake = t
                val keys = DoseActions.take(store, pid, date, slot)
                if (keys.isNotEmpty()) prefs.addTick(pid, WidgetTick(date, slot, keys, LocalDateTime.now()))
            } else {
                val tick = prefs.ticks(pid, date).firstOrNull { it.slotId == slot } ?: return@withContext
                DoseActions.undo(store, pid, date, tick.keys)
                prefs.removeTick(pid, slot, date)
            }
        }
        refresh(ctx).join()
    }

    /** Odbiornik systemowy ma ok. 10 s; kończymy go zawsze, także gdy coś się przeciągnie. */
    fun BroadcastReceiver.handle(block: suspend () -> Unit) {
        val pending = goAsync()
        scope.launch {
            try { withTimeoutOrNull(8_000) { block() } } catch (e: Exception) { Log.e(TAG, "Widżet: ${e.javaClass.simpleName}") } finally { pending?.finish() }
        }
    }

    // ---------- chwile odświeżania ----------

    private fun alarm(ctx: Context, create: Boolean): PendingIntent? = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, WidgetActionReceiver::class.java).setAction(WidgetActionReceiver.TIME),
        PendingIntent.FLAG_IMMUTABLE or if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE,
    )

    private fun cancelAlarm(ctx: Context) { alarm(ctx, false)?.let { ctx.getSystemService(AlarmManager::class.java).cancel(it); it.cancel() } }

    /** Alarm bez wybudzania telefonu (RTC): gdy ekran jest zgaszony, widżetu nikt nie widzi, a system dostarczy alarm zaraz po wybudzeniu. */
    private fun schedule(ctx: Context, now: LocalDateTime, minute: Int) {
        val at = now.toLocalDate().atStartOfDay().plusMinutes(minute.toLong()).plusSeconds(1).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val am = ctx.getSystemService(AlarmManager::class.java); val pi = alarm(ctx, true) ?: return
        try {
            if (Reminders.canScheduleExact(ctx)) am.setExact(AlarmManager.RTC, at, pi) else am.setWindow(AlarmManager.RTC, at, 10 * 60_000L, pi)
        } catch (e: SecurityException) { runCatching { am.setWindow(AlarmManager.RTC, at, 10 * 60_000L, pi) } }
    }
}

/** Dotknięcia przycisków i zaplanowane odświeżenie. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { with(WidgetHost) { handle { act(context, intent) } } }

    companion object {
        const val TAKE = "pl.asystent.leki.WIDGET_TAKE"
        const val UNDO = "pl.asystent.leki.WIDGET_UNDO"
        const val TIME = "pl.asystent.leki.WIDGET_TIME"
    }
}

/** Wspólna obsługa komunikatów systemu dla obu widżetów. */
abstract class LekiWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) = update(context)
    override fun onDeleted(context: Context, ids: IntArray) {
        WidgetPrefs(context).delete(ids)
        // układ zapamiętany przez Glance dla usuniętego widżetu
        ids.forEach { java.io.File(context.filesDir, "datastore/appWidgetLayout-$it").delete() }
        update(context)
    }
    private fun update(context: Context) { with(WidgetHost) { handle { refresh(context).join() } } }
}

/** Widżet „Dzisiejsze dawki”. */
class DosesWidgetReceiver : LekiWidgetProvider()
