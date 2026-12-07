package pl.asystent.leki.core

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.abs

/**
 * Dawka leku przyjęta w oknie [BpMedLink.WINDOW] względem pomiaru ciśnienia.
 * [deltaMinutes] < 0 oznacza dawkę przyjętą przed pomiarem, > 0 po pomiarze.
 */
data class LinkedDose(
    val medId: String,
    val medName: String,
    val slotId: String,
    val takenDate: LocalDate,
    val takenTime: LocalTime,
    val deltaMinutes: Long,
    val bpRelated: Boolean,
) {
    fun shortLabel(): String = when {
        deltaMinutes == 0L -> "$medName (${takenTime.hhmm()})"
        deltaMinutes < 0L -> "$medName (${-deltaMinutes} min przed)"
        else -> "$medName ($deltaMinutes min po)"
    }
}

/** Powiązanie pomiaru ciśnienia z odhaczonymi dawkami leków (`DayRec.times`) w oknie ±60 min. */
object BpMedLink {
    const val WINDOW_MINUTES = 60L
    val WINDOW: Duration = Duration.ofMinutes(WINDOW_MINUTES)

    fun find(state: AppState, bp: Bp, window: Duration = WINDOW): List<LinkedDose> {
        val bpDt = LocalDateTime.of(bp.date, bp.time)
        val maxMin = window.toMinutes()
        val out = mutableListOf<LinkedDose>()
        val candidateDays = listOf(bp.date.minusDays(1), bp.date, bp.date.plusDays(1))
        for (d in candidateDays) {
            val rec = state.days[d] ?: continue
            for (key in state.plannedTaken(d)) {
                val takenTime = rec.times[key] ?: continue
                val sep = key.indexOf('|')
                if (sep <= 0) continue
                val medId = key.substring(0, sep)
                val slotId = key.substring(sep + 1)
                val med = state.med(medId) ?: continue
                // Dawka z pory wieczornej/nocnej (>=18:00) odhaczona po północy (<06:00) dotyczy w rzeczywistości dnia d+1 (jak w Stats.doseOffset).
                val slot = state.slot(slotId)
                val effectiveDate = if (slot != null && slot.time.hour >= 18 && takenTime.hour < 6) d.plusDays(1) else d
                val takenDt = LocalDateTime.of(effectiveDate, takenTime)
                val delta = Duration.between(bpDt, takenDt).toMinutes()
                if (abs(delta) <= maxMin) {
                    out.add(
                        LinkedDose(
                            medId = med.id,
                            medName = med.name,
                            slotId = slotId,
                            takenDate = effectiveDate,
                            takenTime = takenTime,
                            deltaMinutes = delta,
                            bpRelated = med.bpRelated,
                        ),
                    )
                }
            }
            for (p in rec.prn) {
                val med = state.med(p.medId) ?: continue
                val takenDt = LocalDateTime.of(d, p.time)
                val delta = Duration.between(bpDt, takenDt).toMinutes()
                if (abs(delta) <= maxMin) {
                    out.add(
                        LinkedDose(
                            medId = med.id,
                            medName = "${med.name} (doraźnie)",
                            slotId = "prn:${p.id}",
                            takenDate = d,
                            takenTime = p.time,
                            deltaMinutes = delta,
                            bpRelated = med.bpRelated,
                        ),
                    )
                }
            }
        }
        return out.sortedWith(
            compareByDescending<LinkedDose> { it.bpRelated }
                .thenBy { abs(it.deltaMinutes) }
                .thenBy { it.deltaMinutes }
                .thenBy { it.medName.lowercase() }
                .thenBy { it.slotId },
        )
    }

    /** Zwięzły opis listy powiązanych dawek do wyświetlenia pod pomiarem ciśnienia (np. max 3 nazwy + reszta). */
    fun summaryText(doses: List<LinkedDose>, maxShown: Int = 3, windowMinutes: Long = WINDOW_MINUTES): String {
        if (doses.isEmpty()) return ""
        val head = doses.take(maxShown).joinToString(", ") { it.shortLabel() }
        val extra = doses.size - maxShown
        return if (extra > 0) "Dawki ±$windowMinutes min: $head i $extra więcej" else "Dawki ±$windowMinutes min: $head"
    }
}
