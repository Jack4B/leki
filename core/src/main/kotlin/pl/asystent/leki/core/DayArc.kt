package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime

/**
 * „Łuk dnia” na ekranie Leki (etap 2b, wariant A z `docs/plan-wyglad.md`): pory leków jako punkty na łuku od rana do północy, słońce w miejscu
 * bieżącej godziny, liczba wziętych dawek i jedno zdanie o tym, co jest teraz najważniejsze. Sama logika; rysunek jest w `ui/DayHero.kt`.
 */
enum class ArcState {
    /** Wszystkie dawki pory odhaczone. */ Done,
    /** Pora zamknięta, ale przynajmniej jedna dawka pominięta świadomie. */ Skipped,
    /** Dziś: minęło więcej niż [Settings.lateMin] minut od pory, a coś zostało. */ Late,
    /** Dziś: najbliższa pora z otwartą dawką (nie spóźniona). */ Next,
    /** Pora jeszcze przed nami. */ Open,
    /** Miniony dzień: dawka bez odhaczenia. */ Missed,
}

/** [pos]: miejsce na łuku od 0 (lewy koniec) do 1 (prawy koniec). */
data class ArcNode(val slotId: String, val name: String, val time: LocalTime, val pos: Double, val state: ArcState, val open: Int, val total: Int)

data class DayArc(
    val nodes: List<ArcNode>,
    /** Miejsce bieżącej godziny; null, gdy to nie dzisiaj. */
    val now: Double?,
    /** Do którego miejsca łuk jest wypełniony: dziś do teraz, miniony dzień cały, przyszły wcale. */
    val fill: Double,
    val taken: Int,
    val total: Int,
    /** Najważniejsze zdanie pod liczbą dawek. */
    val status: String,
    /** Zdanie wymaga uwagi (spóźnienie albo dawki bez odhaczenia). */
    val warn: Boolean,
) {
    /** Opis dla czytnika ekranu. */
    val description: String get() = if (nodes.isEmpty()) "Brak dawek w planie" else nodes.joinToString("; ") { n ->
        n.time.hhmm() + " " + n.name + ": " + when (n.state) {
            ArcState.Done -> "komplet"
            ArcState.Skipped -> "pominięte"
            ArcState.Late -> "spóźnione, zostało ${n.open}"
            ArcState.Next -> "następna pora, do wzięcia ${n.open}"
            ArcState.Open -> "do wzięcia ${n.open}"
            ArcState.Missed -> "bez odhaczenia ${n.open}"
        }
    }

    companion object {
        /** Łuk zaczyna się o 6:00 albo o najwcześniejszej porze, gdy jest wcześniej, i kończy o północy. */
        const val START_MIN = 6 * 60
        const val END_MIN = 24 * 60
        /** Najmniejszy odstęp punktów, żeby pory co kilkanaście minut się nie nakładały. */
        const val MIN_GAP = 0.075
        private const val EDGE = 0.03

        /** Rozsuwa rosnące położenia do odstępu [MIN_GAP] (mniejszego, gdy pór jest bardzo dużo), bez wychodzenia poza łuk i zmiany kolejności. */
        fun spread(raw: List<Double>): List<Double> {
            if (raw.isEmpty()) return raw
            val gap = if (raw.size > 1) minOf(MIN_GAP, (1 - 2 * EDGE) / (raw.size - 1)) else 0.0
            val p = raw.map { it.coerceIn(EDGE, 1 - EDGE) }.toDoubleArray()
            for (i in 1 until p.size) p[i] = maxOf(p[i], p[i - 1] + gap)
            if (p.last() > 1 - EDGE) {
                p[p.size - 1] = 1 - EDGE
                for (i in p.size - 2 downTo 0) p[i] = minOf(p[i], p[i + 1] - gap)
            }
            return p.map { it.coerceIn(0.0, 1.0) }
        }
    }
}

/** Czas trwania słowami: „45 min”, „1 godz. 50 min”, „2 godz.”. */
fun durationText(minutes: Int): String {
    val h = minutes / 60; val m = minutes % 60
    return when { h == 0 -> "$m min"; m == 0 -> "$h godz."; else -> "$h godz. $m min" }
}

fun AppState.dayArc(d: LocalDate, today: LocalDate, nowMinutes: Int): DayArc {
    val st = dayStats(d)
    val rec = day(d)
    val slots = sortedSlots().filter { sl -> st.items.any { it.slot.id == sl.id } }
    val start = minOf(DayArc.START_MIN, slots.minOfOrNull { it.time.minutes } ?: DayArc.START_MIN)
    fun pos(min: Int) = (min - start).toDouble() / (DayArc.END_MIN - start)
    val places = DayArc.spread(slots.map { pos(it.time.minutes) })
    var nextFound = false
    val nodes = slots.mapIndexed { i, sl ->
        val items = st.items.filter { it.slot.id == sl.id }
        val open = items.count { it.key !in rec.taken && it.key !in rec.skipped }
        val state = when {
            open == 0 -> if (items.all { it.key in rec.taken }) ArcState.Done else ArcState.Skipped
            d < today -> ArcState.Missed
            d > today -> ArcState.Open
            settings.lateMin > 0 && nowMinutes > sl.time.minutes + settings.lateMin -> ArcState.Late
            !nextFound -> { nextFound = true; ArcState.Next }
            else -> ArcState.Open
        }
        ArcNode(sl.id, sl.name, sl.time, places[i], state, open, items.size)
    }
    val open = nodes.sumOf { it.open }
    val late = nodes.firstOrNull { it.state == ArcState.Late }
    val next = nodes.firstOrNull { it.state == ArcState.Next }
    val status = when {
        nodes.isEmpty() -> "Brak dawek w planie"
        d > today -> "Zaplanowane dawki: ${st.tot}"
        late != null -> "Spóźnienie: ${late.name}, ${durationText(nowMinutes - late.time.minutes)}"
        next != null -> (next.time.minutes - nowMinutes).let { if (it > 0) "${next.name} za ${durationText(it)}" else "Teraz: ${next.name}" }
        open > 0 -> "Bez odhaczenia: $open"
        st.skipped > 0 -> "Wszystko odnotowane, pominięte: ${st.skipped}"
        else -> "Wszystkie dawki wzięte"
    }
    return DayArc(
        nodes, now = if (d == today) pos(nowMinutes).coerceIn(0.0, 1.0) else null,
        fill = if (d == today) pos(nowMinutes).coerceIn(0.0, 1.0) else if (d < today) 1.0 else 0.0,
        taken = st.n, total = st.tot, status = status, warn = late != null || (d < today && open > 0),
    )
}
