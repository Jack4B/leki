package pl.asystent.leki

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow

/** Rozmiar telefonu, na którym [ScreenshotTest] powtarza zrzuty tylko po to, żeby sprawdzić układ. */
class AuditDevice(val wDp: Int, val fontScale: Float)

/**
 * Kontrola układu narysowanego ekranu: każdy napis musi się zmieścić w swoim miejscu. Wykrywa napis ucięty (szerokość albo wysokość), słowo złamane
 * w środku i litery mniejsze niż [MIN_SP]. Wielokropek jest dozwolony tylko tam, gdzie kod o niego prosi ([TextOverflow.Ellipsis]), i nigdy na przycisku.
 */
object LayoutAudit {
    const val MIN_SP = 9f
    private val review = System.getProperty("audit.out") != null

    @Composable
    fun Probe(content: @Composable () -> Unit) {
        val v = LocalView.current
        Box(Modifier.drawWithContent { drawContent(); found = scan(v) }) { content() }
    }

    var found: List<String> = emptyList()
        private set

    fun reset() { found = emptyList() }

    private fun scan(v: View): List<String> {
        val out = LinkedHashSet<String>()
        (v as? RootForTest)?.semanticsOwner?.getAllSemanticsNodes(mergingEnabled = false)?.forEach { n -> compose(n)?.let { out.add(it) } }
        android(v, out)
        return out.toList()
    }

    private fun compose(n: SemanticsNode): String? {
        val get = n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return null
        val r = ArrayList<TextLayoutResult>().also { get(it) }.firstOrNull() ?: return null
        val text = r.layoutInput.text.text
        if (text.isBlank()) return null
        val button = generateSequence(n) { it.parent }.take(5).any { it.config.getOrNull(SemanticsActions.OnClick) != null && it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Role) == androidx.compose.ui.semantics.Role.Button && it.size.height < n.size.height * 4 && it.children.size <= 2 }
        val sp = r.layoutInput.style.fontSize.value
        val cut = (0 until r.lineCount).any { r.isLineEllipsized(it) }
        val split = (0 until r.lineCount - 1).firstOrNull { l -> r.getLineEnd(l).let { e -> e in 1 until text.length && text[e - 1].isLetterOrDigit() && text[e].isLetterOrDigit() } }
        // własny pomiar: hasVisualOverflow z semantyki bywa prawdą przez samo zaokrąglenie do pikseli
        val wide = (0 until r.lineCount).maxOf { r.getLineRight(it) - r.getLineLeft(it) } > r.size.width + 1.5f || (r.lineCount == 1 && !r.layoutInput.softWrap && r.multiParagraph.maxIntrinsicWidth > r.size.width + 1.5f)
        val tall = r.multiParagraph.height > r.size.height + 1.5f || r.multiParagraph.didExceedMaxLines
        val what = when {
            (wide || tall) && r.layoutInput.overflow != TextOverflow.Ellipsis -> "ucięty (${r.size.width}×${r.size.height} px z ${r.multiParagraph.maxIntrinsicWidth.toInt()}×${r.multiParagraph.height.toInt()})"
            cut && button -> "wielokropek na przycisku"
            split != null -> "słowo złamane w środku po „${text.substring(0, r.getLineEnd(split)).takeLast(8)}”"
            // tylko przy przeglądzie całości (-PauditOut): miejsca do obejrzenia, nie błędy
            review && cut -> "? wielokropek: widać „${text.substring(0, r.getLineEnd(r.lineCount - 1, visibleEnd = true)).takeLast(24)}”"
            review && r.lineCount >= 3 && text.length < r.lineCount * 17 -> "? ściśnięty w ${r.lineCount} wiersze (${r.size.width} px)"
            sp < MIN_SP -> "za małe litery ($sp sp)"
            else -> return null
        }
        return "„${text.take(60)}”: $what"
    }

    /** Widżety: zwykłe pola tekstowe z RemoteViews. */
    private fun android(v: View, out: MutableSet<String>) {
        if (v is TextView && v.isShown && v.layout != null && v.text.isNotBlank()) {
            val l = v.layout
            if (l.height > v.height - v.compoundPaddingTop - v.compoundPaddingBottom + 2) out.add("„${v.text}”: ucięty w widżecie (${l.height} px z ${v.height})")
            else if ((0 until l.lineCount).any { l.getLineMax(it) > v.width + 1 && l.getEllipsisCount(it) == 0 }) out.add("„${v.text}”: ucięty w widżecie")
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) android(v.getChildAt(i), out)
    }
}
