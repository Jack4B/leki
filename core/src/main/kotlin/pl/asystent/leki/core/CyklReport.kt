package pl.asystent.leki.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Część raportu dla lekarza o dzienniku cyklu: jeden wykres z liczbami pod osią (długość cyklu na tle zakresu 24–38 dni, czas krwawienia,
 * różnica względem poprzedniego cyklu). Wyłącznie opis liczbowy z dat początku i końca okresu; wpisy intymne nie są czytane,
 * oceny i rozpoznania nie ma (zakresy odniesienia są tylko do oznaczenia wartości).
 */
object CyklReport {
    /** Jeden cykl: od początku okresu do początku następnego. */
    data class Cycle(val start: LocalDate, val next: LocalDate, val days: Int, val bleed: Int?)

    const val NORM_LO = 24
    const val NORM_HI = 38
    const val BLEED_MAX = 8
    const val JUMP = 7

    /** Cykle z dziennika (15–90 dni; krótsze i dłuższe odstępy to zwykle brak wpisu), od najstarszego. */
    fun cycles(db: String, today: LocalDate): List<Cycle> {
        val (starts, ends) = Cykl.periodDates(db) ?: return emptyList()
        val st = starts.filter { !it.isAfter(today) }
        return st.zipWithNext().mapNotNull { (a, b) ->
            val d = ChronoUnit.DAYS.between(a, b).toInt()
            if (d !in 15..90) return@mapNotNull null
            val end = ends.firstOrNull { !it.isBefore(a) && ChronoUnit.DAYS.between(a, it) <= 14 }
            Cycle(a, b, d, end?.let { ChronoUnit.DAYS.between(a, it).toInt() + 1 })
        }
    }

    /** Fragment HTML raportu (bez nagłówka sekcji) albo null, gdy w dzienniku nie ma ani jednego policzalnego cyklu. */
    fun html(db: String, today: LocalDate): String? {
        val all = cycles(db, today)
        if (all.isEmpty()) return null
        val rows = all.takeLast(12)
        val prevBeforeSlice = if (all.size > rows.size) all[all.size - rows.size - 1] else null
        val h = StringBuilder()
        val days = rows.map { it.days }
        val sorted = days.sorted()
        val med = if (sorted.size % 2 == 1) sorted[sorted.size / 2].toDouble() else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        val year = all.filter { it.start >= today.minusDays(365) }.map { it.days }
        val spread = if (year.size >= 2) year.max() - year.min() else null
        val outCount = rows.count { it.days < NORM_LO || it.days > NORM_HI }
        h.append("<div class=\"rp-sum\"><div><b>${rows.size}</b><span>${plN(rows.size, "cykl", "cykle", "cykli")} w zestawieniu (z ${all.size} policzonych)</span></div>")
        h.append("<div><b>${fmtNum(med, 1)} d</b><span>mediana długości, zakres ${sorted.first()}–${sorted.last()} d</span></div>")
        h.append("<div><b>${spread?.let { "$it d" } ?: "–"}</b><span>rozrzut w ostatnich 12 miesiącach (najdłuższy minus najkrótszy)</span></div></div>")
        h.append("<p class=\"muted\">Poza zakresem $NORM_LO–$NORM_HI dni: $outCount z ${rows.size}.</p>")
        h.append("<div class=\"fig\"><div class=\"legend\"><span><i class=\"sw barsw\"></i>cały słupek: długość cyklu, wypełnienie: krwawienie</span><span><i class=\"sw bandsw\"></i>zakres $NORM_LO–$NORM_HI dni</span></div>")
        h.append(ReportCharts.cycles(rows, prevBeforeSlice))
        h.append("<p class=\"lab-n\">Trójkąt i gruby obrys: długość poza $NORM_LO–$NORM_HI dni; trójkąt także przy krwawieniu powyżej $BLEED_MAX dni i zmianie o co najmniej $JUMP dni. Zmiana: różnica względem poprzedniego cyklu.</p></div>")
        h.append("<p class=\"muted\">Zakresy odniesienia (oznaczenia orientacyjne, ocena należy do lekarza): częstość cyklu $NORM_LO–$NORM_HI dni oraz czas krwawienia do $BLEED_MAX dni (FIGO, klasyfikacja nieprawidłowych krwawień z macicy, System 1); regularność: rozrzut do 7 dni (26–41 lat) lub do 9 dni (18–25 i 42–45 lat); po 45. roku życia duża zmienność cykli jest częsta (okołomenopauza) i nie jest oceniana. Różnica co najmniej $JUMP dni między kolejnymi cyklami jest jednym z kryteriów STRAW+10 (dla osób w wieku okołomenopauzalnym; u młodszych ma zwykle inne przyczyny) i jest tu tylko oznaczona; pojedynczy cykl poza zakresem nie jest nieprawidłowością. Cykle policzone z dat początku okresu (odstępy 15–90 dni): brak wpisu początku okresu zaburza długość cyklu, a odstęp ok. dwa razy dłuższy od typowego to często pominięty wpis, a nie jeden długi cykl.</p>")
        return h.toString()
    }
}
