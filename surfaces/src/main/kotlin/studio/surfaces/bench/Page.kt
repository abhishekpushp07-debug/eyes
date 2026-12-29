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

/** Exactly what lies under the line at [atMs], as the strip shows it when it rests. */
internal fun SoundBench.page(
    atMs: Long,
    mix: Mix,
): Page {
    val here = marks.filter { it.during(atMs) }.groupBy { clarity(it, mix, atMs) }
    return Page(here[Clarity.CLEAR].orEmpty().inOrder(this), Clarity.SMUDGE in here)
}

/**
 * What an ear caught while the strip ran. Its words stay until they can be read, even if a voice covers the sound again by then:
 * a pause that gives a sound away is over in a moment. What was hidden as it passed stays hidden, whatever the faders do later.
 */
internal class Caught(
    private val bench: SoundBench,
) {
    private val since = mutableMapOf<SoundMark, Long>()
    private var last = NOWHERE

    /** The page at [atMs]. Whoever asks twice about one moment hears the same. */
    fun page(
        atMs: Long,
        runs: Boolean,
        mix: Mix,
    ): Page {
        val now = bench.page(atMs, mix)
        val goesOn = runs && atMs - last in START..JUMP_MS
        if (!goesOn) since.clear()
        val passed = (if (goesOn) last + NEXT else atMs)..atMs step STEP_MS
        last = if (runs) atMs else NOWHERE
        if (!runs) return now
        for (mark in bench.marks - since.keys) {
            val clear = passed.firstOrNull { mark.during(it) && bench.clarity(mark, mix, it) == Clarity.CLEAR }
            if (clear != null) since[mark] = clear
        }
        since.entries.removeAll { (mark, from) -> mark !in now.plain && atMs >= from + mark.readingMs }
        val taken = now.plain.map(bench::place)
        val rows =
            since.keys
                .groupBy(bench::place)
                .filterKeys { it !in taken }
                .values
        val latest = rows.map { row -> row.maxBy(since::getValue) }
        return now.copy(plain = (now.plain + latest).inOrder(bench))
    }

    private companion object {
        /** So far no frame carries the strip: somebody has put it elsewhere. */
        const val JUMP_MS = 1_000L
        const val NOWHERE = -JUMP_MS - 1

        /** Shorter than the shortest moment in which a pause gives a sound away, and than a frame. */
        const val STEP_MS = 5L
    }
}

private fun List<SoundMark>.inOrder(bench: SoundBench) =
    sortedWith(
        compareBy({
            bench.layer(it)?.kind
        }, { bench.side(it) }),
    )

/** All that can stand in words at one moment while the strip runs, if nothing hides any of it. */
internal fun SoundBench.readable(atMs: Long): List<SoundMark> {
    val here = marks.filter { it.during(atMs) }
    val places = here.map { place(it) }
    val read = marks.filter { atMs in it.toMs until it.toMs + it.readingMs && place(it) !in places }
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

private val SoundMark.readingMs get() = text.length * MS_PER_SIGN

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
    val phone: PhoneSays = PhoneSays(),
    val readsNotes: Boolean = false,
    val asked: Boolean? = null,
) {
    val shown: Boolean get() = !free || asked ?: (phone.captions || readsNotes)

    /** The player has a choice only where a press changes something. */
    val free: Boolean get() = !unheard && !phone.reader

    /** Not a sound reaches this player: the voices are off, the phone is mute, or the recording is [broken], for good or for now. */
    val unheard: Boolean get() = titleSilent || broken || phone.silent

    /** Whoever turned the sound off knows where it is. Everybody else has to be told when the bench is [mute]. */
    fun lost(mute: Boolean): Boolean = mute && !titleSilent && !phone.silent
}

/** What the settings of the phone tell about its owner. */
internal data class PhoneSays(
    val silent: Boolean = false,
    val reader: Boolean = false,
    val captions: Boolean = false,
)
