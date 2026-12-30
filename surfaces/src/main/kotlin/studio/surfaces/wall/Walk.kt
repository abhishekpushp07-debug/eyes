package studio.surfaces.wall

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.script.model.story.FeedExit
import studio.script.model.story.WallFeed
import studio.script.model.story.WallTrail

/** What happens to somebody who goes out of the picture. */
internal sealed interface Way {
    data object None : Way

    /** He goes out here, and the player says into which camera he comes. */
    data class Out(
        val exit: FeedExit,
    ) : Way

    /** The camera the player has named comes to the front, and [from] goes back. */
    data class Into(
        val from: WallFeed,
    ) : Way
}

/** The way from camera to camera. First the player says where, then the clock runs on there and shows who comes. */
@Stable
internal class Walk(
    private val wall: WallState,
) {
    var now by mutableStateOf<Way>(Way.None)
        private set
    var trail by mutableStateOf(WallTrail(wall.wall))
        private set

    /** The cameras behind the way out that was touched. Which one is right is not known here. */
    val behind: List<WallFeed> get() = (now as? Way.Out)?.let { trail.behind(it.exit) }.orEmpty()

    /** Somebody goes out here. The clock waits for the player. The same touch again takes it back. */
    fun leave(exit: FeedExit) {
        wall.pause()
        wall.slide.drop()
        now = if (now == Way.Out(exit)) Way.None else Way.Out(exit)
    }

    fun stay() {
        if (now is Way.Out) now = Way.None
    }

    /** A touch on a lane: the camera he comes into while a way out is open, otherwise only another view. */
    fun choose(feed: WallFeed) {
        if (now !is Way.Out) {
            now = Way.None
            return wall.bring(feed)
        }
        if (feed !in behind) return
        val from = wall.front
        trail = trail.follow(from, wall.place, feed)
        now = Way.Into(from)
        wall.bring(feed)
        watch(feed)
    }

    /**
     * Whoever comes into this camera within a minute is seen from the first frame to the last. When nobody comes the
     * same minute goes by over an empty picture. Until somebody is seen both look alike.
     */
    private fun watch(feed: WallFeed) {
        val left = wall.place
        val next = wall.lanes[feed].firstOrNull { it.film != null && it.until > left && it.from <= left + WAY_MS }
        wall.show(next?.from ?: (left + WAY_MS), next?.until?.dec() ?: (left + WAY_MS))
    }

    /** The new picture stands where the old one stood. */
    fun arrive() {
        if (now is Way.Into) now = Way.None
    }

    /** Takes the last camera off the way and returns to where he was left. */
    fun back() {
        val before = trail.steps.dropLast(LAST).lastOrNull() ?: return
        trail = trail.back()
        now = Way.None
        wall.pause()
        wall.bring(before.feed)
        before.left?.let(wall::go)
    }

    private companion object {
        const val LAST = 1
        const val WAY_MS = 60_000L
    }
}
