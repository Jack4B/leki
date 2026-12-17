package pl.asystent.leki.core

import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Uśrednione uderzenie do pomiaru QT: mediana zwykłych uderzeń z surowego przebiegu (bez filtra dryfu, który spłaszczałby szeroki załamek T),
 * każde wyrównane do poziomu odcinka PR (z liniową poprawką do poziomu PR następnego uderzenia). Indeks [pre] to załamek R; czas w ms względem R.
 */
class QtTemplate(
    val fs: Int,
    val pre: Int,
    /** Uśrednione uderzenie w mV (0 = poziom odcinka PR). */
    val mv: DoubleArray,
    /** Rozrzut uderzeń wokół szablonu w każdej próbce (mediana odchyleń bezwzględnych), w mV. */
    val spread: DoubleArray,
    val beats: Int,
    /** Mediana odstępów RR zwykłych uderzeń w ms. */
    val rrMs: Double,
    internal val windows: List<DoubleArray>,
) {
    val size: Int get() = mv.size
    fun ms(i: Double): Double = (i - pre) * 1000.0 / fs
    fun idx(ms: Double): Double = pre + ms * fs / 1000.0
    val startMs: Double get() = ms(0.0)
    val endMs: Double get() = ms((size - 1).toDouble())
    val hr: Double get() = 60_000.0 / rrMs
    /** Wartość szablonu w chwili [ms] (interpolacja liniowa). */
    fun at(ms: Double): Double {
        val x = idx(ms).coerceIn(0.0, (size - 1).toDouble())
        val i = x.toInt().coerceAtMost(size - 2)
        return mv[i] + (mv[i + 1] - mv[i]) * (x - i)
    }
}

/** Pomiar QT na uśrednionym uderzeniu. Czasy w ms względem załamka R. */
data class QtMeasure(
    val qOnMs: Double,
    val tPeakMs: Double?,
    val tEndMs: Double,
    val rrMs: Double,
    /** Znaczniki ustawione ręcznie przez użytkownika. */
    val manual: Boolean,
    /** Szacowana niepewność pomiaru automatycznego (ms); null przy pomiarze ręcznym. */
    val uncertaintyMs: Int?,
    /** Wysokość załamka T (mV, ze znakiem). */
    val tAmpMv: Double?,
) {
    val qtMs: Double get() = tEndMs - qOnMs
    /** QTc wg Fridericii (główny wynik: mniej zawyża przy szybszym tętnie niż wzór Bazetta). */
    val qtcF: Double get() = qtMs / cbrt(rrMs / 1000.0)
    /** QTc wg Bazetta (dla porównania z opisami EKG, które często go podają). */
    val qtcB: Double get() = qtMs / sqrt(rrMs / 1000.0)
}

sealed class QtOutcome {
    abstract val template: QtTemplate?

    /** Wynik pomiaru: [m] to wynik pokazywany (ręczny albo automatyczny), [auto] to propozycja aplikacji (null, gdy jej nie ma). */
    data class Measured(override val template: QtTemplate, val m: QtMeasure, val auto: QtMeasure?, val flags: List<EcgFlag>) : QtOutcome() {
        val attention: Boolean get() = flags.any { it.severity == EcgSeverity.Attention }
    }

    /** Pomiar niemożliwy albo niewiarygodny; [template] jest, gdy można ustawić znaczniki ręcznie. */
    data class NotMeasured(override val template: QtTemplate?, val code: String, val title: String, val text: String) : QtOutcome()
}

/**
 * Orientacyjny pomiar odstępu QT z jednego odprowadzenia zegarka: uśrednione uderzenie, początek QRS z nachylenia, koniec T metodą stycznej
 * (przecięcie najbardziej stromej stycznej do opadającego ramienia T z linią odcinka PR), QTc wg Fridericii i Bazetta.
 * Aplikacja nie stawia rozpoznania: wynik ma wskazać, kiedy pokazać zapis lekarzowi. Progi ze źródłami w [SOURCES], opisy dla laika w [ABOUT].
 */
object EcgQt {
    /** Górna granica QTc, od której QT uznaje się za wydłużony (450 ms u mężczyzn, 460 ms u kobiet; aplikacja nie zna płci, więc bierze niższy). */
    const val BORDER_MS = 450
    /** QTc, od którego ryzyko groźnych zaburzeń rytmu (torsade de pointes) wyraźnie rośnie. */
    const val HIGH_MS = 500
    /** Wzrost QTc względem wcześniejszych pomiarów, który przy lekach wydłużających QT wymaga uwagi. */
    const val RISE_MS = 60

    const val MIN_BEATS = 8
    const val MAX_HR = 100.0
    /** Najniższy załamek T (mV), dla którego aplikacja proponuje koniec T. */
    const val MIN_T_MV = 0.08
    /** Największy dopuszczalny rozrzut uderzeń w okolicy T, jako część wysokości T. */
    const val MAX_SPREAD = 0.4
    /** Największa niepewność (ms), przy której wynik automatyczny jest pokazywany. */
    const val MAX_UNCERTAINTY = 30

    /** Odchylenie od linii PR (mV) na końcu szukania po nachyleniu, powyżej którego uznajemy, że to dno załamka q, a nie początek QRS. */
    private const val Q_DEFLECT_MV = 0.04

    /** Odchylenie (mV) uznawane za powrót do linii PR przy cofaniu się przez załamek q. */
    private const val Q_BASE_MV = 0.015

    const val SOURCES = "Progi: QTc 450 ms (mężczyźni) i 460 ms (kobiety) jako granica wydłużenia według zaleceń AHA/ACCF/HRS dotyczących standaryzacji EKG (Rautaharju i wsp., Circulation 2009;119:e241); " +
        "QTc powyżej 500 ms i wzrost o ponad 60 ms jako sygnał większego ryzyka torsade de pointes według stanowiska AHA/ACCF (Drew i wsp., Circulation 2010;121:1047). " +
        "Koniec załamka T metodą stycznej (Lepeschkin i Surawicz, Circulation 1952). Pomiar z zegarka różni się od EKG 12-odprowadzeniowego zwykle o kilkadziesiąt ms (np. Mannhart i wsp., Front Cardiovasc Med 2022)."

    /** Opis dla laika: co to jest QT i jak czytać wynik z zegarka. */
    val ABOUT = listOf(
        "Co to jest QT" to "Odstęp QT to czas od początku skurczu komór serca do chwili, gdy są gotowe do następnego uderzenia (od początku zespołu QRS do końca załamka T). Przy wolniejszym tętnie jest dłuższy, dlatego podaje się QTc: wartość przeliczoną na tętno 60/min.",
        "Dlaczego to ważne" to "Zbyt długi QT może sprzyjać groźnym zaburzeniom rytmu serca. Wydłużają go m.in. niektóre leki (część antybiotyków, leków przeciwdepresyjnych, przeciwpsychotycznych, przeciwwymiotnych i przeciwarytmicznych), niski potas lub magnez oraz rzadkie choroby wrodzone. O swoje leki zapytaj lekarza lub farmaceutę.",
        "Jak dokładny jest wynik" to "Zegarek zapisuje jedno odprowadzenie, a koniec załamka T bywa w nim słabo widoczny. Wynik jest orientacyjny: zwykle różni się od EKG w gabinecie o kilkadziesiąt ms. Ma podpowiedzieć, kiedy pokazać zapis lekarzowi, a nie zastąpić badanie. Dobry wynik z zegarka nie wyklucza problemu.",
        "Jak zrobić dobry zapis" to "Usiądź, odpocznij kilka minut, oprzyj ręce i nie ruszaj się podczas pomiaru. Rób zapisy o podobnej porze, np. rano przed lekami i 2–3 godziny po nich, jeśli lekarz chce sprawdzić działanie leku.",
        "Kiedy nie czekać" to "Omdlenie, nagłe zasłabnięcie, silne kołatanie serca z zawrotami głowy, ból w klatce piersiowej albo duszność: dzwoń pod 112, niezależnie od wyniku w aplikacji.",
    )

    private fun median(x: List<Double>): Double {
        if (x.isEmpty()) return 0.0
        val s = x.sorted(); val m = s.size / 2
        return if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2
    }

    private fun smooth(x: DoubleArray, w: Int): DoubleArray {
        val h = max(0, w / 2)
        return DoubleArray(x.size) { i ->
            val a = max(0, i - h); val b = min(x.size - 1, i + h)
            var s = 0.0; for (k in a..b) s += x[k]; s / (b - a + 1)
        }
    }

    private fun grad(x: DoubleArray) = DoubleArray(x.size) { i ->
        when (i) { 0 -> x[1] - x[0]; x.size - 1 -> x[i] - x[i - 1]; else -> (x[i + 1] - x[i - 1]) / 2 }
    }

    private fun mean(x: DoubleArray, a: Int, b: Int): Double { var s = 0.0; for (k in a..b) s += x[k]; return s / (b - a + 1) }

    /**
     * Uśrednione uderzenie z zapisu: tylko uderzenia o zwykłym rytmie (bez przedwczesnych i następnych po nich), poza zakłóceniami,
     * w oknie od -0,30 s do +0,62 s wokół R (krócej przy szybszym tętnie, żeby nie sięgać następnego uderzenia). null, gdy za mało uderzeń.
     */
    fun template(e: Ecg, r: EcgResult = EcgAnalysis.analyze(e)): QtTemplate? {
        val fs = e.fs
        if (fs < 100 || r.beats.size < MIN_BEATS) return null
        val sig = e.signalMv()
        val n = sig.size
        val idx = r.beats.map { (it.tSec * fs).roundToInt() }
        val prem = r.prematureAt.map { (it * fs).roundToInt() }.toSet()
        val skip = HashSet<Int>()
        idx.forEachIndexed { k, i -> if (i in prem) { skip.add(k); skip.add(k + 1) } }
        val rr = ArrayList<Double>()
        for (k in 0 until idx.size - 1) if (k !in skip && k + 1 !in skip) r.rr.getOrNull(k)?.let { rr.add(it * 1000) }
        if (rr.size < MIN_BEATS - 1) return null
        val rrMs = median(rr)
        val pre = (0.30 * fs).roundToInt()
        val post = (min(0.62, rrMs / 1000 - 0.06) * fs).roundToInt()
        if (post < (0.30 * fs).roundToInt()) return null
        val pr0 = (0.09 * fs).roundToInt(); val pr1 = (0.05 * fs).roundToInt()
        fun prLevel(i: Int): Double? = if (i - pr0 >= 0) mean(sig, i - pr0, i - pr1) else null
        fun inArtifact(a: Int, b: Int) = r.artifacts.any { it.start * fs <= b && it.endInclusive * fs >= a }
        val wins = ArrayList<DoubleArray>()
        for ((k, i) in idx.withIndex()) {
            if (k in skip || i - pre < 0 || i + post >= n) continue
            val next = idx.getOrNull(k + 1)
            if (next != null && next - i < post + (0.04 * fs).roundToInt()) continue
            if (inArtifact(i - pre, i + post)) continue
            val p0 = prLevel(i) ?: continue
            val p1 = next?.let { prLevel(it) }
            val c0 = i - (pr0 + pr1) / 2
            val span = next?.let { it - i }?.toDouble() ?: 1.0
            wins.add(DoubleArray(pre + post + 1) { j ->
                val at = i - pre + j
                val base = if (p1 != null) p0 + (p1 - p0) * (at - c0) / span else p0
                sig[at] - base
            })
        }
        if (wins.size < MIN_BEATS) return null
        val len = pre + post + 1
        val tpl = DoubleArray(len) { j -> median(wins.map { it[j] }) }
        val spread = DoubleArray(len) { j -> median(wins.map { abs(it[j] - tpl[j]) }) }
        return QtTemplate(fs, pre, tpl, spread, wins.size, rrMs, wins)
    }

    private class Auto(val qOn: Double, val tPeak: Double, val tEnd: Double, val tAmp: Double)

    /** Punkty na jednym uśrednionym uderzeniu [mv] (w próbkach); [base] to poziom odniesienia dla końca T. */
    private fun points(t: QtTemplate, mv: DoubleArray, base: Double = 0.0): Auto? {
        val fs = t.fs
        val s10 = grad(smooth(mv, max(1, (0.01 * fs).roundToInt()) or 1))
        val r0 = max(1, t.idx(-60.0).roundToInt()); val r1 = min(mv.size - 2, t.idx(60.0).roundToInt())
        var maxS = 0.0; for (i in r0..r1) maxS = max(maxS, abs(s10[i]))
        if (maxS <= 0) return null
        var q = t.pre - 1
        val qMin = max(1, t.idx(-80.0).roundToInt())
        while (q > qMin && abs(s10[q]) > 0.1 * maxS) q--
        // Załamek q: nachylenie spada do zera na jego dnie, choć przebieg jest jeszcze wyraźnie poza linią PR (0 po korekcie szablonu).
        // Wtedy cofamy się dalej, aż odchylenie wróci blisko linii PR, żeby nie skracać QT o szerokość q.
        val sm = smooth(mv, max(1, (0.01 * fs).roundToInt()) or 1)
        val dq = abs(sm[q])
        if (dq > Q_DEFLECT_MV) {
            val lim = max(Q_BASE_MV, 0.15 * dq)
            while (q > qMin && abs(sm[q]) > lim) q--
        }
        val ts = smooth(mv, max(1, (0.02 * fs).roundToInt()) or 1)
        val g = grad(ts)
        // Koniec okna szukania T: najwyżej 200 ms przed następnym R, bo przy tętnie ok. 90–100/min dalej leży już załamek P następnego uderzenia.
        val w0 = t.idx(150.0).roundToInt()
        val w1 = t.idx(minOf(480.0, t.endMs - 40, t.rrMs - 200)).roundToInt()
        if (w1 <= w0) return null
        var ti = w0
        for (i in w0..w1) if (abs(ts[i] - base) > abs(ts[ti] - base)) ti = i
        val amp = ts[ti] - base
        val sg = sign(amp)
        if (sg == 0.0) return null
        val k1 = min(mv.size - 2, ti + (0.20 * fs).roundToInt())
        var k = ti; var best = 0.0
        for (i in ti..k1) if (sg * g[i] < best) { best = sg * g[i]; k = i }
        if (best >= 0) return null
        val end = k - (ts[k] - base) / g[k]
        if (end <= ti || end >= mv.size - 1) return null
        return Auto(t.ms(q.toDouble()), t.ms(ti.toDouble()), t.ms(end), amp)
    }

    /** Poziom odcinka TP (ostatnie 40 ms okna), gdy po końcu T zostaje na niego co najmniej 60 ms; inaczej null. */
    private fun tpLevel(t: QtTemplate, mv: DoubleArray, tEndMs: Double): Double? {
        val tail = (0.04 * t.fs).roundToInt()
        if (t.idx(tEndMs + 60).roundToInt() >= t.size - tail) return null
        return median((t.size - tail until t.size).map { mv[it] })
    }

    /**
     * Koniec T względem dwóch linii odniesienia: odcinka PR (0) i odcinka TP po załamku T. Po T przebieg często nie wraca dokładnie do poziomu PR,
     * a obie konwencje są w użyciu, więc wynik to środek między nimi; połowa różnicy wchodzi do niepewności. Zwraca punkty i rozpiętość obu końców.
     */
    private fun endOf(t: QtTemplate, mv: DoubleArray): Pair<Auto, Double>? {
        val pr = points(t, mv) ?: return null
        val tp = tpLevel(t, mv, pr.tEnd)?.let { points(t, mv, it) } ?: return pr to 0.0
        return Auto(pr.qOn, pr.tPeak, (pr.tEnd + tp.tEnd) / 2, pr.tAmp) to abs(pr.tEnd - tp.tEnd)
    }

    /** Propozycja aplikacji: wynik automatyczny i jego niepewność, albo powód, dla którego go nie ma (kod, tytuł, opis). */
    fun auto(t: QtTemplate): Pair<QtMeasure?, Triple<String, String, String>?> {
        val (a, baseDiff) = endOf(t, t.mv) ?: return null to Triple("noT", "Nie widać końca załamka T", "Aplikacja nie znalazła w tym zapisie wyraźnego załamka T, więc nie proponuje pomiaru. Możesz ustawić znaczniki ręcznie albo zrobić kolejny zapis w spokoju.")
        if (abs(a.tAmp) < MIN_T_MV) return null to Triple("flatT", "Załamek T za niski do pomiaru",
            "Załamek T ma w tym zapisie tylko ${pl2(abs(a.tAmp))} mV, więc jego koniec ginie w szumie. To częste w zegarku, który zapisuje jedno odprowadzenie, i samo w sobie niczego nie przesądza, ale QT z takiego zapisu byłby niewiarygodny. Spróbuj kolejnego zapisu w spokoju. Jeśli bierzesz leki, które mogą wydłużać QT, poproś lekarza o pełne EKG.")
        val s0 = t.idx(a.tPeak - 60).roundToInt().coerceIn(0, t.size - 1); val s1 = t.idx(a.tEnd).roundToInt().coerceIn(s0, t.size - 1)
        val spreadT = median((s0..s1).map { t.spread[it] })
        if (spreadT > MAX_SPREAD * abs(a.tAmp)) return null to Triple("noise", "Zapis za niespokojny do pomiaru QT",
            "Kolejne uderzenia za bardzo różnią się w okolicy załamka T (ruch, oddech albo słaby kontakt z zegarkiem), więc koniec T nie jest pewny. Powtórz zapis: usiądź, oprzyj ręce i nie ruszaj się przez całe 30 s.")
        // niepewność: połowa różnicy między liniami odniesienia i rozrzut wyników z połówek zapisu (parzyste i nieparzyste uderzenia, pierwsza i druga połowa)
        val qt = a.tEnd - a.qOn
        var dev = baseDiff / 2
        val w = t.windows
        if (w.size >= 8) {
            fun tplOf(sel: List<DoubleArray>) = DoubleArray(t.size) { j -> median(sel.map { it[j] }) }
            listOf(w.filterIndexed { i, _ -> i % 2 == 0 }, w.filterIndexed { i, _ -> i % 2 == 1 }, w.take(w.size / 2), w.drop(w.size / 2)).forEach { sel ->
                endOf(t, tplOf(sel))?.let { (h, _) -> dev = max(dev, abs(h.tEnd - h.qOn - qt)) }
            }
        }
        val unc = max(10, (ceil(dev / 5.0) * 5).toInt())
        if (unc > MAX_UNCERTAINTY) return null to Triple("unstable", "Wynik QT niestabilny",
            "Koniec załamka T wychodzi różnie w różnych fragmentach zapisu (rozrzut ok. $unc ms), więc aplikacja nie podaje wyniku. Powtórz zapis w spokoju, siedząc.")
        return QtMeasure(a.qOn, a.tPeak, a.tEnd, t.rrMs, manual = false, uncertaintyMs = unc, tAmpMv = a.tAmp) to null
    }

    /** Czy ręczne znaczniki mają sens na tym szablonie (początek QRS przed R, koniec T po nim, QT w granicach fizjologii i pomiaru). */
    fun manualValid(t: QtTemplate, qOnMs: Int, tEndMs: Int): Boolean =
        qOnMs in -150..0 && tEndMs >= 150 && tEndMs <= t.endMs && (tEndMs - qOnMs) in 200..700

    /**
     * Ocena zapisu. [previousQtc]: QTc (Fridericia) z wcześniejszych zapisów tej osoby z pomiarem, do wykrycia wzrostu.
     * Ręczne znaczniki z [Ecg.qtOnMs] i [Ecg.qtEndMs] mają pierwszeństwo przed propozycją aplikacji.
     */
    fun evaluate(e: Ecg, r: EcgResult = EcgAnalysis.analyze(e), previousQtc: List<Double> = emptyList()): QtOutcome {
        if (r.quality == "słaba" || r.flags.any { it.code == "poor" }) return QtOutcome.NotMeasured(null, "quality", "Zapis za słaby do pomiaru QT",
            "Zapis ma za dużo zakłóceń albo za mało czytelnych uderzeń. Powtórz go: usiądź, oprzyj ręce i nie ruszaj się przez całe 30 s.")
        r.hrMedian?.let { if (it > MAX_HR) return QtOutcome.NotMeasured(null, "fast", "Tętno za szybkie do pomiaru QT",
            "Przy tętnie powyżej 100/min załamek T zbliża się do następnego uderzenia, a przeliczenie na QTc jest mało dokładne. Zmierz EKG po kilku minutach odpoczynku.") }
        // Przy wyraźnie nieregularnym rytmie QT zmienia się z uderzenia na uderzenie, a jeden szablon i QTc z mediany RR nie mają sensu
        // (zalecenia AHA/ACCF/HRS: Rautaharju 2009, Drew 2010 — QT przy migotaniu przedsionków ocenia się z wielu uderzeń w 12-odprowadzeniowym EKG).
        if (r.afPattern) return QtOutcome.NotMeasured(null, "irregular", "Rytm zbyt nieregularny do pomiaru QT",
            "Odstępy między uderzeniami w tym zapisie bardzo się różnią, więc długość QT zmienia się z uderzenia na uderzenie i aplikacja nie poda wiarygodnego QTc. " +
                "Przy takim rytmie QT ocenia lekarz w 12-odprowadzeniowym EKG, uśredniając wiele uderzeń. Sam nieregularny rytm jest powodem, żeby pokazać zapis lekarzowi.")
        val t = template(e, r) ?: return QtOutcome.NotMeasured(null, "few", "Za mało zwykłych uderzeń do pomiaru QT",
            "Pomiar wymaga co najmniej $MIN_BEATS czystych uderzeń o zwykłym rytmie (bez przedwczesnych i bez zakłóceń). Powtórz zapis w spokoju.")
        val (a, why) = auto(t)
        val q = e.qtOnMs; val te = e.qtEndMs
        val manual = if (q != null && te != null && manualValid(t, q, te))
            QtMeasure(q.toDouble(), a?.tPeakMs, te.toDouble(), t.rrMs, manual = true, uncertaintyMs = null, tAmpMv = a?.tAmpMv) else null
        val m = manual ?: a ?: return QtOutcome.NotMeasured(t, why!!.first, why.second, why.third)
        val flags = ArrayList<EcgFlag>()
        flags.add(levelFlag(m))
        if (manual != null && a == null) flags.add(EcgFlag("qt_manual_weak", "Znaczniki ustawione ręcznie na trudnym zapisie",
            "Aplikacja nie zaproponowała pomiaru (${why?.second?.replaceFirstChar { it.lowercase() } ?: "brak propozycji"}), więc wynik zależy wyłącznie od ustawienia znaczników i może być mniej dokładny.", EcgSeverity.Info))
        riseFlag(m.qtcF, previousQtc)?.let { flags.add(it) }
        return QtOutcome.Measured(t, m, a, flags)
    }

    /**
     * Historia QTc zapisów jednej osoby: wynik każdego zapisu (bez porównań) liczony najwyżej raz. Raporty, CSV i tekst dla AI oceniają wszystkie
     * zapisy, więc bez tego każdy zapis liczyłby od nowa analizę wcześniejszych (przy wielu zapisach bez wyniku: kwadratowo wiele analiz).
     */
    class QtHistory(ecgs: List<Ecg>) {
        private val sorted = ecgs.sortedWith(compareByDescending<Ecg> { it.date }.thenByDescending { it.time })
        private val memo = HashMap<String, Double?>()

        /** QTc (Fridericia) zapisu bez porównań; null, gdy zapis nie daje wyniku. */
        fun qtc(e: Ecg): Double? {
            if (memo.containsKey(e.id)) return memo[e.id]
            val v = (evaluate(e) as? QtOutcome.Measured)?.m?.qtcF
            memo[e.id] = v
            return v
        }

        /** QTc z ostatnich 5 zapisów sprzed [e] (bez niego samego), które dały wynik. */
        fun previous(e: Ecg): List<Double> =
            sorted.asSequence().filter { it.id != e.id && (it.date < e.date || (it.date == e.date && it.time < e.time)) }.mapNotNull { qtc(it) }.take(5).toList()
    }

    /** QTc (Fridericia) z ostatnich 5 zapisów tej osoby sprzed [e] (bez niego samego), które dały wynik. */
    fun previousQtc(s: AppState, e: Ecg): List<Double> = QtHistory(s.ecgs).previous(e)

    /** Ocena z historią: porównanie z wcześniejszymi zapisami tej osoby ([previousQtc]). */
    fun evaluate(s: AppState, e: Ecg): QtOutcome = evaluate(e, history = QtHistory(s.ecgs))

    /** Ocena z historią liczoną raz dla wielu zapisów (raporty, CSV, tekst dla AI). */
    fun evaluate(e: Ecg, history: QtHistory): QtOutcome = evaluate(e, EcgAnalysis.analyze(e), history.previous(e))

    private fun pl2(v: Double) = "%.2f".format(java.util.Locale.ROOT, v).replace('.', ',')
    private fun ms(v: Double) = v.roundToInt()

    /** Opis wyniku w zdaniu do raportów, np. „QT 430 ms, QTc 426 ms (Fridericia; Bazett 424 ms), RR 1030 ms, niepewność ±10 ms”. */
    fun summary(m: QtMeasure): String =
        "QT ${ms(m.qtMs)} ms, QTc ${ms(m.qtcF)} ms (Fridericia; Bazett ${ms(m.qtcB)} ms), RR ${ms(m.rrMs)} ms, " +
            (if (m.manual) "znaczniki ustawione ręcznie przez pacjenta" else "pomiar automatyczny, niepewność ±${m.uncertaintyMs} ms")

    fun levelFlag(m: QtMeasure): EcgFlag {
        val c = ms(m.qtcF)
        val unc = m.uncertaintyMs ?: 0
        val q = if (m.manual) "ustawiony ręcznie" else "±$unc ms"
        return when {
            c >= HIGH_MS -> EcgFlag("qt_high", "QTc ok. $c ms: $HIGH_MS ms lub więcej",
                "Od tej wartości ryzyko groźnych zaburzeń rytmu wyraźnie rośnie. Pomiar z zegarka ($q) może być zawyżony, ale nie czekaj z tym do zwykłej wizyty: " +
                    "w ciągu 1–2 dni skontaktuj się z lekarzem (rodzinnym albo nocną i świąteczną opieką zdrowotną), pokaż ten zapis i poproś o EKG w gabinecie oraz badanie potasu i magnezu. " +
                    "Zabierz listę wszystkich leków, także bez recepty i suplementów (raport z aplikacji). Nie odstawiaj leków samodzielnie. Jeśli zasłabniesz, zemdlejesz albo poczujesz silne kołatanie serca, dzwoń pod 112.",
                EcgSeverity.Attention)
            c >= BORDER_MS -> EcgFlag("qt_border", "QTc ok. $c ms: powyżej $BORDER_MS ms",
                "To więcej, niż zwykle przyjmuje się za górną granicę (450 ms u mężczyzn, 460 ms u kobiet). Pomiar z zegarka jest orientacyjny ($q), dlatego: " +
                    "1) powtórz zapis w spokoju, siedząc; 2) pokaż wynik lekarzowi przy najbliższej wizycie i zapytaj o pełne EKG; " +
                    "3) powiedz lekarzowi lub farmaceucie o wszystkich lekach, także bez recepty i suplementach, bo część z nich może wydłużać QT. Nie odstawiaj leków samodzielnie. " +
                    "Jeśli dobrze się czujesz, nie trzeba jechać na SOR; przy omdleniu lub silnym kołataniu serca dzwoń pod 112.",
                EcgSeverity.Attention)
            !m.manual && c + unc >= BORDER_MS -> EcgFlag("qt_near", "QTc ok. $c ms: blisko progu $BORDER_MS ms",
                "Wynik mieści się poniżej progu wydłużenia, ale przy dokładności pomiaru ($q) może go przekraczać. Pokaż ten zapis lekarzowi przy najbliższej wizycie, zwłaszcza jeśli bierzesz leki, które mogą wydłużać QT.",
                EcgSeverity.Info)
            else -> EcgFlag("qt_ok", "QTc ok. $c ms: poniżej progu $BORDER_MS ms",
                "W tym pomiarze ($q) QTc nie przekracza wartości, od której QT uznaje się za wydłużony. Zegarek ma jedno odprowadzenie, więc to nie wyklucza problemu: jeśli bierzesz leki, które mogą wydłużać QT, lekarz może zlecić pełne EKG.",
                EcgSeverity.Info)
        }
    }

    /** Wzrost QTc o co najmniej [RISE_MS] względem mediany wcześniejszych pomiarów (null, gdy brak wcześniejszych albo wzrostu). */
    fun riseFlag(qtc: Double, previous: List<Double>): EcgFlag? {
        if (previous.isEmpty()) return null
        val base = median(previous)
        val d = (qtc - base).roundToInt()
        if (d < RISE_MS) return null
        return EcgFlag("qt_rise", "QTc wyższy o $d ms niż we wcześniejszych zapisach",
            "Wcześniej QTc wynosił zwykle ok. ${base.roundToInt()} ms. Taki wzrost lekarze obserwują m.in. po włączeniu leków wydłużających QT albo przy niskim potasie lub magnezie. " +
                "Najpierw powtórz zapis w spokoju (pomiar z zegarka ma błąd). Jeśli wynik się utrzyma, a od tamtej pory zaczęto, zmieniono lub dołożono lek, pokaż oba zapisy lekarzowi lub farmaceucie. Nie odstawiaj leków samodzielnie.",
            EcgSeverity.Attention)
    }
}
