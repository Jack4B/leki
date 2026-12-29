package pl.asystent.leki.core

import java.time.LocalDate
import java.time.LocalTime

/** Pora dnia, np. Śniadanie 08:00. Kolejność pór wyznacza godzina. */
data class Slot(val id: String, val name: String, val time: LocalTime)

/** Dawkowanie obowiązujące od dnia [from]. [dow]: 0 = niedziela, 1 = poniedziałek … 6 = sobota (jak w pliku kopii). */
data class Phase(val from: LocalDate, val doses: Map<String, Double>, val dow: List<Int>)

data class Med(
    val id: String,
    val name: String,
    val substance: String = "",
    val note: String = "",
    val unit: String = "tabl.",
    val timerMin: Int = 0,
    val mmol: Double = 0.0,
    val end: LocalDate? = null,
    val phases: List<Phase>,
    /** Zapas: stan z początku dnia [stockDate] w jednostkach leku (patrz Stock.kt); null = zapasu nie śledzimy. */
    val stock: Double? = null,
    val stockDate: LocalDate? = null,
    /** Wyróżnia lek na ciśnienie na górze powiązań ±60 min przy pomiarach ciśnienia. */
    val bpRelated: Boolean = false,
    /** Lek doraźny („w razie potrzeby”): nie ma stałych pór dnia ani nie liczy się jako pominięta dawka w planie. */
    val prn: Boolean = false,
    /** Domyślna jednorazowa dawka leku doraźnego (w [unit]). */
    val prnDose: Double = 1.0,
    /** Termin ważności opakowania w użyciu (z pudełka); null = nie podano. Patrz Expiry.kt. */
    val expires: LocalDate? = null,
    /** Do kiedy można zrealizować receptę na ten lek; null = nie podano. */
    val rxUntil: LocalDate? = null,
    /** Zapas liczony do zera kończy lek (np. kuracja albo witamina „do wyczerpania”). Domyślnie wyłączone: pomyłka w zapasie nie może po cichu ukryć leku. */
    val stopEmpty: Boolean = false,
    /** Dzień ostatniej dawki leku z [stopEmpty], którego zapas się skończył. Ustawia go i czyści wyłącznie [syncEmptied]; osobno od [end], żeby nie zgubić daty z planu. */
    val emptyOn: LocalDate? = null,
) {
    /** Ostatni dzień przyjmowania: data zakończenia albo dzień, w którym skończył się zapas (co wcześniejsze); null = bez końca. */
    val lastDay: LocalDate? get() = if (end != null && emptyOn != null) minOf(end, emptyOn) else end ?: emptyOn
}

data class Event(
    val id: String,
    val date: LocalDate,
    val title: String,
    val note: String = "",
    val field: String = "",
    val marker: String = "",
)

data class Marker(
    val id: String,
    val name: String,
    val unit: String = "",
    val lo: Double? = null,
    val hi: Double? = null,
    val grp: String = "",
    /** Przypięty parametr jest na górze listy Badania → Przegląd. */
    val pin: Boolean = false,
)

/** [lo] i [hi] to opcjonalny zakres odniesienia podany przy tym wyniku (laboratoria i wiek zmieniają normy); gdy ich nie ma, obowiązuje zakres parametru. */
data class Lab(val id: String, val date: LocalDate, val marker: String, val value: Double, val note: String = "", val lo: Double? = null, val hi: Double? = null)

data class Skipped(val reason: String, val note: String = "")

/** Jedno przyjęcie leku doraźnego („w razie potrzeby”) zapisane w danym dniu. */
data class PrnDose(
    val id: String,
    val medId: String,
    val time: LocalTime,
    val dose: Double = 1.0,
    val note: String = "",
)

data class DayRec(
    val taken: Set<String> = emptySet(),
    val times: Map<String, LocalTime> = emptyMap(),
    val skipped: Map<String, Skipped> = emptyMap(),
    val water: Int = 0,
    val note: String = "",
    val results: Map<String, String> = emptyMap(),
    val prn: List<PrnDose> = emptyList(),
) {
    val isBlank get() = taken.isEmpty() && skipped.isEmpty() && water == 0 && note.isBlank() && results.isEmpty() && prn.isEmpty()
}

data class Bp(
    val id: String,
    val date: LocalDate,
    val time: LocalTime,
    val sys: Int,
    val dia: Int,
    val pulse: Int? = null,
    val ctx: String = "inne",
    val note: String = "",
    val source: String = "ręczny",
    val map: Int? = null,
    val unit: String = "mmHg",
    val deviceId: String = "",
    val deviceUser: Int? = null,
    val statusRaw: Int? = null,
    val clockNotSet: Boolean = false,
    val zoneId: String = "",
    val rawHex: String = "",
    val originKey: String = "",
) {
    /** Bit 0 statusu z urządzenia Braun: sygnalizacja nieregularnego rytmu serca (nie diagnoza). */
    val irregularHeartbeat: Boolean get() = ((statusRaw ?: 0) and 0x0001) != 0
}

data class ReportParts(
    val bp: Boolean = true,
    val labs: Boolean = true,
    val labsPeriod: Boolean = false,
    val meds: Boolean = true,
    val plan: Boolean = true,
    val events: Boolean = true,
    /** Czy dołączyć do raportu wklejoną analizę AI. */
    val analysis: Boolean = true,
    /** Czy dołączyć zapisy EKG z zegarka z wybranego okresu. */
    val ecg: Boolean = true,
    /** Czy dołączyć opisowe podsumowanie z dziennika cyklu (tylko gdy moduł ma dane; domyślnie wyłączone). */
    val cykl: Boolean = false,
    /** Id wybranej analizy; puste = najnowsza. */
    val analysisId: String = "",
    /** Wybrane zapisy EKG do raportów (dla lekarza i dla AI); null = automatycznie najnowsze z okresu (patrz [EcgSelection]). */
    val ecgIds: List<String>? = null,
    /** Czy dołączyć badania opisowe i obrazowe (opis, wnioski, zdjęcia); które, patrz [StudySelection]. Domyślnie wyłączone (wrażliwe i rzadko potrzebne w każdym raporcie). */
    val studies: Boolean = false,
    /** Wybrane badania opisowe i obrazowe do raportów (dla lekarza i dla AI); null = automatycznie najnowsze z okresu. */
    val studyIds: List<String>? = null,
    /** Co z badań opisowych i obrazowych trafia do raportu dla lekarza: komplet, sam tekst albo same zdjęcia (tekst dla AI nigdy nie ma zdjęć). */
    val studyParts: StudyParts = StudyParts.All,
    /** Pierwsza strona „w skrócie” raportu dla lekarza ([ReportSummary]). */
    val summary: Boolean = true,
    /** Układ oszczędny ([ReportCompact]); false = pełny, z każdym pomiarem i wykresem każdego badania. */
    val compact: Boolean = true,
) {
    val any get() = bp || labs || meds || plan || events || analysis || ecg || cykl || studies
}

/**
 * Analiza (np. wygenerowana przez AI) wklejona przez użytkownika jako uzupełnienie raportu dla lekarza.
 * [excluded]: nagłówki sekcji, które nie wchodzą do raportu (skracanie długiej analizy).
 */
data class Analysis(val id: String, val date: LocalDate, val title: String, val text: String, val excluded: List<String> = emptyList())

data class AiParts(
    val meds: Boolean = true,
    val history: Boolean = true,
    val adherence: Boolean = true,
    val bp: Boolean = true,
    val labs: Boolean = true,
    val events: Boolean = true,
    val notes: Boolean = true,
    /** Czy dołączyć zapisy EKG z zegarka (wskaźniki i odstępy RR, bez surowego przebiegu). */
    val ecg: Boolean = true,
    /** Czy dołączyć opisowe podsumowanie z dziennika cyklu (domyślnie wyłączone). */
    val cykl: Boolean = false,
    val name: Boolean = false,
    /** Czy dołączyć opisy badań opisowych i obrazowych (bez zdjęć, tylko tekst; wybór jak w raporcie dla lekarza). Domyślnie wyłączone. */
    val studies: Boolean = false,
    /** Czy dołączyć wiek, masę ciała i wzrost z Ustawień (gdy podane); patrz [BodyInfo]. */
    val profile: Boolean = true,
    val context: String = "",
    /** Szczegółowość odpowiedzi, o którą prosi polecenie: 0 = krótko (ok. 350 słów), 1 = szczegółowo (ok. 1000 słów). */
    val detail: Int = 1,
)

enum class ThemeMode(val id: String) { Auto("auto"), Light("light"), Dark("dark") }

data class Settings(
    val rp: ReportParts = ReportParts(),
    val ai: AiParts = AiParts(),
    val lateMin: Int = 60,
    val waterGoal: Int = 10,
    val glassMl: Int = 250,
    val hiSys: Int = 135,
    val hiDia: Int = 85,
    val loSys: Int = 90,
    val loDia: Int = 60,
    val theme: ThemeMode = ThemeMode.Auto,
    /** Kolory interfejsu z tapety telefonu (Material You, Android 12+) zamiast palety Kobalt; raporty zostają w palecie Kobalt. */
    val dynamicColor: Boolean = false,
    /** Kolor przewodni interfejsu, gdy kolory nie są z tapety. */
    val accent: Accent = Accent.Kobalt,
    /** Szkło: przezroczystość w procentach (0 = bez szkła) i siła rozmycia w dp; granice w [Look]. */
    val glassClear: Int = Look.CLEAR_DEFAULT,
    val glassBlur: Int = Look.BLUR_DEFAULT,
    val reportNote: String = "",
    val remindOn: Boolean = false,
    val remindLead: Int = 0,
    /** Ostrzeżenie o kończącym się zapasie leku, gdy starczy na tyle dni lub mniej (0 = wyłączone). */
    val stockWarnDays: Int = 7,
    /** Przypomnienie o kopii zapasowej, gdy ostatnia jest starsza niż tyle dni (0 = wyłączone). */
    val backupRemindDays: Int = 30,
    /** Ostrzeżenie o terminie ważności opakowania i recepty, gdy zostało tyle dni lub mniej (0 = wyłączone). */
    val expiryWarnDays: Int = 14,
    /** Raporty w wersji do druku czarno-białego (drukarka laserowa): bez kolorów i teł, różnice tylko kształtem i kreską. */
    val printBw: Boolean = false,
    /** Moduł „Cykl” (dziennik cyklu) jest opcjonalny: domyślnie ukryty, dane zostają po jego ukryciu. */
    val cyklOn: Boolean = false,
    /** Dziennik cyklu wspólny z inną osobą: jej identyfikator w aplikacji (w pliku kopii: „#numer” osoby); puste = własny dziennik. */
    val cyklFrom: String = "",
    /** Zakładka „Ciśnienie” jest widoczna (osoba, która nie mierzy ciśnienia, może ją ukryć; dane zostają). */
    val bpOn: Boolean = true,
    /** Karta ciśnieniomierza Bluetooth (Braun BUA6350) na ekranie Ciśnienia: domyślnie ukryta, do włączenia w Ustawieniach. */
    val bpBleOn: Boolean = false,
    /** Karta „Tętno z zegarka” (odczyt z Health Connect) na ekranie Ciśnienia: domyślnie ukryta, do włączenia w Ustawieniach. */
    val hrOn: Boolean = false,
    /** Zakładka „Badania” (wyniki i EKG) jest widoczna. */
    val labsOn: Boolean = true,
    /** Rok urodzenia osoby (0 = nie podano); wiek liczy się na dzień raportu, więc nie wymaga aktualizacji. */
    val birthYear: Int = 0,
    /** Masa ciała w kg (0 = nie podano). */
    val weightKg: Double = 0.0,
    /** Wzrost w cm (0 = nie podano). */
    val heightCm: Int = 0,
) {
    /** Części raportu dla lekarza z uwzględnieniem ukrytych modułów: ukryty moduł nie trafia do raportu, nawet jeśli pigułka była włączona. */
    fun effectiveRp(): ReportParts = rp.copy(bp = rp.bp && bpOn, labs = rp.labs && labsOn, labsPeriod = rp.labsPeriod && labsOn, ecg = rp.ecg && labsOn, studies = rp.studies && labsOn, cykl = rp.cykl && cyklOn)
    /** To samo dla tekstu dla AI. */
    fun effectiveAi(): AiParts = ai.copy(bp = ai.bp && bpOn, labs = ai.labs && labsOn, ecg = ai.ecg && labsOn, studies = ai.studies && labsOn, cykl = ai.cykl && cyklOn)
}

data class AppState(
    val patient: String = "",
    val created: LocalDate = LocalDate.now(),
    val lastBackup: LocalDate? = null,
    val settings: Settings = Settings(),
    val rules: String = "",
    val slots: List<Slot> = Defaults.slots(),
    val meds: List<Med> = emptyList(),
    val events: List<Event> = emptyList(),
    val markers: List<Marker> = Defaults.markers(),
    val labs: List<Lab> = emptyList(),
    val days: Map<LocalDate, DayRec> = emptyMap(),
    val bp: List<Bp> = emptyList(),
    val analyses: List<Analysis> = emptyList(),
    val ecgs: List<Ecg> = emptyList(),
    /** Badania opisowe i obrazowe (opis, wnioski, zdjęcia); patrz [Study]. */
    val studies: List<Study> = emptyList(),
    /** Koniec odliczania po dawce, czas w milisekundach od 1970 (0 = brak). */
    val timerEnd: Long = 0,
    val timerMed: String = "",
    val timerNote: String = "",
    /** Baza modułu „Cykl” (dane zdrowotne, tylko na tym urządzeniu i w kopii zapasowej). */
    val cykl: CyklData = CyklData(),
    /** Dzienne podsumowania tętna z zegarka (Health Connect); patrz [HrDay]. */
    val hr: List<HrDay> = emptyList(),
    /** Dzienne podsumowania innych parametrów z zegarka (saturacja, HRV, częstość oddechu); patrz [VitalDay]. */
    val vitals: List<VitalDay> = emptyList(),
    /** Źródła danych z zegarka (nazwy pakietów) usunięte przez osobę: kolejne pobranie z Health Connect je pomija (np. odinstalowana aplikacja). */
    val watchIgnored: List<String> = emptyList(),
) {
    fun day(d: LocalDate): DayRec = days[d] ?: DayRec()
    fun med(id: String): Med? = meds.firstOrNull { it.id == id }
    fun slot(id: String): Slot? = slots.firstOrNull { it.id == id }
    fun marker(id: String): Marker? = markers.firstOrNull { it.id == id }
    fun event(id: String): Event? = events.firstOrNull { it.id == id }
    fun sortedSlots(): List<Slot> = slots.sortedBy { it.time }
    fun ecg(id: String): Ecg? = ecgs.firstOrNull { it.id == id }
    fun study(id: String): Study? = studies.firstOrNull { it.id == id }
    fun analysis(id: String): Analysis? = analyses.firstOrNull { it.id == id }
    /** Analiza do raportu: wybrana, a gdy nie ma wyboru, najnowsza. */
    fun reportAnalysis(): Analysis? = analysis(settings.rp.analysisId) ?: analyses.maxByOrNull { it.date }

    inline fun updateDay(d: LocalDate, f: (DayRec) -> DayRec): AppState {
        val n = f(day(d))
        return copy(days = if (n.isBlank) days - d else days + (d to n)).syncEmptied()
    }
}

object Defaults {
    fun slots() = listOf(
        Slot("morning", "Śniadanie", LocalTime.of(8, 0)),
        Slot("lunch", "Obiad", LocalTime.of(14, 30)),
        Slot("dinner", "Kolacja", LocalTime.of(19, 0)),
        Slot("night", "Przed snem", LocalTime.of(22, 0)),
    )

    fun markers() = listOf(
        Marker("potas", "Potas", "mmol/l", 3.5, 5.1, "Elektrolity"),
        Marker("sod", "Sód", "mmol/l", 136.0, 145.0, "Elektrolity"),
        Marker("magnez", "Magnez", "mmol/l", 0.7, 1.1, "Elektrolity"),
        // zakresy kreatyniny i kwasu moczowego zależą od płci i laboratorium, więc nie ma domyślnych: wpisz je z wyniku
        Marker("kreatynina", "Kreatynina", "mg/dl", null, null, "Nerki i metabolizm"),
        Marker("moczowy", "Kwas moczowy", "mg/dl", null, null, "Nerki i metabolizm"),
    )

    /** Grupy znanych parametrów (także z plików wyników przygotowanych w innych narzędziach). */
    val groupOf: Map<String, String> = mapOf(
        "potas" to "Elektrolity", "sod" to "Elektrolity", "magnez" to "Elektrolity",
        "kreatynina" to "Nerki i metabolizm", "moczowy" to "Nerki i metabolizm", "glukoza" to "Nerki i metabolizm",
        "leukocyty" to "Morfologia", "erytrocyty" to "Morfologia", "hemoglobina" to "Morfologia", "hematokryt" to "Morfologia", "plytki" to "Morfologia",
        "chol" to "Lipidy", "hdl" to "Lipidy", "ldl" to "Lipidy", "tg" to "Lipidy",
        "alt" to "Wątroba i tarczyca", "ast" to "Wątroba i tarczyca", "ggtp" to "Wątroba i tarczyca", "tsh" to "Wątroba i tarczyca",
        "ob" to "Stan zapalny i inne", "crp" to "Stan zapalny i inne", "zelazo" to "Stan zapalny i inne", "psa" to "Stan zapalny i inne",
    )

    val groupOrder = listOf("Elektrolity", "Nerki i metabolizm", "Morfologia", "Lipidy", "Wątroba i tarczyca", "Stan zapalny i inne")

    val allDow = listOf(0, 1, 2, 3, 4, 5, 6)
    /** Kolejność dni w interfejsie: poniedziałek … niedziela. */
    val dowOrder = listOf(1, 2, 3, 4, 5, 6, 0)
}
