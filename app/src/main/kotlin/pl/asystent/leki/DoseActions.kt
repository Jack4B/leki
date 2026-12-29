package pl.asystent.leki

import pl.asystent.leki.core.clearTimer
import pl.asystent.leki.core.markSlot
import pl.asystent.leki.core.openDoses
import pl.asystent.leki.core.unmarkDoses
import java.time.LocalDate
import java.time.LocalDateTime

/** Odhaczanie poza ekranem aplikacji (powiadomienie, widżet): jedna droga zapisu, żeby oba miejsca działały tak samo. Wywoływać poza wątkiem głównym. */
object DoseActions {
    /** Odhacza wszystkie otwarte dawki pory i od razu zapisuje (proces może zostać zabity zaraz potem). [onTime]: godzina z planu zamiast bieżącej. Zwraca klucze odhaczonych dawek. */
    fun take(store: Store, pid: String, date: LocalDate, slot: String, onTime: Boolean = false): List<String> {
        if (store.readOnly) return emptyList()
        val keys = (store.profileState(pid) ?: return emptyList()).openDoses(date, slot).map { it.key }
        if (keys.isEmpty()) return keys
        store.updateProfile(pid) { it.markSlot(date, slot, LocalDate.now(), LocalDateTime.now(), onTime) }
        store.flush()
        return keys
    }

    fun undo(store: Store, pid: String, date: LocalDate, keys: List<String>) {
        if (store.readOnly || keys.isEmpty()) return
        store.updateProfile(pid) { st ->
            // stoper po cofniętej dawce też gasimy (tylko wtedy, gdy odlicza właśnie ten lek)
            val timerMeds = keys.mapNotNull { k -> st.med(k.substringBefore('|'))?.takeIf { it.timerMin > 0 }?.name }
            val r = st.unmarkDoses(date, keys)
            if (st.timerMed in timerMeds) r.clearTimer() else r
        }
        store.flush()
    }
}
