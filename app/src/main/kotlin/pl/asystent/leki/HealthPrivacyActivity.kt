package pl.asystent.leki

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.asystent.leki.core.ThemeMode
import pl.asystent.leki.ui.BodyText
import pl.asystent.leki.ui.LekiButton
import pl.asystent.leki.ui.LekiTheme
import pl.asystent.leki.ui.pal

/**
 * Wyjaśnienie dostępu do Health Connect (tętno z zegarka). Health Connect otwiera ten ekran z okna zgody i z ustawień uprawnień;
 * bez niego system nie pokazuje aplikacji okna zgody. Ekran nie czyta żadnych danych.
 */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LekiTheme(ThemeMode.Auto) {
                Column(
                    Modifier.fillMaxSize().background(pal.bg).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Tętno z zegarka: po co aplikacja o nie prosi", style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                    BodyText("Asystent leków odczytuje z Health Connect tylko tętno, tętno spoczynkowe, saturację (SpO₂), zmienność rytmu serca (HRV) i częstość oddechu, które zapisują tam aplikacje zegarków (np. OHealth, Garmin Connect). Robi to tylko w widoku „Dane z zegarka” (kafelek na ekranie Ciśnienia): po dotknięciu „Pobierz” albo przy otwarciu widoku, gdy zgoda już jest.")
                    BodyText("Z odczytów powstają dzienne podsumowania (najniższa, średnia i najwyższa wartość, tętno spoczynkowe, liczba odczytów saturacji poniżej 90%), widoczne w aplikacji, w raporcie dla lekarza i w tekście dla AI, jeśli je przygotujesz. Aplikacja nic nie zapisuje do Health Connect i nie ocenia danych.")
                    BodyText("Dane zostają na tym telefonie i w kopiach zapasowych, które robisz sam. Aplikacja nie ma dostępu do internetu, nie ma kont ani analityki.")
                    BodyText("Dostęp cofniesz w każdej chwili: Ustawienia telefonu → Health Connect → Uprawnienia aplikacji → Asystent leków. Pobrane podsumowania zostają w aplikacji, dopóki ich nie usuniesz.")
                    LekiButton("Zamknij", { finish() }, Modifier.fillMaxWidth().padding(top = 8.dp), primary = true)
                }
            }
        }
    }
}
