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
 * a pause that gives a sound away is over in a moment. What the faders hid as it passed stays hidden, wherever they stand later.
 */
internal class Caught(
    private val bench: SoundBench,
) {
    private val since = mutableMapOf<SoundMark, Long>()

    /** Every sound that came while the strip ran, each time anew, also after its words are gone. */
    private val came = mutableListOf<Pair<SoundMark, Long>>()
    private var first = NOWHERE
    private var last = NOWHERE
    private var faders = Mix()

    /** The page at [atMs]. Whoever asks twice about one moment hears the same. */
    fun page(
        atMs: Long,
        runs: Boolean,
        mix: Mix,
    ): Page {
        val now = bench.page(atMs, mix)
        if (!runs || atMs - last !in START..JUMP_MS) {
            since.clear()
            came.clear()
            first = atMs
            last = atMs
        }
        hear(now.plain, atMs)
        last = if (runs) atMs else NOWHERE
        faders = mix
        return if (runs) now.copy(plain = (now.plain + left(now.plain)).inOrder(bench)) else now
    }

    /**
     * Where the words that somebody answers to at [atMs] began, if they came while the strip ran. An answer takes the time to
     * read them and then the way of the thumb. After that he means something else.
     */
    fun began(atMs: Long): Long? =
        came
            .filter { (mark, from) -> atMs - from in ANSWER_MS..mark.readingMs + PRESS_MS }
            .maxOfOrNull { (_, from) -> from }

    /** What is [plain] now, and what was since the last frame, when the faders stood as they did then. */
    private fun hear(
        plain: List<SoundMark>,
        atMs: Long,
    ) {
        val passed = last + NEXT..<atMs step STEP_MS
        for (mark in bench.marks - since.keys) {
            val clear = passed.firstOrNull { mark.during(it) && bench.clarity(mark, faders, it) == Clarity.CLEAR }
            val from = clear ?: atMs.takeIf { mark in plain } ?: continue
            since[mark] = from
            if (from > first) came += mark to from
        }
        since.entries.removeAll { (mark, from) -> mark !in plain && atMs >= from + mark.readingMs }
    }

    /** What nobody has read yet, but one sound in a place, and none where a new one is [plain]. */
    private fun left(plain: List<SoundMark>): List<SoundMark> {
        val taken = plain.map(bench::place)
        val rows = since.keys.groupBy(bench::place).filterKeys { it !in taken }
        return rows.values.map { row -> row.maxBy(since::getValue) }
    }

    private companion object {
        /** So far no frame carries the strip: somebody has put it elsewhere. */
        const val JUMP_MS = 1_000L
        const val NOWHERE = -JUMP_MS - 1

        /** No eye and no thumb is quicker. */
        const val ANSWER_MS = 150L

        /** From the last word that is read to the key under the thumb. */
        const val PRESS_MS = 1_000L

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

    /** Who asks for words, here or in the settings of his phone, goes by them, and may hear all the same. */
    val by: By
        get() =
            when {
                unheard -> By.WORDS
                shown && (phone.captions || asked == true) -> By.BOTH
                else -> By.EAR
            }

    /**
     * The word that says why nothing sounds. Files that are [gone] took the play key with them, so everybody is told. Of a bench
     * that is [mute] for now nobody hears who turned the sound off: they know where it is.
     */
    fun why(
        gone: Boolean,
        mute: Boolean,
    ): String? =
        when {
            gone -> P62Words.GONE
            mute && !titleSilent && !phone.silent -> P62Words.MUTED
            else -> null
        }
}

/** What a player answers to. An ear is on time. Words can only be read once their sound has begun, so whoever goes by them is late. */
internal enum class By { EAR, BOTH, WORDS }

/** What the settings of the phone tell about its owner. */
internal data class PhoneSays(
    val silent: Boolean = false,
    val reader: Boolean = false,
    val captions: Boolean = false,
)
