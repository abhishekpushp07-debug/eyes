package studio.engine.social

import studio.engine.social.Social.Change
import studio.kernel.StoryInstant

/** A story lives on story time only, and no longer than until it is taken down. Without a minute of its own it stays fresh. */
internal data class StoryLife(
    val at: StoryInstant?,
    val minutes: Int,
    val gone: Change? = null,
) {
    private val runsOut = at?.plus(minutes.toLong())
    val endsAt: StoryInstant? = listOfNotNull(runsOut, gone?.at).minOrNull()

    fun left(now: StoryInstant?): Int =
        when {
            gone != null -> NONE.toInt()
            now == null || runsOut == null -> minutes
            else -> (runsOut - now).coerceIn(NONE, minutes.toLong()).toInt()
        }

    private companion object {
        const val NONE = 0L
    }
}
