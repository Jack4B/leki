package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * „Najważniejsze liczby” na początku tekstu dla AI: zgodność z planem, ciśnienie, leki doraźne, zapas, terminy i wyniki poza zakresem,
 * policzone przez aplikację, z porównaniem do poprzedniego okresu tej samej długości (gdy są z niego dane). Dzięki temu model nie musi
 * przeliczać tabel (w czym łatwo o błąd) i może od razu wyciągać wnioski. Same liczby i opisy, bez ocen klinicznych.
 */
object AiFacts {
    /** Poprzedni okres tej samej długości, kończący się dzień przed [per]. */
    fun previous(per: Period): Period {
        val len = ChronoUnit.DAYS.between(per.from, per.to) + 1
        return Period(per.from.minusDays(len), per.from.minusDays(1))
    }

    private fun pct(a: Int, b: Int): Int = if (b <= 0) 0 else Math.round(a * 100.0 / b).toInt()

    private fun signed(n: Int, unit: String = ""): String = (if (n > 0) "+" else if (n < 0) "−" else "±") + Math.abs(n) + unit

    private data class Adh(val plan: Int, val taken: Int, val skipped: Int, val missing: Int, val late: Int)

    private fun adh(s: AppState, p: Period, today: LocalDate, nowMin: Int): Adh {
        val rows = s.adherence(p.from, p.to, today, nowMin)
        return Adh(rows.sumOf { it.plan }, rows.sumOf { it.taken }, rows.sumOf { it.skipped }, rows.sumOf { it.missing }, rows.sumOf { it.late })
    }

    fun lines(s: AppState, per: Period, today: LocalDate, now: LocalDateTime, a: AiParts = s.settings.effectiveAi()): List<String> {
        val c = s.settings
        val out = ArrayList<String>()
        val prev = previous(per)
        val prevTxt = "poprzednie ${ChronoUnit.DAYS.between(prev.from, prev.to) + 1} dni (${plDate(prev.from)} – ${plDate(prev.to)})"
        if (a.adherence) {
            val nowMin = now.toLocalTime().minutes
            val cur = adh(s, per, today, nowMin)
            if (cur.plan > 0) {
                var t = "Zgodność z planem: odhaczono ${pct(cur.taken, cur.plan)}% zaplanowanych dawek (${cur.taken} z ${cur.plan}); pominięte świadomie: ${cur.skipped}, bez odhaczenia: ${cur.missing}" +
                    (if (c.lateMin > 0) ", spóźnione ponad ${c.lateMin} min: ${cur.late}" else "") + "."
                val p = adh(s, prev, today, nowMin)
                if (p.plan > 0) t += " Dla porównania $prevTxt: ${pct(p.taken, p.plan)}% (${signed(pct(cur.taken, cur.plan) - pct(p.taken, p.plan), " p.p.")})."
                out.add(t)
            }
            val prn = dayList(per.from, per.to).flatMap { d -> s.day(d).prn }
            if (prn.isNotEmpty()) {
                val by = prn.groupingBy { it.medId }.eachCount().entries.sortedByDescending { it.value }
                out.add("Leki doraźne: ${prn.size} ${plN(prn.size, "przyjęcie", "przyjęcia", "przyjęć")} w okresie (" + by.joinToString(", ") { (id, n) -> (s.med(id)?.name ?: id) + ": $n" } + ").")
            }
        }
        if (a.bp) {
            fun inP(p: Period) = s.bp.filter { it.date >= p.from && it.date <= p.to }
            val cur = inP(per)
            if (cur.isNotEmpty()) {
                val st = bpStats(cur)
                val hi = cur.count { it.sys >= c.hiSys || it.dia >= c.hiDia }
                var t = "Ciśnienie: średnio ${st.s}/${st.d} mmHg z ${st.n} ${plN(st.n, "pomiaru", "pomiarów", "pomiarów")}; na progu ${c.hiSys}/${c.hiDia} lub powyżej: $hi (${pct(hi, cur.size)}%)."
                val pl = inP(prev)
                if (pl.isNotEmpty()) {
                    val ps = bpStats(pl)
                    t += " Dla porównania $prevTxt: ${ps.s}/${ps.d} mmHg z ${ps.n} ${plN(ps.n, "pomiaru", "pomiarów", "pomiarów")} (zmiana ${signed((st.s ?: 0) - (ps.s ?: 0))}/${signed((st.d ?: 0) - (ps.d ?: 0))} mmHg)."
                }
                out.add(t)
            }
        }
        if (a.meds) {
            val low = s.lowStock(today)
            if (low.isNotEmpty()) out.add("Zapas: " + low.joinToString("; ") { (m, f) -> m.name + ": " + stockText(f, m.unit) } + ".")
            val exp = s.expiryAlerts(today)
            if (exp.isNotEmpty()) out.add("Terminy: " + exp.joinToString("; ") { it.med.name + ": " + expiryText(it) } + ".")
        }
        if (a.labs) {
            val withData = s.markers.mapNotNull { m -> s.labsOf(m.id, per.to).lastOrNull()?.let { m to it } }
            val outOf = withData.filter { (m, l) -> labFlag(l, m).isNotEmpty() }
            if (withData.isNotEmpty()) out.add("Wyniki badań: ostatni wynik poza zakresem odniesienia w ${outOf.size} z ${withData.size} ${plN(withData.size, "parametru", "parametrów", "parametrów")}" +
                (if (outOf.isNotEmpty()) " (" + outOf.joinToString(", ") { (m, l) -> m.name + " " + labFlag(l, m) + ", " + plDate(l.date) } + ")" else "") + ".")
        }
        return out
    }
}
