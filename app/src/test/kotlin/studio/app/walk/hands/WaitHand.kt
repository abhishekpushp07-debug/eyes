package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Ways
import studio.app.walk.await

/**
 * Gives no answer until the time is over. On somebody else's phone only looking takes time, so there he looks at one
 * thing after another. What is open when the time ends he may read to its end, so he puts it away himself.
 */
internal object WaitHand : Hand {
    override val answers = setOf(Ways.WAIT)

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        if (asked.minutes() != null) glass.lookAround(asked)
        var left = LONGEST
        while (asked.waits) {
            if (left <= NONE) throw Lost("The time is over and the question still waits")
            if (asked.minutes() == NOTHING) glass.back()
            glass.pause(SECOND)
            left -= SECOND
        }
    }

    private fun Glass.lookAround(asked: Asked) {
        for (chat in asked.chats()) {
            if (asked.minutes() == NOTHING) return
            asked.goTo(chat)
            pause(SECOND)
        }
        for (paper in asked.files()) {
            if (asked.minutes() == NOTHING) return
            asked.open("files")
            val name = paper.details.name
            press(await("the paper \"$name\"") { shown.firstOrNull { it.says(name) && Can.PRESS in it.can } })
            pause(SECOND)
        }
    }

    private const val NOTHING = 0
    private const val NONE = 0L
    private const val SECOND = 1_000L
    private const val LONGEST = 600_000L
}
