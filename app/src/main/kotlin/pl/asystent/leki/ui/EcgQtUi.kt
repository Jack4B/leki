package pl.asystent.leki.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.asystent.leki.core.AppState
import pl.asystent.leki.core.Ecg
import pl.asystent.leki.core.EcgAnalysis
import pl.asystent.leki.core.EcgFlag
import pl.asystent.leki.core.EcgQt
import pl.asystent.leki.core.EcgSeverity
import pl.asystent.leki.core.QtOutcome
import pl.asystent.leki.core.QtTemplate
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.roundToInt

/**
 * Karta „Odstęp QT (orientacyjnie)” w edytorze EKG: uśrednione uderzenie z przesuwanymi znacznikami (początek QRS i koniec T), wynik QTc,
 * wskazówki, kiedy pokazać zapis lekarzowi, i opis dla laika. Znaczniki przesunięte ręcznie trafiają do [onMarkers] (null, null = propozycja aplikacji).
 * Logika i teksty są w core (`EcgQt`).
 */
@Composable
fun EcgQtCard(s: AppState, e: Ecg, onMarkers: (Int?, Int?) -> Unit) {
    // historia zależy tylko od innych zapisów i daty tego, więc przesuwanie znaczników jej nie przelicza; liczona poza wątkiem interfejsu,
    // bo przy wielu zapisach to analiza każdego z nich (do czasu wyniku karta pokazuje pomiar bez porównania z wcześniejszymi)
    val prev by produceState<List<Double>>(emptyList(), s.ecgs, e.id, e.date, e.time) {
        value = withContext(Dispatchers.Default) { EcgQt.previousQtc(s, e) }
    }
    val outcome = remember(e, prev) { EcgQt.evaluate(e, EcgAnalysis.analyze(e), prev) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Overline("Odstęp QT (orientacyjnie)")
        when (outcome) {
            is QtOutcome.NotMeasured -> {
                QtFlags(listOf(EcgFlag(outcome.code, outcome.title, outcome.text, EcgSeverity.Info)))
                val t = outcome.template
                if (t != null) {
                    QtBeatChart(t, null, null, onMarkers)
                    LekiButton("Ustaw znaczniki ręcznie", { onMarkers(-40, minOf(400, t.endMs.toInt() - 20)) }, Modifier.fillMaxWidth(), tonal = true)
                    Hint("Przesuń niebieski znacznik na początek zespołu QRS, a pomarańczowy na koniec załamka T (tam, gdzie linia wraca do poziomu sprzed uderzenia). Najlepiej zrób to razem z lekarzem albo pokaż mu wynik.")
                }
            }
            is QtOutcome.Measured -> {
                val m = outcome.m
                val tpl = outcome.template
                val c = m.qtcF.roundToInt()
                val color = when { c >= EcgQt.BORDER_MS -> pal.warn; else -> pal.ink }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stat("$c", "QTc, ms", Modifier.weight(1f), valueColor = color)
                    Stat("${m.qtMs.roundToInt()}", "QT, ms", Modifier.weight(1f))
                    Stat("${(60_000 / m.rrMs).roundToInt()}", "tętno, /min", Modifier.weight(1f))
                }
                Hint(
                    (if (m.manual) "Znaczniki ustawione ręcznie" + (outcome.auto?.let { a -> ". Propozycja aplikacji: QTc ${a.qtcF.roundToInt()} ms" } ?: "") + "."
                    else "Dokładność pomiaru ok. ±${m.uncertaintyMs} ms.") +
                        " QTc liczony wzorem Fridericii (wzorem Bazetta: ${m.qtcB.roundToInt()} ms). Uśrednione uderzenie z ${tpl.beats} uderzeń."
                )
                QtBeatChart(tpl, m.qOnMs, m.tEndMs, onMarkers)
                Hint("Niebieska linia to początek zespołu QRS, pomarańczowa to koniec załamka T. Jeśli na oko leżą w złym miejscu, przeciągnij je palcem albo użyj przycisków poniżej. Mała kratka to 40 ms i 0,1 mV.")
                val step = (1000.0 / tpl.fs).roundToInt().coerceAtLeast(1)
                val q = m.qOnMs.roundToInt(); val te = m.tEndMs.roundToInt()
                // w granicach, które przyjmuje EcgQt.manualValid (inaczej wróciłaby propozycja aplikacji)
                fun set(a: Int, b: Int) {
                    val qa = a.coerceIn(-150, 0)
                    val lo = maxOf(150, qa + 200); val hi = maxOf(lo, minOf(tpl.endMs.toInt(), qa + 700))
                    onMarkers(qa, b.coerceIn(lo, hi))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Początek QRS", style = TextStyle(fontSize = 13.sp, color = pal.ink2), modifier = Modifier.weight(1f))
                    LekiButton("‹ wcześniej", { set(q - step, te) }, small = true)
                    LekiButton("później ›", { set(q + step, te) }, small = true)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Koniec T", style = TextStyle(fontSize = 13.sp, color = pal.ink2), modifier = Modifier.weight(1f))
                    LekiButton("‹ wcześniej", { set(q, te - step) }, small = true)
                    LekiButton("później ›", { set(q, te + step) }, small = true)
                }
                if (m.manual) LinkButton("Przywróć propozycję aplikacji", { onMarkers(null, null) })
                QtFlags(outcome.flags)
            }
        }
        QtAbout()
    }
}

@Composable
private fun QtFlags(flags: List<EcgFlag>) {
    LekiCard {
        flags.forEachIndexed { i, f ->
            if (i > 0) Divider()
            val attention = f.severity == EcgSeverity.Attention
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PhIcon(if (attention) Ph.Warning else Ph.Info, size = 22.dp, tint = if (attention) pal.warn else pal.accent)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(f.title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (attention) pal.warn else pal.ink))
                    Text(f.text, style = TextStyle(fontSize = 13.5.sp, lineHeight = 19.sp, color = pal.ink2))
                }
            }
        }
    }
}

/** Rozwijany opis dla laika: co to jest QT, dlaczego ważne, jak dokładny jest wynik, kiedy nie czekać; na końcu źródła progów. */
@Composable
private fun QtAbout() {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        LinkButton((if (open) "▾ " else "▸ ") + "Co to jest QT i co zrobić z wynikiem", { open = !open })
        if (open) LekiCard {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EcgQt.ABOUT.forEach { (title, text) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pal.ink))
                        Text(text, style = TextStyle(fontSize = 13.5.sp, lineHeight = 19.sp, color = pal.ink2))
                    }
                }
                Hint(EcgQt.SOURCES)
            }
        }
    }
}

/**
 * Uśrednione uderzenie ze znacznikami. Przeciągnięcie w poziomie przesuwa bliższy znacznik (podgląd na żywo, zapis po puszczeniu),
 * pionowy ruch dalej przewija ekran. Bez znaczników ([qOn] lub [tEnd] null) to tylko podgląd.
 */
@Composable
private fun QtBeatChart(t: QtTemplate, qOn: Double?, tEnd: Double?, onMarkers: (Int?, Int?) -> Unit) {
    val grid = pal.line; val ink = pal.ink; val accent = pal.accent; val warn = pal.warn
    var dragQ by remember(t, qOn) { mutableStateOf(qOn) }
    var dragT by remember(t, tEnd) { mutableStateOf(tEnd) }
    val commit by rememberUpdatedState(onMarkers)
    val curQ by rememberUpdatedState(dragQ)
    val curT by rememberUpdatedState(dragT)
    var which by remember { mutableStateOf(0) }   // 1 = początek QRS, 2 = koniec T
    val lo = minOf(t.mv.min(), -0.2); val hi = maxOf(t.mv.max(), 0.3)
    val live = if (dragQ != null && dragT != null) {
        val qt = dragT!! - dragQ!!
        "QT ${qt.roundToInt()} ms, QTc ${(qt / cbrt(t.rrMs / 1000)).roundToInt()} ms"
    } else "bez znaczników"
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (which != 0) Text(live, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.accent))
        Canvas(
            Modifier.fillMaxWidth().height(200.dp)
                .semantics { contentDescription = "Uśrednione uderzenie serca z pomiarem QT: $live" }
                .pointerInput(t, qOn != null) {
                    if (qOn == null) return@pointerInput
                    fun xOf(ms: Double) = ((ms - t.startMs) / (t.endMs - t.startMs) * size.width).toFloat()
                    detectHorizontalDragGestures(
                        onDragStart = { p ->
                            val q = curQ; val te = curT
                            which = if (q == null || te == null) 0 else if (abs(p.x - xOf(q)) <= abs(p.x - xOf(te))) 1 else 2
                        },
                        onDragEnd = {
                            val q = curQ; val te = curT
                            if (which != 0 && q != null && te != null) {
                                // te same granice co przyciski i EcgQt.manualValid (QT 200–700 ms), już po zaokrągleniu
                                val qi = q.roundToInt().coerceIn(-150, 0)
                                val tLo = maxOf(150, qi + 200); val tHi = maxOf(tLo, minOf(t.endMs.toInt(), qi + 700))
                                commit(qi, te.roundToInt().coerceIn(tLo, tHi))
                            }
                            which = 0
                        },
                        onDragCancel = { which = 0 },
                    ) { change, dx ->
                        change.consume()
                        val dMs = dx / size.width * (t.endMs - t.startMs)
                        val q = curQ; val te = curT
                        // QT (koniec T minus początek QRS) w granicach 200–700 ms, jak przy przyciskach; inaczej po puszczeniu wróciłaby propozycja aplikacji
                        if (which == 1 && q != null && te != null) {
                            val qLo = maxOf(-150.0, te - 700); val qHi = maxOf(qLo, minOf(0.0, te - 200))
                            dragQ = (q + dMs).coerceIn(qLo, qHi)
                        }
                        if (which == 2 && q != null && te != null) {
                            val tLo = maxOf(150.0, q + 200); val tHi = maxOf(tLo, minOf(t.endMs, q + 700))
                            dragT = (te + dMs).coerceIn(tLo, tHi)
                        }
                    }
                },
        ) {
            fun x(ms: Double) = ((ms - t.startMs) / (t.endMs - t.startMs) * size.width).toFloat()
            fun y(mv: Double) = (8f + (hi - mv) / (hi - lo) * (size.height - 16f)).toFloat()
            var ms = Math.ceil(t.startMs / 40) * 40
            while (ms <= t.endMs) { drawLine(grid.copy(alpha = if (Math.round(ms) % 200 == 0L) .9f else .4f), Offset(x(ms), 0f), Offset(x(ms), size.height), strokeWidth = 1f); ms += 40 }
            var mv = Math.ceil(lo * 10) / 10
            while (mv <= hi) { drawLine(grid.copy(alpha = if (abs(mv) < 1e-9) .9f else .4f), Offset(0f, y(mv)), Offset(size.width, y(mv)), strokeWidth = 1f); mv += 0.1 }
            val q = dragQ; val te = dragT
            if (q != null && te != null) drawRect(accent.copy(alpha = .08f), Offset(x(q), 0f), Size(x(te) - x(q), size.height))
            val path = Path()
            for (i in 0 until t.size) { val px = x(t.ms(i.toDouble())); val py = y(t.mv[i]); if (i == 0) path.moveTo(px, py) else path.lineTo(px, py) }
            drawPath(path, ink, style = Stroke(width = 2.4f))
            if (q != null) { drawLine(accent, Offset(x(q), 0f), Offset(x(q), size.height), strokeWidth = if (which == 1) 5f else 3f); drawCircle(accent, 9f, Offset(x(q), 12f)) }
            if (te != null) { drawLine(warn, Offset(x(te), 0f), Offset(x(te), size.height), strokeWidth = if (which == 2) 5f else 3f); drawCircle(warn, 9f, Offset(x(te), 12f)) }
        }
    }
}
