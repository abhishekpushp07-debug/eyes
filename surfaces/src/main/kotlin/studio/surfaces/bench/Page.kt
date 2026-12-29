package studio.surfaces.bench

import studio.kernel.Lexicon
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide

/** What an ear catches of a sound. Stands in for `studio.engine.bench.Clarity` until P62.03 is on this branch. */
internal enum class Caught { CLEAR, SMUDGE, SILENT }

/** The rule of hearing with the faders as they are now. */
internal typealias Ear = (mark: SoundMark, atMs: Long) -> Caught

/**
 * What stands in words at one moment. Of what is hidden the page knows only that there is [something]: not which sound, not
 * how many, not where. So nothing that is built on a page can tell more than an ear would.
 */
internal data class Page(
    val plain: List<SoundMark> = emptyList(),
    val something: Boolean = false,
)

/** While the strip runs, words stay until they can be read. When it rests they are exactly what lies under the line. */
internal fun SoundBench.page(
    atMs: Long,
    runs: Boolean,
    ear: Ear,
): Page {
    val here = marks.filter { it.during(atMs) }.groupBy { ear(it, atMs) }
    val plain = here[Caught.CLEAR].orEmpty()
    val places = plain.map { place(it) }
    val read =
        if (!runs) {
            emptyList()
        } else {
            marks.filter {
                atMs in it.toMs until it.readMs && place(it) !in places &&
                    ear(it, it.toMs - NEXT) == Caught.CLEAR
            }
        }
    val last = read.groupBy { place(it) }.values.map { rows -> rows.maxBy { it.toMs } }
    return Page((plain + last).sortedWith(compareBy({ layer(it)?.kind }, { side(it) })), Caught.SMUDGE in here)
}

/** The one line for the reader: each sound with its layer and its side, and for what is hidden always the same sentence. */
internal fun Lexicon.spoken(
    bench: SoundBench,
    page: Page,
): String {
    val said =
        page.plain.map { mark ->
            bench.layer(mark)?.let { said(it.kind, bench.side(mark), mark.text) }
                ?: mark.text
        }
    val all = if (page.something) said + text(BenchWords.SOMETHING) else said
    return all.joinToString("\n").ifEmpty { text(BenchWords.NOTHING) }
}

private fun Lexicon.said(
    kind: LayerKind,
    side: SoundSide,
    text: String,
): String {
    val layer = text(BenchWords.layer(kind))
    if (side == SoundSide.MIDDLE) return text(BenchWords.SAID, "layer" to layer, "text" to text)
    return text(BenchWords.SAID_FROM, "layer" to layer, "side" to text(BenchWords.side(side)), "text" to text)
}

private fun SoundBench.place(mark: SoundMark) = layer(mark)?.kind to side(mark)

private val SoundMark.readMs get() = fromMs + text.length * MS_PER_SIGN

/** Twenty signs a second, as for the words under a film. */
private const val MS_PER_SIGN = 50L

/** Why the sounds stand there in words. One reason is enough, and nobody is asked for his. */
internal data class WordReasons(
    val titleSilent: Boolean = false,
    val phoneSilent: Boolean = false,
    val reader: Boolean = false,
    val asked: Boolean = false,
) {
    val shown: Boolean get() = !free || asked

    /** The player has a choice only where a press changes something. */
    val free: Boolean get() = !titleSilent && !phoneSilent && !reader
}

/** What stays as it was while the title is open. */
internal class BenchMemory {
    var wordsAsked: Boolean = false
}
