package studio.surfaces.wall

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.script.model.story.FeedPicture
import studio.script.model.story.LanePart
import studio.script.model.story.WallClock
import studio.script.model.story.WallFeed
import studio.script.model.story.WallLanes
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sign

/**
 * Where the one line of a wall stands and which camera stands in front. [place] moves with every frame and every
 * finger: read it while drawing and nowhere else, then a moving line composes nothing.
 */
@Stable
internal class WallState(
    clock: WallClock,
) {
    var clock by mutableStateOf(clock)
        private set
    val lanes: WallLanes by derivedStateOf { WallLanes(this.clock) }
    var front by mutableStateOf(clock.wall.feeds.first())
        private set
    var playing by mutableStateOf(false)
        private set
    var place by mutableLongStateOf(clock.places.first)
        private set

    /** Null while the camera in front has a picture. Changes only when that does, so words may be composed from it. */
    val blind: FeedPicture? by derivedStateOf {
        this.clock.picture(front, place).takeIf { it is FeedPicture.Dark || it == FeedPicture.Outside }
    }

    /** Where the finger would have brought the line, had nothing caught it. */
    private var finger = place.toDouble()

    /** Another camera comes to the front. The line stays where it is. */
    fun bring(feed: WallFeed) {
        front = feed
    }

    fun go(to: Long) {
        place = to.coerceIn(clock.places)
        finger = place.toDouble()
    }

    fun toggle() {
        if (place == clock.places.last) go(clock.places.first)
        playing = !playing
    }

    fun next() {
        lanes.next(place)?.let(::go)
    }

    fun before() {
        lanes.before(place)?.let(::go)
    }

    /**
     * Moves the line with the finger. Within [reach] of the beginning of a movement it is drawn there, stands still for
     * a while and lets go again without a jump. True in the moment in which it is caught.
     */
    fun drag(
        ms: Double,
        reach: Double,
    ): Boolean {
        playing = false
        finger = (finger + ms).coerceIn(clock.places.first.toDouble(), clock.places.last.toDouble())
        val was = place
        val event = event()
        val off = finger - (event ?: place)
        val held = event != null && abs(off) < reach
        place =
            if (held) {
                event +
                    (
                        sign(
                            off,
                        ) * maxOf(NOTHING, abs(off) * TWICE - reach)
                    ).roundToLong()
            } else {
                finger.roundToLong()
            }
        return held && place == event && was != event
    }

    /** The beginning of a movement that lies nearest to the finger. */
    private fun event(): Long? {
        val at = finger.roundToLong()
        return listOfNotNull(lanes.before(at.inc()), lanes.next(at)).minByOrNull { abs(finger - it) }
    }

    /**
     * One second is one second while somebody moves anywhere. In between the clock hurries, slows down before the next
     * movement and never misses its beginning.
     */
    fun tick(ms: Long) {
        val end = clock.places.last
        if (lanes.busy(place)) {
            go(place + ms)
        } else {
            val goal = lanes.next(place) ?: end
            go(minOf(goal, place + maxOf(ms, (goal - place) * ms / HURRY_MS)))
        }
        if (place == end) playing = false
    }

    /** Single frames of the camera in front, exact as long as they lie in one film. */
    fun step(frames: Int) {
        playing = false
        val part = lanes[front].firstOrNull { it.film != null && place >= it.from && place < it.until }
        go(part?.let { inside(it, frames) } ?: (place + frames * FRAME_MS))
    }

    private fun inside(
        part: LanePart,
        frames: Int,
    ): Long? {
        val film = clock.films[part.film]?.size?.clock ?: return null
        val opens = part.from - part.cut
        val wanted = film.frameAt(place - opens) + frames
        return (opens + film.millisAt(wanted)).takeIf { wanted in FIRST until film.frames }
    }

    private companion object {
        const val NOTHING = 0.0
        const val TWICE = 2
        const val FIRST = 0
        const val HURRY_MS = 300
        const val FRAME_MS = 40L
    }
}
