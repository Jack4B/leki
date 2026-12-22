package pl.asystent.leki.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.core.content.res.ResourcesCompat
import pl.asystent.leki.R

/** Inter (SIL OFL 1.1), jeden plik z osią grubości; tworzy go `scripts/gen-font.py`. Znaki spoza pliku bierze czcionka systemowa. */
val Inter = FontFamily(listOf(400, 500, 600, 700).map { w -> Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) })

/** Styl z czcionką aplikacji, o ile nie wskazano innej (np. [Mono]). */
fun TextStyle.inter(): TextStyle = if (fontFamily == null) copy(fontFamily = Inter) else this

/**
 * Tekst z czcionką aplikacji. Ekrany tworzą własne [TextStyle] bez rodziny czcionki, a Compose nie pozwala podmienić domyślnej globalnie,
 * więc w pakiecie `ui` używamy tej funkcji zamiast `androidx.compose.material3.Text` (nie importuj tamtej).
 */
@Composable
fun Text(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified, fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null, overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE, style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(text, modifier, color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, overflow = overflow, softWrap = softWrap, maxLines = maxLines, style = style.inter())

@Composable
fun Text(
    text: AnnotatedString, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified, fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null, overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE, style: TextStyle = LocalTextStyle.current,
) = androidx.compose.material3.Text(text, modifier, color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, overflow = overflow, softWrap = softWrap, maxLines = maxLines, style = style.inter())

/** Czcionka aplikacji do podpisów rysowanych na wykresach (`android.graphics.Paint`): cyfry o równej szerokości. */
object ChartFont {
    private var face: Typeface? = null

    /** Wywoływane przez motyw przed pierwszym rysowaniem; bez czcionki zostaje systemowa. */
    fun load(context: Context) { if (face == null) face = runCatching { ResourcesCompat.getFont(context, R.font.inter) }.getOrNull() }

    fun apply(p: Paint, bold: Boolean = false) {
        val f = face
        if (f == null) { p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT; return }
        p.typeface = f
        p.fontFeatureSettings = TNUM
        p.fontVariationSettings = if (bold) "'wght' 700" else "'wght' 400"
    }
}
