package studio.apps.chat.thread

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest

/** The time between the player's message leaving the field and the word under the name. */
internal const val SIGN_AFTER_MS = 240L

private const val APART = "  "

/**
 * What stands under the name. [shown] is one text for both words, so neither can be larger or brighter than the other.
 * [short] is there while two words stand: they may be said shorter, but not cut. [spoken] belongs to the heading.
 * [announced] is said once, when the word comes.
 */
internal data class PresenceLine(
    val shown: String,
    val spoken: String = shown,
    val announced: String = "",
    val short: String? = null,
) {
    /** The wording that fits beside each other. Without one, each word gets a line of its own. */
    fun beside(
        room: Int,
        widthOf: (String) -> Int,
    ): String? = listOfNotNull(shown, short).firstOrNull { widthOf(it) <= room }
}

/**
 * [line] is what the header says about the person, [hers] whether that is that she is here, writing or not. While the
 * account is [signed] in and used it reads "online" once more, or for the first time, and never why.
 */
internal fun presenceLine(
    line: String,
    online: String,
    hers: Boolean,
    signed: Boolean,
): PresenceLine =
    when {
        !signed -> PresenceLine(line)
        hers -> PresenceLine("$line$APART$online", "$line, $online", "$online, $online", "$online$APART$online")
        else -> PresenceLine(online, announced = online)
    }

/** Comes [SIGN_AFTER_MS] late and goes in the frame that brings the next item. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<Boolean>.afterTheMessage(): Flow<Boolean> =
    distinctUntilChanged().transformLatest { open ->
        if (open) delay(SIGN_AFTER_MS)
        emit(open)
    }
