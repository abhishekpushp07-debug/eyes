package studio.engine.social

import studio.kernel.StoryInstant
import studio.script.model.story.Story

/** A story lives on story time only. Without a minute of its own, or before the clock is known, it is fresh. */
internal data class StoryLife(
    val at: StoryInstant?,
    val minutes: Int,
) {
    val endsAt: StoryInstant? = at?.plus(minutes.toLong())

    fun left(now: StoryInstant?): Int =
        if (now == null || endsAt == null) minutes else (endsAt - now).coerceIn(NONE, minutes.toLong()).toInt()

    /** The empty ring stands for one story day, so that he who comes to look learns what happened. */
    fun leavesARing(now: StoryInstant?): Boolean =
        left(now) > NONE || (now != null && endsAt != null && now - endsAt < Story.ONE_DAY)

    private companion object {
        const val NONE = 0L
    }
}
