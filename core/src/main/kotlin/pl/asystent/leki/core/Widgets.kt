package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Treść widżetów ekranu głównego (etap 4, wariant A „Łuk dnia” z `docs/plan-wyglad.md`). Sama logika i teksty; rysunek jest w `app` (`widget/`).
 *
 * System nie odświeża widżetu co minutę, więc teksty nie zawierają odliczania („za 35 min”), które po chwili byłoby nieprawdą: treść zmienia się tylko
 * w chwilach podanych przez [DosesWidget.refreshAt]. Nazwy leków, imię i wynik ciśnienia są na widżecie tylko na wyraźne życzenie, bo ekran główny widzą też inni.
 */
data class WidgetOptions(val names: Boolean = false, val person: Boolean = false, val tick: Boolean = true)

/** Odhaczenie zrobione z widżetu: „Cofnij” zdejmuje tylko te dawki, więc nie zaciera godzin wpisanych ręcznie w aplikacji. */
data class WidgetTick(val date: LocalDate, val slotId: String, val keys: List<String>, val at: LocalDateTime)

enum class WidgetMood {
    /** Jest pora do pokazania (teraz, niedługo albo następna). */ Slot,
    /** Pora minęła ponad próg spóźnienia. */ Late,
    /** Wszystkie dzisiejsze dawki odnotowane. */ Done,
    /** W planie na dziś nie ma dawek. */ Empty,
    /** Danych nie można teraz odczytać (szyfrowanie, uszkodzony plik). */ Locked,
    /** Osoby wybranej dla widżetu nie ma już w aplikacji. */ NoPerson,
}

enum class WidgetAction { None, Take, Undo }

/** Wiersz dużego widżetu. [now]: pora, którą pokazuje nagłówek. */
data class WidgetRow(val slotId: String, val time: String, val name: String, val detail: String, val state: ArcState, val now: Boolean, val action: WidgetAction)

data class DosesWidget(
    val mood: WidgetMood,
    /** Tytuł: „Południe, 13:00”, „Południe czeka”, „Na dziś wszystko”. */
    val title: String,
    /** Pod tytułem w średnim widżecie: „teraz, 1 lek”. */
    val sub: String,
    /** Pod tytułem w pasku: „1 lek, dziś 1 z 4 pór”. */
    val subBar: String = sub,
    /** Pod tytułem w dużym widżecie: „teraz, dziś 1 z 4 pór”. */
    val subBig: String = sub,
    /** Mały widżet: duża godzina i wiersz pod nią. */
    val small: String = title,
    val subSmall: String = sub,
    val arc: DayArc? = null,
    val rows: List<WidgetRow> = emptyList(),
    /** Pora wyróżniona na łuku (tylko gdy można ją już odhaczyć). */
    val focusId: String? = null,
    /** Pora do odhaczenia dużym przyciskiem. */
    val takeSlot: String? = null,
    val takeName: String = "",
    /** Świeże odhaczenie z widżetu, które można cofnąć przyciskiem. */
    val undoSlot: String? = null,
    val undoName: String = "",
    /** Minuta dnia, w której treść się zmieni (1440 = północ). */
    val refreshAt: Int = Widgets.DAY,
)

/** Widżet ciśnienia. [value] i linie są puste, dopóki ktoś nie włączy „Pokaż wynik i wykres”. */
data class BpWidgetText(val title: String, val sub: String, val value: String? = null, val sys: List<Double> = emptyList(), val dia: List<Double> = emptyList(), val canAdd: Boolean = true)

object Widgets {
    const val DAY = 24 * 60
    /** Od ilu minut przed porą można ją odhaczyć z widżetu (wcześniej przycisku nie ma, żeby nie odhaczyć przypadkiem wieczornych leków rano). */
    const val LEAD_MIN = 60
    /** Jak długo średni i mały widżet proponują „Cofnij”. */
    const val UNDO_MIN = 15L
    /** Co tyle minut przesuwa się wypełnienie łuku. */
    const val ARC_STEP = 30
    const val SPARK = 12

    fun meds(n: Int): String = "$n " + plN(n, "lek", "leki", "leków")
    private fun slotsOf(done: Int, all: Int): String = "$done z $all " + if (all == 1) "pory" else "pór"

    /** Pora, o której mówi widżet: ostatnia miniona z otwartą dawką (to ona jest „teraz”), a gdy takiej nie ma, najbliższa przyszła. */
    fun focus(nodes: List<ArcNode>, now: Int): ArcNode? {
        val open = nodes.filter { it.open > 0 }
        return open.lastOrNull { it.time.minutes <= now } ?: open.firstOrNull()
    }

    fun canTake(n: ArcNode, now: Int): Boolean = n.open > 0 && n.time.minutes - LEAD_MIN <= now

    val locked = DosesWidget(WidgetMood.Locked, "Otwórz aplikację", "żeby odblokować dane")
    val noPerson = DosesWidget(WidgetMood.NoPerson, "Wybierz osobę", "dotknij, żeby ustawić widżet")

    fun doses(s: AppState, at: LocalDateTime, opt: WidgetOptions = WidgetOptions(), ticks: List<WidgetTick> = emptyList(), who: String = ""): DosesWidget {
        val today = at.toLocalDate(); val now = at.hour * 60 + at.minute
        val arc = s.dayArc(today, today, now)
        val prefix = if (opt.person && who.isNotBlank()) who.trim() + ": " else ""
        if (arc.nodes.isEmpty()) {
            val next = (1L..14L).map { today.plusDays(it) }.firstOrNull { s.scheduleFor(it).isNotEmpty() }
            val sub = if (next == null) "brak dawek w planie" else {
                val t = s.dayArc(next, today, now).nodes.first().time.hhmm()
                "następna dawka " + (if (next == today.plusDays(1)) "jutro" else shortDate(next)) + " o " + t
            }
            return DosesWidget(WidgetMood.Empty, "Dziś bez leków", prefix + sub)
        }
        val rec = s.day(today)
        // tylko dawki, które nadal są odhaczone (mogły zostać cofnięte w aplikacji)
        val live = ticks.filter { t -> t.date == today && t.keys.isNotEmpty() && t.keys.all { it in rec.taken } && arc.nodes.any { it.slotId == t.slotId } }
        val done = arc.nodes.count { it.open == 0 }
        val f = focus(arc.nodes, now)
        val take = f?.takeIf { opt.tick && canTake(it, now) }
        val fresh = live.maxByOrNull { it.at }?.takeIf { opt.tick && !it.at.isAfter(at) && it.at.plusMinutes(UNDO_MIN).isAfter(at) }
        fun details(slotId: String, openOnly: Boolean): String {
            val items = if (openOnly) s.openDoses(today, slotId) else s.scheduleFor(today).filter { it.slot.id == slotId }
            return if (opt.names) items.joinToString(", ") { it.med.name + " " + num(it.dose) + " " + it.med.unit } else meds(items.map { it.med.id }.distinct().size)
        }
        val rows = arc.nodes.map { n ->
            val state = when (n.state) {
                ArcState.Done -> "wzięte"; ArcState.Skipped -> "pominięte"; ArcState.Late -> "spóźnione"
                else -> if (n.slotId == f?.slotId && n.time.minutes <= now) "teraz" else ""
            }
            val action = when {
                !opt.tick -> WidgetAction.None
                canTake(n, now) -> WidgetAction.Take
                n.open == 0 && live.any { it.slotId == n.slotId } -> WidgetAction.Undo
                else -> WidgetAction.None
            }
            WidgetRow(n.slotId, n.time.hhmm(), n.name, listOf(details(n.slotId, n.open > 0), state).filter { it.isNotEmpty() }.joinToString(", "), n.state, n.slotId == f?.slotId && canTake(n, now), action)
        }
        val today1 = "dziś " + slotsOf(done, arc.nodes.size)
        val base = if (f == null) {
            val skipped = s.dayStats(today).skipped
            val sub = if (skipped == 0) slotsOf(done, arc.nodes.size) + " wzięte" else "odnotowane, pominięte dawki: $skipped"
            DosesWidget(WidgetMood.Done, "Na dziś wszystko", prefix + sub)
        } else {
            val what = details(f.slotId, true)
            val time = f.time.hhmm()
            val late = f.state == ArcState.Late
            val whenText = when { late -> "spóźnione"; f.time.minutes <= now -> "teraz"; canTake(f, now) -> "niedługo"; else -> "następna pora" }
            DosesWidget(
                if (late) WidgetMood.Late else WidgetMood.Slot,
                title = if (late) "${f.name} czeka" else "${f.name}, $time",
                sub = prefix + if (late) "od $time, spóźnione, $what" else "$whenText, $what",
                subBar = prefix + if (late) "od $time, $what" else "$what, $today1",
                subBig = prefix + if (late) "od $time, $today1" else "$whenText, $today1",
                small = time, subSmall = prefix + if (late) "${f.name}, spóźnione" else "${f.name}, $what",
                focusId = f.slotId.takeIf { canTake(f, now) }, takeSlot = take?.slotId, takeName = take?.name.orEmpty(),
            )
        }
        return base.copy(
            arc = arc, rows = rows, undoSlot = fresh?.slotId, undoName = fresh?.let { t -> arc.nodes.first { it.slotId == t.slotId }.name }.orEmpty(),
            refreshAt = refreshAt(arc.nodes, s.settings.lateMin, now, fresh?.at?.plusMinutes(UNDO_MIN)?.takeIf { it.toLocalDate() == today }?.let { it.hour * 60 + it.minute + 1 }),
        )
    }

    /** Najbliższa chwila, w której treść może się zmienić: przycisk godzinę przed porą, pora, koniec tolerancji, koniec „Cofnij”, krok łuku albo północ. */
    fun refreshAt(nodes: List<ArcNode>, lateMin: Int, now: Int, undoUntil: Int? = null): Int {
        val open = nodes.filter { it.open > 0 }.map { it.time.minutes }
        val c = open.flatMap { listOf(it - LEAD_MIN, it, if (lateMin > 0) it + lateMin + 1 else it) } + listOfNotNull(undoUntil, (now / ARC_STEP + 1) * ARC_STEP)
        return c.filter { it > now }.minOrNull()?.coerceAtMost(DAY) ?: DAY
    }

    fun bp(s: AppState?, today: LocalDate, show: Boolean): BpWidgetText {
        if (s == null) return BpWidgetText("Ciśnienie", "Otwórz aplikację, żeby odblokować dane", canAdd = false)
        if (!s.settings.bpOn) return BpWidgetText("Ciśnienie", "Moduł ukryty w Ustawieniach", canAdd = false)
        val all = s.bp.sortedWith(compareBy({ it.date }, { it.time }))
        val last = all.lastOrNull() ?: return BpWidgetText("Ciśnienie", "Brak pomiarów")
        val day = when (last.date) { today -> "dziś"; today.minusDays(1) -> "wczoraj"; else -> plDate(last.date) }
        val whenText = "$day ${last.time.hhmm()}"
        if (!show) return BpWidgetText("Ciśnienie", "Ostatni pomiar $whenText")
        val part = all.takeLast(SPARK)
        return BpWidgetText("Ciśnienie", whenText, "${last.sys}/${last.dia}", part.map { it.sys.toDouble() }, part.map { it.dia.toDouble() })
    }

    /** Położenia punktów linii w polu 0..1 (y rośnie w dół); wspólna skala obu linii, żeby drobne wahania nie wyglądały jak skoki (co najmniej [minSpan] mmHg). */
    fun spark(values: List<Double>, all: List<Double>, minSpan: Double = 30.0): List<Pair<Float, Float>> {
        if (values.isEmpty() || all.isEmpty()) return emptyList()
        val mid = (all.min() + all.max()) / 2
        val half = maxOf(all.max() - all.min(), minSpan) / 2
        return values.mapIndexed { i, v -> (if (values.size == 1) 1f else i.toFloat() / (values.size - 1)) to ((mid + half - v) / (2 * half)).toFloat() }
    }
}
