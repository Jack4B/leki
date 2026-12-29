package pl.asystent.leki.core

import java.time.LocalDate

/**
 * Karta „Do załatwienia” na ekranie Leki (etap 2 planu wyglądu): w jednym miejscu spóźnione dawki z dzisiejszego planu, kończący się zapas,
 * terminy ważności opakowań i recept oraz kopia zapasowa, każda sprawa z jedną akcją w aplikacji. Najpierw pilne, potem w kolejności rodzajów.
 */
enum class TodoKind { LateDoses, Stock, Expiry, Backup }

data class TodoItem(
    val kind: TodoKind,
    val title: String,
    val detail: String,
    /** Wyróżnione: spóźnione dawki, krytycznie mały zapas, termin, który minął albo mija dziś. */
    val urgent: Boolean,
    val medId: String? = null,
    val slotId: String? = null,
    /** Liczba spóźnionych dawek w porze ([TodoKind.LateDoses]). */
    val count: Int = 0,
    /** Zapas policzony do zera ([TodoKind.Stock]): obok uzupełnienia można od razu zakończyć lek. */
    val empty: Boolean = false,
)

/** Sprawy do załatwienia na dzień [today] o minucie doby [nowMinutes]. Pora jest spóźniona, gdy minęło więcej niż [Settings.lateMin] minut. */
fun AppState.todoItems(today: LocalDate, nowMinutes: Int): List<TodoItem> {
    val out = ArrayList<TodoItem>()
    val lateMin = settings.lateMin
    if (lateMin > 0) {
        val rec = day(today)
        val items = scheduleFor(today)
        for (sl in sortedSlots()) {
            if (nowMinutes <= sl.time.minutes + lateMin) continue
            val open = items.filter { it.slot.id == sl.id && it.key !in rec.taken && it.key !in rec.skipped }
            if (open.isEmpty()) continue
            out.add(TodoItem(
                TodoKind.LateDoses, "Spóźnione: ${sl.name} (${sl.time.hhmm()})",
                open.joinToString(", ") { it.med.name + " " + num(it.dose) + " " + it.med.unit }, urgent = true, slotId = sl.id, count = open.size,
            ))
        }
    }
    for ((m, f) in lowStock(today)) {
        if (f.left <= 1e-9) {
            out.add(TodoItem(TodoKind.Stock, "Skończył się: ${m.name}", "W zapisie jest 0 ${m.unit}, wpisz nowe opakowanie albo zakończ lek.", urgent = true, medId = m.id, empty = true))
            continue
        }
        out.add(TodoItem(TodoKind.Stock, "Kończy się: ${m.name}", stockText(f, m.unit).replaceFirstChar { it.uppercase() }, urgent = stockLevel(f, settings.stockWarnDays) == StockLevel.Critical, medId = m.id))
    }
    for (a in expiryAlerts(today)) {
        out.add(TodoItem(TodoKind.Expiry, a.med.name, expiryText(a).replaceFirstChar { it.uppercase() }, urgent = a.daysLeft <= 0, medId = a.med.id))
    }
    needBackup(today)?.let { out.add(TodoItem(TodoKind.Backup, "Kopia zapasowa", "Ostatnia kopia: $it. Dane są tylko w tym telefonie.", urgent = false)) }
    return out.sortedWith(compareBy<TodoItem> { !it.urgent }.thenBy { it.kind.ordinal })
}
