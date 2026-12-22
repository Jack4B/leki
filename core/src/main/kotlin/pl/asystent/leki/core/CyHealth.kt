package pl.asystent.leki.core

import java.time.LocalDate

enum class CyDirection { Stable, Longer, Shorter, Unknown }

/** Trend długości cykli: nachylenie Theil–Sen (dni na cykl) i średnie z trzech ostatnich oraz trzech wcześniejszych cykli. */
class CyTrend(val n: Int, val slope: Double, val direction: CyDirection, val recent3: Double?, val prev3: Double?)

enum class CyStrawStage { None, PossibleEarly, EarlyHint, LateHint, MenopauseHint, Off }
class CyStraw(val stage: CyStrawStage, val jumps: Int, val text: String)

/** Osie FIGO System 1 z ostatnich 12 miesięcy; opis dziennika, nie rozpoznanie. */
class CyFigo(
    val avg: Int, val mn: Int, val mx: Int, val lim: Int?, val band: String,
    /** Dość cykli (≥6), żeby oceniać regularność. */
    val enoughReg: Boolean, val regOk: Boolean, val freq: String, val freqOk: Boolean,
    val bMin: Int?, val bMax: Int?, val durOk: Boolean, val imb: List<LocalDate>, val hmb: Boolean,
    val clinic: List<String>, val urgent: Boolean, val urgentWhy: String, val nCycles: Int, val anemia: Boolean,
) { val variation: Int get() = mx - mn }

/** Opis cykli względem FIGO 2018 i STRAW+10. Progi i teksty zmieniać tylko ze źródłem i testem (zgodność: `CyParityTest`). */
object CyHealth {
    /** Wiek, od którego tekst o fazie przejściowej (STRAW+10) ma sens: wcześniej zmienność cykli ma zwykle inne przyczyny. */
    private fun peri(band: String) = band == "42-45" || band == "46-50" || band == "51+"

    /**
     * Próg regularności wg FIGO 2018: wahanie najkrótszy–najdłuższy cykl (26–41 lat: 7 dni, 18–25 i 42–45: 9 dni). Po 45. roku życia FIGO
     * nie podaje progu, więc zmienność nie jest oceniana (null).
     */
    fun regularityLimit(band: String): Int? = when (band) { "46-50", "51+" -> null; "18-25", "42-45" -> 9; else -> 7 }

    /** Statystyka testu Manna–Kendalla (|z|): czy kierunek zmian jest czymś więcej niż szumem. */
    private fun mannKendall(y: List<Double>): Double {
        val n = y.size; var s = 0.0
        for (i in 0 until n) for (j in i + 1 until n) s += Math.signum(y[j] - y[i])
        return Math.abs(s) / Math.sqrt(n.toDouble() * (n - 1) * (2 * n + 5) / 18)
    }

    /** Kierunek pokazujemy dopiero od 6 cykli, przy istotnym teście Manna–Kendalla (|z| ≥ 1,645) i łącznej zmianie co najmniej 3 dni. */
    fun trend(lengths: List<Int>): CyTrend {
        val y = lengths.map { it.toDouble() }; val n = y.size
        if (n < 4) return CyTrend(n, 0.0, CyDirection.Unknown, null, null)
        val slope = CyStat.theilSen(y).first
        val real = n >= 6 && mannKendall(y) >= 1.645 && Math.abs(slope) * (n - 1) >= 3
        val dir = if (n < 6) CyDirection.Unknown else if (!real) CyDirection.Stable else if (slope > 0) CyDirection.Longer else CyDirection.Shorter
        return CyTrend(n, slope, dir, y.takeLast(3).average(), if (n >= 6) y.subList(n - 6, n - 3).average() else null)
    }

    /**
     * Wskazówka wg STRAW+10 (Harlow i wsp. 2012), nie rozpoznanie: wczesne przejście = powtarzająca się (w ciągu 10 cykli) różnica ≥7 dni między
     * kolejnymi cyklami; późne = przerwa ≥60 dni; menopauza = brak miesiączki ≥12 miesięcy. U młodszych tekst jest neutralny. Jeden wyjątkowo
     * długi cykl daje dwa sąsiednie skoki, więc sąsiednie skoki liczą się jako jedno zdarzenie.
     */
    fun straw(hist: CyHistory, today: LocalDate, band: String, mode: CyMode): CyStraw {
        if (mode != CyMode.Normal) return CyStraw(CyStrawStage.Off, 0, "Wskazówka wyłączona: antykoncepcja hormonalna, ciąża, połóg i karmienie zmieniają przebieg cykli (ustawienie w zakładce Dane).")
        val last10 = hist.cycles.takeLast(10)
        var jumps = 0; var i = 1
        while (i < last10.size) { if (Math.abs(last10[i].days - last10[i - 1].days) >= 7) { jumps++; i++ }; i++ }
        val p = peri(band)
        val open = hist.lastStart?.let { dd(it, today) + 1 } ?: 0
        if (open > 365) return CyStraw(CyStrawStage.MenopauseHint, jumps, if (p)
            "Brak miesiączki od ponad 12 miesięcy: to kryterium menopauzy wg STRAW+10 (rozpoznaje lekarz). Każde krwawienie po takiej przerwie wymaga oceny lekarza."
            else "Brak miesiączki od ponad 12 miesięcy: do oceny lekarza (najpierw trzeba wykluczyć ciążę, zaburzenia hormonalne i wpływ leków).")
        if (last10.any { it.days >= 60 } || open >= 60) return CyStraw(CyStrawStage.LateHint, jumps, if (p)
            "Przerwa ≥60 dni między miesiączkami: kryterium późnej fazy przejściowej wg STRAW+10. Najpierw trzeba wykluczyć ciążę. Do oceny lekarza."
            else "Przerwa ≥60 dni między miesiączkami: do oceny lekarza (najpierw trzeba wykluczyć ciążę; częste przyczyny to też tarczyca, PCOS, stres, zmiana masy ciała i leki).")
        if (jumps >= 2) return CyStraw(CyStrawStage.EarlyHint, jumps, if (p)
            "Różnica ≥7 dni między kolejnymi cyklami wystąpiła $jumps razy w ostatnich 10 cyklach: kryterium wczesnej fazy przejściowej wg STRAW+10${if (band == "42-45") "" else " (w tym wieku to częsty obraz okołomenopauzy)"}. Podobny obraz mogą dawać też choroby tarczycy. Do oceny lekarza."
            else "Duża zmienność długości cykli (różnica ≥7 dni $jumps razy w ostatnich 10 cyklach). U młodszych osób częste przyczyny to m.in. PCOS, tarczyca, stres, zmiana masy ciała i leki. Do omówienia z lekarzem.")
        if (jumps == 1) return CyStraw(CyStrawStage.PossibleEarly, 1, "Jedna różnica ≥7 dni między kolejnymi cyklami. To jeszcze nie wzór, obserwuj dalej.")
        return CyStraw(CyStrawStage.None, 0, if (p && band != "42-45") "Brak powtarzających się skoków ≥7 dni między kolejnymi cyklami. W tym wieku cykle często stają się mniej regularne: warto dalej zapisywać." else "Brak powtarzających się skoków ≥7 dni między kolejnymi cyklami.")
    }

    private val ANEMIA = Regex("""anemi|niedokrwisto|niedob\S*\s+żelaz|niska\s+ferryt|ferrytyn\S*\s+(niska|obniżon)""", RegexOption.IGNORE_CASE)
    private val NO_ANEMIA = Regex("""(brak|bez|wykluczon[A-Za-z0-9_]*|nie\s+ma|nie\s+stwierdz[A-Za-z0-9_]*)\s+(anemi[A-Za-z0-9_]*|niedokrwisto[A-Za-z0-9_]*)|(anemi[A-Za-z0-9_]*|niedokrwisto[A-Za-z0-9_]*)\s+(wykluczon[A-Za-z0-9_]*|nie\s+stwierdz[A-Za-z0-9_]*)""", RegexOption.IGNORE_CASE)

    fun figo(hist: CyHistory, entries: List<CyEntry>, settings: CySettings, today: LocalDate, overdueDays: Int): CyFigo {
        val since = today.minusDays(365)
        val mode = settings.mode; val band = settings.ageBand; val lim = regularityLimit(band)
        val cyc = hist.cycles.filter { it.end >= since }.ifEmpty { hist.cycles }
        val lens = cyc.map { it.days }
        val avg = if (lens.isEmpty()) settings.averageCycleLength else Math.round(lens.average()).toInt()
        val mn = lens.minOrNull() ?: avg; val mx = lens.maxOrNull() ?: avg
        val enoughReg = cyc.size >= 6 && lim != null
        val regOk = enoughReg && mx - mn <= lim!!
        val missing90 = hist.lastStart?.let { dd(it, today) > 90 } ?: false
        val freqOk = !missing90 && cyc.isNotEmpty() && avg in 24..38
        val freq = if (missing90) "brak miesiączki >90 dni" else if (cyc.isEmpty()) "za mało cykli" else if (avg < 24) "częsty (<24)" else if (avg > 38) "rzadki (>38)" else "norma (24–38)"
        // długość krwawienia, skrzepy, obfitość i plamienia: tylko z ostatnich 12 miesięcy (jeden dawny epizod nie świeci flagą do końca)
        val eps = hist.eps.filter { it.start >= since }
        val bl = eps.mapNotNull { it.days }
        val bMin = bl.minOrNull(); val bMax = bl.maxOrNull()
        // dzień w pobliżu miesiączki (±2 dni): plamienie tuż przed startem albo po końcu to zwykle jej początek lub koniec
        val outside = entries.filter { e -> e.type in setOf(CyType.SPOT, CyType.CLOT, CyType.FLOW) && e.date >= since && e.date <= today && (-2L..2L).none { e.date.plusDays(it) in hist.bleed } }.map { it.date }.distinct().sorted()
        // plamienie poza okresem liczy się, gdy powtarza się w różnych cyklach (pojedyncze bywa przypadkowe)
        val imb = if (outside.map { d -> hist.starts.lastOrNull { it <= d } }.distinct().size >= 2) outside else emptyList()
        val heavy = HashMap<Int, HashSet<LocalDate>>(); val clots = HashSet<Int>(); var limits = 0
        for (e in entries) {
            if (e.date < since || e.date !in hist.bleed) continue
            val ep = eps.indexOfFirst { e.date >= it.start && e.date <= it.last }
            if (e.type == CyType.CLOT) clots.add(ep)
            if (e.type == CyType.PAIN && e.limits) limits++
            if (e.type == CyType.FLOW && e.num >= 4) heavy.getOrPut(ep) { HashSet() }.add(e.date)
        }
        // obfite krwawienie: obfitość 4–5 w co najmniej 2 dniach jednej miesiączki albo skrzepy w co najmniej 2 miesiączkach
        val hmb = heavy.values.any { it.size >= 2 } || clots.size >= 2
        val cond = settings.health("conditions")
        val anemia = ANEMIA.containsMatchIn(cond) && !NO_ANEMIA.containsMatchIn(cond)
        val testPos = entries.any { it.type == CyType.TEST && it.result == "pos" && dd(it.date, today) in 0..100 }
        val clinic = ArrayList<String>()
        // krwawienie po ≥12 miesiącach bez miesiączki: w każdym wieku wymaga oceny lekarza
        hist.starts.zipWithNext { a, b -> if (dd(a, b) >= 365 && dd(b, today) <= 365) clinic.add("krwawienie ($b) po ponad 12 miesiącach bez miesiączki: do oceny lekarza, także gdy jest skąpe") }
        if (mode != CyMode.Pause) {
            if (missing90) clinic.add("brak miesiączki >90 dni: najpierw wyklucz ciążę (test), potem omów z lekarzem")
            if (enoughReg && !regOk) clinic.add("wahanie długości cykli ${mx - mn} dni w ostatnich 12 miesiącach (próg $lim); jeśli się utrzymuje, warto omówić")
            // pojedynczy cykl poza 24–38 dniami to jeszcze nie nieprawidłowość: liczy się powtarzanie (≥2 z ostatnich 6) albo mediana poza zakresem
            val last6 = cyc.takeLast(6); val out = last6.filter { it.days !in 24..38 }
            val med = if (lens.isEmpty()) null else CyStat.median(lens.map { it.toDouble() })
            if (out.size >= 2 || (cyc.size >= 3 && med != null && (med < 24 || med > 38)))
                clinic.add("cykle poza zakresem 24–38 dni: ${out.size} z ostatnich ${last6.size} (${out.joinToString("; ") { "${it.start} → ${it.end}: ${it.days} d" }})")
            if (overdueDays > 7) clinic.add("okres spóźniony o $overdueDays dni poza własnym typowym zakresem: jeśli był stosunek, zrób test ciążowy")
        }
        if (testPos) clinic.add("dodatni test ciążowy w dzienniku: umów wizytę u lekarza lub położnej")
        if (bMax != null && bMax > 8) clinic.add("krwawienie >8 dni")
        if (imb.isNotEmpty()) clinic.add("plamienie/skrzepy poza okresem w kilku cyklach: ${imb.joinToString(", ")}")
        if (hmb) clinic.add("sygnał obfitego krwawienia (obfitość 4–5 przez kilka dni albo skrzepy w kilku miesiączkach; opis, nie pomiar ml)")
        if (limits >= 2) clinic.add("ból w czasie miesiączki, który psuje sen albo pracę, w kilku dniach: warto omówić")
        if (anemia && (hmb || (bMax != null && bMax > 7))) clinic.add("anemia przy sygnałach obfitego krwawienia: warto ustalić z lekarzem, czy miesiączki nie pogłębiają niedoboru żelaza")
        val gap = missing90 && mode != CyMode.Pause
        return CyFigo(avg, mn, mx, lim, band, enoughReg, regOk, freq, freqOk, bMin, bMax, bMax == null || bMax <= 8, imb, hmb, clinic, gap || testPos,
            if (gap) "brak miesiączki >90 dni (najpierw wyklucz ciążę testem)" else if (testPos) "dodatni test ciążowy w dzienniku" else "", cyc.size, anemia)
    }
}
