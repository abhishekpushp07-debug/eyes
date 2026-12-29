package studio.engine.ending

import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable

/** Where he is when the season closes. It only goes forward, but an update may give a season that is over its epilogue. */
public enum class Afterwards {
    STORY,

    /** The last lock has fallen and the names have not run. */
    CREDITS,

    /** The names have run. The phone lies there dark, and somebody is about to write. */
    WAITING,
    EPILOGUE,

    /** Everything is told. Only now is there a map. */
    OVER,
}

/** A title without a table of endings stays in its story for ever. */
public fun SessionState.afterwards(
    title: TitlePack,
    creditsSeen: Boolean,
): Afterwards =
    EndingTable.TABLE.of(title)?.afterwards(episode.episode, status == SessionStatus.EPISODE_ENDED, creditsSeen)
        ?: Afterwards.STORY

internal fun EndingTable.afterwards(
    episode: Int,
    ended: Boolean,
    creditsSeen: Boolean,
): Afterwards =
    when {
        episode < after || (episode == after && !ended) -> Afterwards.STORY
        episode > after -> if (ended || !epilogue) Afterwards.OVER else Afterwards.EPILOGUE
        !creditsSeen -> Afterwards.CREDITS
        epilogue -> Afterwards.WAITING
        else -> Afterwards.OVER
    }
