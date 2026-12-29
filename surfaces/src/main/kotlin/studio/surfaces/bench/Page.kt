package studio.surfaces.bench

import studio.engine.bench.Bench.Clarity
import studio.engine.bench.Bench.Mix
import studio.engine.bench.clarity
import studio.kernel.Lexicon
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import studio.script.model.words.P62Words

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
    mix: Mix,
): Page {
    val here = marks.filter { it.during(atMs) }.groupBy { clarity(it, mix, atMs) }
    val plain = here[Clarity.CLEAR].orEmpty()
    val places = plain.map { place(it) }
    val read =
        if (!runs) {
            emptyList()
        } else {
            marks.filter {
                atMs in it.toMs until it.readMs && place(it) !in places &&
                    clarity(it, mix, it.toMs - NEXT) == Clarity.CLEAR
            }
        }
    val last = read.groupBy { place(it) }.values.map { rows -> rows.maxBy { it.toMs } }
    return Page((plain + last).sortedWith(compareBy({ layer(it)?.kind }, { side(it) })), Clarity.SMUDGE in here)
}

/** All that can stand in words at one moment while the strip runs, if nothing hides any of it. */
internal fun SoundBench.readable(atMs: Long): List<SoundMark> {
    val here = marks.filter { it.during(atMs) }
    val places = here.map { place(it) }
    val read = marks.filter { atMs in it.toMs until it.readMs && place(it) !in places }
    return here + read.groupBy { place(it) }.values.map { rows -> rows.maxBy { it.toMs } }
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
    val all = if (page.something) said + text(P62Words.SOMETHING) else said
    return all.joinToString("\n").ifEmpty { text(P62Words.NOTHING) }
}

private fun Lexicon.said(
    kind: LayerKind,
    side: SoundSide,
    text: String,
): String {
    val layer = text(P62Words.of(kind))
    if (side == SoundSide.MIDDLE) return text(P62Words.SAID, "layer" to layer, "text" to text)
    return text(P62Words.SAID_FROM, "layer" to layer, "side" to text(P62Words.of(side)), "text" to text)
}

private fun SoundBench.place(mark: SoundMark) = layer(mark)?.kind to side(mark)

private val SoundMark.readMs get() = fromMs + text.length * MS_PER_SIGN

/** Twenty signs a second, as for the words under a film. */
private const val MS_PER_SIGN = 50L

internal fun Lexicon.spokenPlace(ms: Long): String {
    val minutes = ms / MINUTE_MS
    val seconds = "${ms % MINUTE_MS / SECOND_MS}.${ms % SECOND_MS / TENTH_MS}".removeSuffix(".0")
    if (minutes == START) return text(P62Words.PLACE_SECONDS, "seconds" to seconds)
    return text(P62Words.PLACE_MINUTES, "minutes" to minutes.toString(), "seconds" to seconds)
}

private const val MINUTE_MS = 60_000L

/**
 * Why the sounds stand there in words. One reason is enough, and nobody is asked for it. Who hears nothing or listens to a
 * reader cannot do without them. Captions and a note that was read only say that somebody may want them, so there the player's
 * own word counts, once it is [asked] for or sent away.
 */
internal data class WordReasons(
    val titleSilent: Boolean = false,
    val broken: Boolean = false,
    val mute: Boolean = false,
    val phone: PhoneSays = PhoneSays(),
    val readsNotes: Boolean = false,
    val asked: Boolean? = null,
) {
    val shown: Boolean get() = !free || asked ?: (phone.captions || readsNotes)

    /** The player has a choice only where a press changes something. */
    val free: Boolean get() = !unheard && !phone.reader

    /** Not a sound reaches this player: the voices are off, the phone is mute, lets no sound out just now, or cannot play the recording at all. */
    val unheard: Boolean get() = titleSilent || broken || mute || phone.silent

    /** Nobody turned the sound off, so the player has to be told where it is. */
    val lost: Boolean get() = mute && !titleSilent && !phone.silent
}

/** What the settings of the phone tell about its owner. */
internal data class PhoneSays(
    val silent: Boolean = false,
    val reader: Boolean = false,
    val captions: Boolean = false,
)
