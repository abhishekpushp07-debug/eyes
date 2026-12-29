package studio.ui.phone.paper

import studio.kernel.Lexicon
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperLayer
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.script.model.words.P59Words

/** What a low lamp shows on a sheet. An empty one says what any sheet says from its flat side, and overhead there is nothing to say. */
public fun PaperRelief?.says(
    light: PaperLight?,
    lexicon: Lexicon,
): String {
    if (light == null) return ""
    val dents = this?.shown(LampSpot.of(light)).orEmpty()
    return if (dents.isEmpty()) lexicon.text(P59Words.SMOOTH) else dents.joinToString(". ") { it.says(lexicon) }
}

public fun PaperDent.says(lexicon: Lexicon): String = lexicon.text(P59Words.PRESSED, "text" to text)

/** What came through with the lamp behind the sheet. */
public fun List<PaperLayer>.says(lexicon: Lexicon): String = joinToString(". ") { it.says(lexicon) }

public fun PaperLayer.says(lexicon: Lexicon): String {
    val word =
        when (kind) {
            PaperLayer.Kind.WATERMARK -> P59Words.WATERMARK
            PaperLayer.Kind.SECOND_INK -> P59Words.SECOND_INK
            PaperLayer.Kind.RUBBED_OUT -> P59Words.RUBBED_OUT
            PaperLayer.Kind.BACK -> P59Words.BACK
        }
    return lexicon.text(word, "text" to text)
}
