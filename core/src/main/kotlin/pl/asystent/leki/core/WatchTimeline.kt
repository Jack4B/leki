package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Przedział czasu na wykresie szczegółowym: najniższy, średni i najwyższy odczyt z [minutes] minut od [start]. */
data class TimeBucket(val start: LocalDateTime, val minutes: Int, val min: Int, val avg: Double, val max: Int, val n: Int)

/** Zdarzenie z dziennika nałożone na wykres doby: pomiar ciśnienia albo przyjęta dawka leku. */
data class TimelineEvent(val at: LocalDateTime, val kind: Kind, val label: String) {
    enum class Kind { Bp, Dose }
}

/** Statystyki odczytów tętna z okresu (doba lub kilka dni). */
data class TimelineStats(
    val n: Int,
    val min: Int, val avg: Int, val max: Int,
    /** Średnia z godzin 0:00–5:59 i z 6:00–23:59 (null bez odczytów w tej części doby). */
    val nightAvg: Int?, val dayAvg: Int?,
    /** Najniższa średnia z kolejnych 30 minut (z co najmniej 3 odczytów) i jej początek: przybliżenie tętna w czasie snu lub spoczynku. */
    val lowest30: Int?, val lowest30At: LocalDateTime?,
    /** Udział odczytów powyżej 100/min i poniżej 50/min (0–100%). */
    val above100Pct: Int, val below50Pct: Int,
)

/**
 * Szczegóły tętna z odczytów z Health Connect (odczytywanych na żywo, nie zapisywanych): przedziały do wykresu z przybliżaniem, statystyki doby,
 * tętno w chwili pomiaru ciśnienia i zdarzenia z dziennika (pomiary, dawki leków). Tylko opis liczb.
 */
object WatchTimeline {
    /** Po ilu minutach bez nowego odczytu tętna w Health Connect pokazujemy wskazówkę o opóźnionej synchronizacji zegarka. */
    const val STALE_MIN = 45L
    /** Z ilu ostatnich dni szukamy najnowszego odczytu tętna w Health Connect. */
    const val LATEST_DAYS = 3

    /** Godzina odczytu, a gdy to inny dzień niż [now], także data („07.12 22:10”). */
    fun stamp(t: LocalDateTime, now: LocalDateTime): String =
        if (t.toLocalDate() == now.toLocalDate()) "%02d:%02d".format(t.hour, t.minute) else "%02d.%02d %02d:%02d".format(t.dayOfMonth, t.monthValue, t.hour, t.minute)

    /**
     * Wskazówka o świeżości danych w Health Connect: null, gdy najnowszy odczyt tętna [last] ma mniej niż [STALE_MIN] minut. Aplikacje zegarków
     * przekazują odczyty do Health Connect partiami i z opóźnieniem (zwykle przy synchronizacji w swojej aplikacji), a ta aplikacja nie może tej
     * synchronizacji wymusić, więc mówi, skąd biorą się brakujące ostatnie odczyty. [app] to nazwa aplikacji zegarka, jeśli jest znana.
     */
    fun freshness(last: LocalDateTime?, now: LocalDateTime, app: String? = null): String? {
        if (last == null) return "W Health Connect nie ma odczytów tętna z ostatnich $LATEST_DAYS dni. Sprawdź w aplikacji zegarka, czy przekazuje dane " +
            "do Health Connect, a w Health Connect, czy ta aplikacja ma zgodę na zapis tętna."
        val min = ChronoUnit.MINUTES.between(last, now)
        if (min < STALE_MIN) return null
        val ago = when {
            min < 120 -> "$min min temu"
            min < 48 * 60 -> "${min / 60} godz. temu"
            else -> "${min / 1440} dni temu"
        }
        return "Najnowszy odczyt tętna w Health Connect jest z ${stamp(last, now)} ($ago). Zegarek przekazuje dane do Health Connect z opóźnieniem, " +
            "zwykle przy synchronizacji w swojej aplikacji. Otwórz ${app?.let { "aplikację $it" } ?: "aplikację zegarka"}, poczekaj na synchronizację " +
            "i wróć tutaj: dane odświeżą się same."
    }

    /** Szerokość przedziału zależnie od długości okresu: im krótszy okres, tym dokładniej. */
    fun bucketMinutes(spanHours: Long): Int = when {
        spanHours <= 26 -> 5
        spanHours <= 74 -> 15
        else -> 60
    }

    /** Przedziały z odczytami (puste pomijane, więc przerwy w noszeniu zegarka są widoczne). Odczyty spoza zakresu ważnych wartości pomijane. */
    fun buckets(samples: List<HrSample>, from: LocalDateTime, to: LocalDateTime, minutes: Int): List<TimeBucket> {
        require(minutes > 0)
        class Acc(var min: Int = Int.MAX_VALUE, var max: Int = Int.MIN_VALUE, var sum: Long = 0, var n: Int = 0)
        val acc = sortedMapOf<Long, Acc>()
        samples.forEach { s ->
            if (s.time < from || s.time >= to || s.bpm !in HeartRate.VALID) return@forEach
            val idx = ChronoUnit.MINUTES.between(from, s.time) / minutes
            val a = acc.getOrPut(idx) { Acc() }
            if (s.bpm < a.min) a.min = s.bpm
            if (s.bpm > a.max) a.max = s.bpm
            a.sum += s.bpm; a.n++
        }
        return acc.map { (idx, a) -> TimeBucket(from.plusMinutes(idx * minutes), minutes, a.min, a.sum.toDouble() / a.n, a.max, a.n) }
    }

    fun stats(samples: List<HrSample>): TimelineStats? {
        val l = samples.filter { it.bpm in HeartRate.VALID }.sortedBy { it.time }
        if (l.isEmpty()) return null
        val night = l.filter { it.time.hour < 6 }; val day = l.filter { it.time.hour >= 6 }
        // najniższa średnia z okna 30 minut (dwa wskaźniki po posortowanych odczytach)
        var best: Double? = null; var bestAt: LocalDateTime? = null
        var j = 0; var sum = 0L
        for (i in l.indices) {
            sum += l[i].bpm
            while (ChronoUnit.MINUTES.between(l[j].time, l[i].time) >= 30) { sum -= l[j].bpm; j++ }
            val n = i - j + 1
            if (n >= 3) { val a = sum.toDouble() / n; if (best == null || a < best) { best = a; bestAt = l[j].time } }
        }
        fun pct(c: Int) = (c * 100.0 / l.size).roundToInt()
        return TimelineStats(
            l.size, l.minOf { it.bpm }, l.map { it.bpm }.average().roundToInt(), l.maxOf { it.bpm },
            night.takeIf { it.isNotEmpty() }?.map { it.bpm }?.average()?.roundToInt(), day.takeIf { it.isNotEmpty() }?.map { it.bpm }?.average()?.roundToInt(),
            best?.roundToInt(), bestAt, pct(l.count { it.bpm > 100 }), pct(l.count { it.bpm < 50 }),
        )
    }

    /**
     * Najdłuższa przerwa bez odczytu (od [minMinutes] minut) między pierwszym a ostatnim odczytem, np. zdjęty zegarek; null, gdy takiej nie ma.
     */
    fun longestGap(samples: List<HrSample>, minMinutes: Long = 45): Pair<LocalDateTime, LocalDateTime>? =
        samples.filter { it.bpm in HeartRate.VALID }.map { it.time }.sorted().zipWithNext()
            .maxByOrNull { (a, b) -> ChronoUnit.MINUTES.between(a, b) }?.takeIf { (a, b) -> ChronoUnit.MINUTES.between(a, b) >= minMinutes }

    /** Średnie tętno z zegarka w oknie ±[windowMin] minut wokół [at] (null bez odczytów). */
    fun around(samples: List<HrSample>, at: LocalDateTime, windowMin: Long = 10): Int? =
        samples.filter { it.bpm in HeartRate.VALID && abs(ChronoUnit.SECONDS.between(at, it.time)) <= windowMin * 60 }
            .takeIf { it.isNotEmpty() }?.map { it.bpm }?.average()?.roundToInt()

    /** Pomiary ciśnienia i przyjęte dawki (z godziną przyjęcia, także doraźne) z okresu, do nałożenia na wykres. */
    fun events(s: AppState, from: LocalDateTime, to: LocalDateTime): List<TimelineEvent> {
        val out = ArrayList<TimelineEvent>()
        s.bp.forEach { b ->
            val t = LocalDateTime.of(b.date, b.time)
            if (t >= from && t < to) out.add(TimelineEvent(t, TimelineEvent.Kind.Bp, "${b.sys}/${b.dia}"))
        }
        var d: LocalDate = from.toLocalDate()
        while (!d.isAfter(to.toLocalDate())) {
            val rec = s.day(d)
            s.plannedTaken(d).forEach { key ->
                val time = rec.times[key] ?: return@forEach
                val t = LocalDateTime.of(d, time)
                if (t < from || t >= to) return@forEach
                val med = s.med(key.substringBefore('|')) ?: return@forEach
                out.add(TimelineEvent(t, TimelineEvent.Kind.Dose, med.name))
            }
            rec.prn.forEach { p ->
                val t = LocalDateTime.of(d, p.time)
                if (t >= from && t < to) out.add(TimelineEvent(t, TimelineEvent.Kind.Dose, (s.med(p.medId)?.name ?: "lek doraźny") + " (doraźnie)"))
            }
            d = d.plusDays(1)
        }
        return out.sortedBy { it.at }
    }

    /** Pomiary ciśnienia z okresu z tętnem z zegarka w tej chwili (±10 min) i tętnem zmierzonym przez ciśnieniomierz. */
    data class BpWithWatch(val at: LocalDateTime, val sys: Int, val dia: Int, val cuffPulse: Int?, val watchPulse: Int?)

    fun bpWithWatch(s: AppState, samples: List<HrSample>, from: LocalDateTime, to: LocalDateTime): List<BpWithWatch> =
        s.bp.map { LocalDateTime.of(it.date, it.time) to it }.filter { (t, _) -> t >= from && t < to }.sortedBy { it.first }
            .map { (t, b) -> BpWithWatch(t, b.sys, b.dia, b.pulse, around(samples, t)) }
}

/** Zależność dwóch wielkości z kolejnych dni (współczynnik korelacji Pearsona); opis liczb, nie związek przyczynowy. */
object Correlation {
    /** Ile par dni trzeba, żeby w ogóle liczyć zależność. */
    const val MIN_N = 7

    fun pearson(xs: List<Double>, ys: List<Double>): Double? {
        if (xs.size != ys.size || xs.size < MIN_N) return null
        val mx = xs.average(); val my = ys.average()
        var sxy = 0.0; var sxx = 0.0; var syy = 0.0
        for (i in xs.indices) { val dx = xs[i] - mx; val dy = ys[i] - my; sxy += dx * dy; sxx += dx * dx; syy += dy * dy }
        if (sxx == 0.0 || syy == 0.0) return null
        return sxy / sqrt(sxx * syy)
    }

    /** Siła zależności według przyjętej w statystyce konwencji Cohena (|r| < 0,1 brak, < 0,3 słaba, < 0,5 umiarkowana, wyżej silna). */
    fun strength(r: Double): String = when {
        abs(r) < 0.1 -> "brak wyraźnej zależności"
        abs(r) < 0.3 -> "słaba zależność"
        abs(r) < 0.5 -> "umiarkowana zależność"
        else -> "silna zależność"
    } + if (abs(r) >= 0.1) (if (r > 0) " dodatnia" else " ujemna") else ""
}
