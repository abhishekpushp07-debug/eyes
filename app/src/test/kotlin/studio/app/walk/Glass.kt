package studio.app.walk

import androidx.compose.ui.geometry.Rect

/** What a finger can do with a thing. */
internal enum class Can { PRESS, HOLD, TYPE, SCROLL, DISMISS }

/** One thing on the glass, as an eye or a screen reader finds it. [can] is empty when it is disabled or lies under another thing. */
@Suppress("LongParameterList") // What an eye and a screen reader take in at once.
internal data class Seen(
    val id: Int,
    val words: List<String>,
    val role: String?,
    val bounds: Rect,
    val can: Set<Can>,
    /** The names under which a screen reader offers more than a press. */
    val actions: List<String>,
    /** Null: it is not a thing that can be chosen among others. */
    val selected: Boolean? = null,
) {
    fun says(text: String): Boolean = words.any { it == text }

    fun tells(text: String): Boolean = words.any { text in it }
}

/**
 * All that a player has: he sees what is shown and touches it. Nothing here knows the engine, so whatever a [Hand] does
 * with it, a person can do. A real phone may stand behind it one day.
 */
internal interface Glass {
    /** From top to bottom. What is scrolled away or behind an open sheet is not here. */
    val shown: List<Seen>

    /** How far the strongest colour in [place] stands out from the commonest one: 1 is nothing at all, 21 black on white. */
    fun ink(place: Rect): Float

    fun press(it: Seen)

    /** A press that opens a paper on the way to the answer. Nothing that he says lies in it yet. */
    fun go(it: Seen) = press(it)

    fun hold(it: Seen)

    /** One of the named [Seen.actions]. */
    fun act(
        it: Seen,
        name: String,
    )

    /** A slider by one step, as a screen reader moves it. */
    fun step(
        it: Seen,
        up: Boolean,
    )

    /** False at the end of the list. */
    fun scroll(
        it: Seen,
        by: Float,
    ): Boolean

    fun type(
        into: Seen,
        text: String,
    )

    fun drag(
        from: Seen,
        to: Seen,
    )

    /** A quick stroke upwards over most of the glass, as one opens a phone. */
    fun swipeUp()

    fun back()

    fun pause(ms: Long)

    fun picture(name: String)
}

/** Something that a person could not have done either. [Walk] adds the beat at which it happened. */
internal class Lost(
    message: String,
) : AssertionError(message)

/** Waits up to [ms] for a thing that stands still: nobody presses what is still sliding in. */
internal fun Glass.await(
    what: String,
    ms: Long = PATIENCE,
    find: Glass.() -> Seen?,
): Seen {
    var left = ms
    var last: Seen? = null
    while (true) {
        val now = find()
        if (now != null && now.bounds == last?.bounds) return now
        last = now
        if (left <=
            NONE
        ) {
            throw Lost("Not found: $what. The glass shows ${shown.count { it.words.isNotEmpty() }} other things")
        }
        pause(FRAME)
        left -= FRAME
    }
}

/** The one button with exactly this name. Two with the same name are a finding: which would a person take? */
internal fun Glass.button(name: String): Seen? = shown.filter { it.says(name) && Can.PRESS in it.can }.single(name)

internal fun List<Seen>.single(name: String): Seen? =
    if (size > ONE &&
        distinctBy { it.bounds }.size > ONE
    ) {
        throw Lost("$size things are called \"$name\"")
    } else {
        firstOrNull()
    }

/** Looks through the longest list on the glass, from where it stands to its end and once more from its beginning. */
internal fun Glass.find(
    what: String,
    match: (Seen) -> Boolean,
): Seen {
    for (way in listOf(DOWN, UP)) {
        repeat(PAGES) {
            shown.firstOrNull(match)?.let { return it }
            val list =
                shown.filter { Can.SCROLL in it.can }.maxByOrNull { it.bounds.height }
                    ?: return await(what) { shown.firstOrNull(match) }
            if (!scroll(list, list.bounds.height * way)) return@repeat
        }
    }
    throw Lost("Not in the list: $what")
}

internal const val FRAME = 16L
internal const val PATIENCE = 8_000L
private const val NONE = 0L
private const val ONE = 1
private const val PAGES = 60
private const val DOWN = 0.7f
private const val UP = -0.7f
