package pl.asystent.leki.widget

import android.content.Context
import pl.asystent.leki.core.WidgetOptions
import pl.asystent.leki.core.WidgetTick
import java.time.LocalDate
import java.time.LocalDateTime

/** Ustawienia jednego widżetu. [pid] null: widżet dodany bez ekranu ustawień (np. ze starszej wersji), pokazuje osobę wybraną w aplikacji. */
data class WidgetConfig(val pid: String? = null, val gone: Boolean = false, val options: WidgetOptions = WidgetOptions(), val value: Boolean = false)

/**
 * Pamięć widżetów na tym telefonie (nie wchodzi do kopii zapasowej). Są tu tylko identyfikatory osób, pór i dawek, bez nazw leków i wyników,
 * bo ten plik nie jest szyfrowany razem z danymi.
 */
class WidgetPrefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun config(id: Int) = WidgetConfig(
        p.getString("$id.pid", null), p.getBoolean("$id.gone", false),
        WidgetOptions(p.getBoolean("$id.names", false), p.getBoolean("$id.person", false), p.getBoolean("$id.tick", true)), p.getBoolean("$id.value", false),
    )

    fun save(id: Int, c: WidgetConfig) {
        p.edit().putString("$id.pid", c.pid).putBoolean("$id.gone", c.gone).putBoolean("$id.names", c.options.names).putBoolean("$id.person", c.options.person)
            .putBoolean("$id.tick", c.options.tick).putBoolean("$id.value", c.value).commit()
    }

    /** Osoba usunięta z aplikacji: zapamiętujemy to, bo nowa osoba może dostać ten sam identyfikator i widżet pokazałby cudze dawki. */
    fun markGone(id: Int) { if (!p.getBoolean("$id.gone", false)) p.edit().putBoolean("$id.gone", true).commit() }

    fun delete(ids: IntArray) {
        val e = p.edit()
        ids.forEach { id -> listOf("pid", "gone", "names", "person", "tick", "value").forEach { e.remove("$id.$it") } }
        e.apply()
    }

    /** Dzisiejsze odhaczenia zrobione z widżetu (do „Cofnij”). */
    @Synchronized
    fun ticks(pid: String, today: LocalDate): List<WidgetTick> = p.getString("ticks.$pid", "").orEmpty().lines().mapNotNull { l ->
        val f = l.split('\t')
        if (f.size != 3) null else runCatching { LocalDateTime.parse(f[0]) }.getOrNull()?.let { at -> WidgetTick(at.toLocalDate(), f[1], f[2].split(';').filter { it.isNotEmpty() }, at) }
    }.filter { it.date == today }

    @Synchronized
    fun addTick(pid: String, t: WidgetTick) = write(pid, ticks(pid, t.date).filter { it.slotId != t.slotId } + t)

    @Synchronized
    fun removeTick(pid: String, slotId: String, today: LocalDate) = write(pid, ticks(pid, today).filter { it.slotId != slotId })

    private fun write(pid: String, l: List<WidgetTick>) {
        p.edit().putString("ticks.$pid", l.joinToString("\n") { it.at.toString() + "\t" + it.slotId + "\t" + it.keys.joinToString(";") }).commit()
    }
}
