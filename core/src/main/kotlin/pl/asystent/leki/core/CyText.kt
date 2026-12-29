package pl.asystent.leki.core

import java.time.LocalDate

/** Co pokazać na górze ekranu Dziś: brak danych, dane sprzed ponad 90 dni (prognoza byłaby myląca) albo zwykły widok. */
enum class CyState { Empty, Stale, Ready }

/** Dzień na krzywej cyklu: numer dnia, wysokość krzywej 0..1 (względna szansa poczęcia) i dymek. */
class CyCurveDay(val date: LocalDate, val no: Int, val chance: Double, val info: CyDayInfo, val tip: ChartTip)

/** Oś FIGO do listy: [ok] null = nie da się ocenić. */
class CyAxis(val title: String, val sub: String, val value: String, val ok: Boolean?)

/** Teksty i dane ekranów Cyklu. Bez rozpoznań i zaleceń leczenia; treść medyczna jest taka sama jak w dawnym module. */
object CyText {
    /** Przerwa, po której prognoza z ostatniego zapisanego okresu wprowadzałaby w błąd. */
    const val STALE_DAYS = 90

    private fun dm(d: LocalDate) = "${d.dayOfMonth} ${Pl.months[d.monthValue - 1]}"
    fun dmShort(d: LocalDate) = "${d.dayOfMonth} ${Pl.monthsShort[d.monthValue - 1]}"
    fun dayMonth(d: LocalDate): String = dm(d)
    fun weekday(d: LocalDate): String = "${Pl.dowFull[d.jsDow]}, ${dm(d)}"
    /** „9–17 marca” albo „28 lutego – 3 marca”. */
    fun range(a: LocalDate, b: LocalDate): String = when {
        a == b -> dm(a)
        a.year == b.year && a.month == b.month -> "${a.dayOfMonth}–${dm(b)}"
        else -> "${dm(a)} – ${dm(b)}"
    }
    /** „25–29 mar” albo „28 lut – 3 mar”. */
    fun rangeShort(a: LocalDate, b: LocalDate): String = when {
        a == b -> dmShort(a)
        a.year == b.year && a.month == b.month -> "${a.dayOfMonth}–${dmShort(b)}"
        else -> "${dmShort(a)} – ${dmShort(b)}"
    }
    private fun days(n: Int) = "$n ${plN(n, "dzień", "dni", "dni")}"
    fun inDays(d: LocalDate, today: LocalDate): String = when (val n = dd(today, d)) { 0 -> "dziś"; 1 -> "jutro"; -1 -> "wczoraj"; else -> if (n > 0) "za $n dni" else "${-n} dni temu" }

    fun state(a: CyAnalysis): CyState = a.hist.lastStart.let { if (it == null) CyState.Empty else if (dd(it, a.today) > STALE_DAYS) CyState.Stale else CyState.Ready }

    /** Napis obok numeru dnia: „dzień cyklu, okno płodne”. */
    fun caption(a: CyAnalysis): String = "dzień cyklu, ${a.phase.replaceFirstChar { it.lowercase() }}"

    /** Jedno zdanie o dzisiejszym dniu pod numerem dnia cyklu. */
    fun sentence(a: CyAnalysis): String {
        val i = a.info(a.today); val p = a.pred
        return when {
            i.bleed -> "Miesiączka trwa."
            p.mode == CyMode.Pause -> "Prognozy wyłączone w zakładce Dane."
            p.overdueDays > 0 -> if (a.day(a.today).test == "pos") "Okres spóźniony, test dodatni: umów wizytę u lekarza lub położnej."
                else "O ${days(p.overdueDays)} poza własnym typowym zakresem."
            p.noForecast -> "Brak prognozy: okres spóźniony bardziej niż w dotychczasowych cyklach."
            p.mode == CyMode.Hormonal -> "Prognoza płodności wyłączona (antykoncepcja hormonalna)."
            i.level == CyLevel.High -> "Dziś wysokie ryzyko poczęcia, szczyt okna."
            i.level == CyLevel.Mid -> if (i.calendar && i.window < CyPredict.WIN_MID) "Dziś w oknie płodnym wg metody kalendarzowej (możliwe poczęcie)." else "Dziś w oknie płodnym (możliwe poczęcie)."
            else -> "Dziś poza przewidywanym oknem płodnym (poczęcie nadal możliwe)."
        }
    }

    /** Wskazówka przy spóźnionym okresie, gdy dziś nie ma wyniku testu. */
    fun overdueHint(a: CyAnalysis): String? = if (a.pred.overdueDays > 0 && a.day(a.today).test.isEmpty())
        "Jeśli był stosunek, rozważ test ciążowy. Przy ujemnym teście i dalszym braku okresu powtórz test po kilku dniach lub skontaktuj się z lekarzem." else null

    /** Karta „Następny okres”: data, kiedy i zakres 80%. */
    fun nextPeriod(a: CyAnalysis): List<String> {
        val n = a.pred.nextPeriods.firstOrNull() ?: return listOf("—", "brak prognozy")
        return listOfNotNull(dm(n.date), inDays(n.date, a.today), if (n.from == n.to) null else "80%: ${rangeShort(n.from, n.to)}")
    }

    /** Karta „Okno płodne”: zakres, kiedy i dzień największej szansy. */
    fun window(a: CyAnalysis): List<String> {
        val r = a.pred.nextRun ?: return listOf("—", if (a.pred.mode != CyMode.Normal || a.pred.noForecast) "prognoza wyłączona lub niedostępna" else "brak w 90 dniach")
        // prognoza podaje okno od dziś; trwające zaczęło się wcześniej, więc jego początek i szczyt są takie same jak w kalendarzu
        var from = r.from
        if (from <= a.today) while (a.info(from.minusDays(1)).let { !it.bleed && it.window >= CyPredict.WIN_MID }) from = from.minusDays(1)
        val peak = if (from == r.from) r.peak else (0..dd(from, r.to)).map { from.plusDays(it.toLong()) }.maxBy { a.info(it).fertility }
        return listOf(range(from, r.to), if (r.from <= a.today) "trwa" else inDays(r.from, a.today), "szczyt ok. ${dmShort(peak)}")
    }

    /** Wyjaśnienia pod „Skąd ta prognoza”. */
    fun notes(a: CyAnalysis): List<String> {
        val p = a.pred; val band = a.db.settings.ageBand; val out = ArrayList<String>()
        val typical = "Zwykle ${p.lengthMedian} d, w 80% przypadków ${p.lengthLow}–${p.lengthHigh} d"
        out += when (p.confidence) {
            CyConfidence.High -> "Pewność prognozy: wysoka, cykle są regularne. $typical."
            CyConfidence.Mid -> "Pewność prognozy: średnia. $typical."
            CyConfidence.Low -> "Pewność prognozy: niska (${if (a.hist.cycles.size < 3) "mało zapisanych cykli" else "cykle bardzo się różnią"}). $typical, więc szansa jest rozłożona szeroko. Test LH da pewniejszy sygnał."
        }
        val cal = p.calendar; val last = a.hist.lastStart
        if (p.mode == CyMode.Normal) out += if (cal != null && last != null)
            "Metoda kalendarzowa (z ${cal.n} ostatnich cykli: najkrótszy − 18 do najdłuższy − 11): dni ${cal.from}–${cal.to} cyklu, czyli ${range(last.plusDays(cal.from - 1L), last.plusDays(cal.to - 1L))}. " +
                (if (cal.standardDays) "Ostatnie 6 cykli mają 26–32 dni, więc metoda dni standardowych wskazuje dni 8–19. " else "Przy różnych długościach cykli okno jest szerokie. ") + "To kontrola obok modelu, nie dokładniejsza prognoza."
            else "Metoda kalendarzowa (najkrótszy cykl − 18 do najdłuższy − 11) wymaga co najmniej 6 zapisanych cykli (teraz: ${a.hist.cycles.size})."
        if (p.mode == CyMode.Normal) out += "Okno płodne to około 6 dni kończących się w dniu owulacji: plemniki żyją do 5 dni, komórka jajowa około doby. „Wysokie ryzyko” to dni, które z co najmniej 50% prawdopodobieństwem są w oknie, „okno możliwe” to 20–50% albo dni z zakresu metody kalendarzowej. Przy nieregularnych cyklach okno jest szerokie i wytyczne nie pozwalają wskazać bezpiecznych dni."
        if (p.mode == CyMode.Normal) out += "Wysokość krzywej to względna szansa poczęcia przy stosunku w tym dniu, największa tuż przed owulacją (owulacja ≈ 14 dni przed okresem, wagi dni wg badań Wilcox i wsp. 1995). Dla zakończonych cykli okno liczone jest wstecz od faktycznego następnego okresu."
        if (band == "46-50" || band == "51+") out += "W tym wieku cykle bywają bezowulacyjne i nieregularne, więc prognoza jest mniej pewna, a poczęcie nadal możliwe. Wytyczne zwykle zalecają stosowanie antykoncepcji do 12 miesięcy bez miesiączki po 50. roku życia (do 24 miesięcy przed 50.). Dotyczy to metod niehormonalnych: przy hormonalnych (brak miesiączki nic wtedy nie mówi o menopauzie) decyduje lekarz."
        return out
    }

    const val DISCLAIMER = "Prognoza nie jest metodą antykoncepcji ani dowodem ciąży lub jej braku."

    // ---------- krzywa cyklu ----------

    /** Bieżący cykl od pierwszego dnia do końca przewidywanego okresu (gdy prognozy nie ma: do dziś i co najmniej 28 dni). */
    fun curve(a: CyAnalysis): List<CyCurveDay> {
        val start = a.hist.lastStart ?: return emptyList()
        val next = a.pred.nextPeriods.firstOrNull()?.date
        val end = maxOf(if (next != null) next.plusDays(a.hist.bleedLen - 1L) else start.plusDays(maxOf(28, a.pred.lengthMedian) - 1L), a.today)
        return (0..dd(start, end)).map { i ->
            val d = start.plusDays(i.toLong()); val inf = a.info(d)
            CyCurveDay(d, i + 1, (inf.fertility / CyPredict.MAX_FERTILITY).coerceIn(0.0, 1.0), inf, tip(a, d, i + 1, inf))
        }
    }

    private fun tip(a: CyAnalysis, d: LocalDate, no: Int, i: CyDayInfo): ChartTip {
        val what = when {
            i.bleed -> "okres"
            i.predBleed -> "prognoza okresu"
            i.level == CyLevel.High -> "wysokie ryzyko, szczyt okna"
            i.level == CyLevel.Mid -> "okno płodne możliwe"
            a.pred.mode != CyMode.Normal || a.pred.noForecast -> ""
            else -> "poza oknem płodnym"
        }
        return ChartTip((if (d == a.today) "dziś, " else "") + weekday(d), "$no. dzień", "cyklu", listOfNotNull(what.ifEmpty { null }, "owulacja (szac.)".takeIf { i.ovulation }))
    }

    // ---------- dzień ----------

    /** Opis dnia w arkuszu i pod kalendarzem, z prawdopodobieństwem okna. */
    fun dayInfo(a: CyAnalysis, d: LocalDate): String {
        val i = a.info(d); val start = a.hist.eps.lastOrNull { it.start <= d }?.start
        val pct = Math.round(i.window * 100).toInt()
        return listOfNotNull(
            // numer dnia ma sens tylko w zapisanym albo bieżącym cyklu
            start?.let { dd(it, d) + 1 }?.takeIf { it <= CyHistory.MAX_CYCLE }?.let { "$it. dzień cyklu" },
            "okres".takeIf { i.bleed }, "prognoza okresu".takeIf { i.predBleed },
            if (i.level == CyLevel.High) "wysokie ryzyko, szczyt okna płodnego (ok. $pct%)" else null,
            if (i.level == CyLevel.Mid) (if (i.window >= CyPredict.WIN_MID) "okno płodne możliwe (ok. ${minOf(49, pct)}%)" else "okno płodne wg metody kalendarzowej") else null,
            "owulacja (szac.)".takeIf { i.ovulation },
        ).joinToString(", ")
    }

    /** Co zapisano w danym dniu; pusty tekst, gdy nic. */
    fun saved(d: CyDay): String = listOfNotNull(
        "początek okresu".takeIf { d.start }, "koniec okresu".takeIf { d.end }, "plamienie".takeIf { d.spot }, "skrzepy".takeIf { d.clot },
        "obfitość ${d.flow} z 5".takeIf { d.flow > 0 }, ("ból ${d.pain} z 10" + if (d.limits) " (psuje sen albo pracę)" else "").takeIf { d.pain > 0 },
        d.pill.ifBlank { null }?.let { "lek: $it" }, "stosunek".takeIf { d.sex }, "zabezpieczenie".takeIf { d.prot }, "solo".takeIf { d.solo },
        "test LH dodatni".takeIf { d.lh }, when (d.test) { "pos" -> "test ciążowy dodatni"; "neg" -> "test ciążowy ujemny"; else -> null }, "notatka".takeIf { d.note.isNotBlank() },
    ).joinToString(", ")

    // ---------- wykresy ----------

    fun trend(t: CyTrend): String = when (t.direction) {
        CyDirection.Unknown -> "Za mało cykli na trend (potrzeba co najmniej 6)."
        CyDirection.Stable -> "Bez wyraźnego trendu długości cykli."
        else -> "Cykle ${if (t.direction == CyDirection.Longer) "wydłużają się" else "skracają się"} o ok. ${fmtNum(Math.abs(t.slope), 1)} d na cykl."
    } + (if (t.recent3 != null && t.prev3 != null) " Ostatnie 3 cykle: średnio ${Math.round(t.recent3)} d, poprzednie 3: ${Math.round(t.prev3)} d." else "")

    /** Zdanie pod średnią długością: rozpiętość pokazanych cykli i trend z całego dziennika. */
    fun lengths(shown: List<CyCycle>, t: CyTrend): String {
        val lo = shown.minOf { it.days }; val hi = shown.maxOf { it.days }
        return (if (lo == hi) "wszystkie po ${days(lo)}" else "od $lo do ${days(hi)}") + when (t.direction) {
            CyDirection.Stable -> ", bez wyraźnego trendu"; CyDirection.Longer -> ", cykle się wydłużają"; CyDirection.Shorter -> ", cykle się skracają"; CyDirection.Unknown -> ""
        }
    }

    fun cycleTip(a: CyAnalysis, i: Int): ChartTip {
        val c = a.hist.cycles[i]; val prev = a.hist.cycles.getOrNull(i - 1)
        val diff = prev?.let { c.days - it.days }
        return ChartTip("${dmShort(c.start)} – ${dmShort(c.end.minusDays(1))} ${c.end.year}", days(c.days), c.bleed?.let { "krwawienie $it d" } ?: "", listOfNotNull(
            diff?.let { if (it == 0) "tyle samo co poprzedni" else "o ${days(Math.abs(it))} ${if (it > 0) "dłuższy" else "krótszy"} niż poprzedni" },
            "poza typowym zakresem 24–38 dni".takeIf { c.days !in 24..38 },
        ))
    }

    fun axes(f: CyFigo): List<CyAxis> = listOf(
        CyAxis("Częstość", if (f.freqOk) "typowo 24–38 dni" else f.freq, days(f.avg), if (f.nCycles == 0) null else f.freqOk),
        CyAxis("Regularność", if (f.lim == null) "w tym wieku FIGO nie podaje progu" else if (f.enoughReg) "próg ${f.lim} dni, wiek ${CySettings.bandLabel(f.band)}" else "ocena od 6 cykli", "wahanie ${days(f.variation)}", if (f.enoughReg) f.regOk else null),
        CyAxis("Czas krwawienia", if (f.bMin == null) "brak zapisanych końców okresu" else "typowo do 8 dni", if (f.bMin == null) "—" else if (f.bMin == f.bMax) days(f.bMin) else "${f.bMin}–${f.bMax} dni", if (f.bMin == null) null else f.durOk),
        CyAxis("Plamienie poza okresem", if (f.imb.isEmpty()) "bez powtarzających się wpisów" else "powtarza się w kilku cyklach", f.imb.size.toString(), f.imb.isEmpty()),
    )
}
