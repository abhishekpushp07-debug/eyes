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
import studio.script.model.story.WallSpec
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sign

/**
 * Where the one line of a wall stands and which camera stands in front. [place] moves with every frame and every
 * finger: read it while drawing and nowhere else, then a moving line composes nothing. The clocks he has set at [earlier],
 * the same wall at another question, stay set. Everything else begins anew with every question.
 */
@Stable
internal class WallState(
    clock: WallClock,
    earlier: WallState? = null,
) {
    /** As the wall opened. The wall itself never changes: compose from it, and from [clock] only while drawing. */
    val opened: WallClock = clock
    val wall: WallSpec = clock.wall
    var clock: WallClock by mutableStateOf(if (earlier == null) clock else clock.after(earlier.clock))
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

    /** True while the clock runs faster than life. The picture says so, or its digits would look broken. */
    var hurrying by mutableStateOf(false)
        private set
    val walk = Walk(this)
    val slide = LaneSlide(this)

    /** A place inside the hole that was touched. The lanes may slide on, and then it is still the hole around it. */
    private var inHole by mutableStateOf<Long?>(null)
    val marked: LanePart? get() = inHole?.let { at -> lanes.holes.firstOrNull { it.holds(at) } }
    private var showing: Showing? = null

    /**
     * True from a choice until somebody is seen, the time is over or a finger does anything. So long the strip shows
     * nothing right of the line, or it would tell what the large picture is about to show.
     */
    var untold by mutableStateOf(false)
        private set

    /** Where the finger would have brought the line, had nothing caught it. */
    private var finger = place.toDouble()

    /**
     * A touch on a lane. The one in front lifts, and goes down again with the next touch: whoever cannot hold a lane
     * gets its clock this way.
     */
    fun touch(feed: WallFeed) {
        when {
            walk.now is Way.Out -> walk.choose(feed)
            slide.lifted == feed -> slide.drop()
            front == feed -> slide.lift(feed)
            else -> walk.choose(feed)
        }
    }

    /** Another camera comes to the front. The line stays where it is. */
    fun bring(feed: WallFeed) {
        front = feed
        tell()
    }

    /** Sets the clock of one camera. The line stays, so the lane slides under it. */
    fun set(
        feed: WallFeed,
        shiftMs: Long,
    ) {
        clock = clock.shifted(feed, shiftMs)
    }

    /** The same touch again takes the mark away. */
    fun mark(hole: LanePart) {
        inHole = (hole.from + (hole.until - hole.from) / TWICE).takeIf { hole != marked }
    }

    fun go(to: Long) {
        place = to.coerceIn(clock.places)
        finger = place.toDouble()
    }

    fun toggle() {
        if (playing) return pause()
        if (place == clock.places.last) go(clock.places.first)
        playing = true
    }

    fun pause() {
        playing = false
        hurrying = false
        tell()
    }

    private fun tell() {
        showing = null
        untold = false
    }

    /** Runs on by itself, hurries until [from] and stops at [until]. */
    fun show(
        from: Long,
        until: Long,
    ) {
        playing = true
        showing = Showing(from, until)
        untold = true
    }

    fun next() {
        tell()
        lanes.next(place)?.let(::go)
    }

    fun before() {
        tell()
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
        pause()
        finger = (finger + ms).coerceIn(clock.places.first.toDouble(), clock.places.last.toDouble())
        val was = place
        val event = event()
        val off = finger - (event ?: place)
        val held = event != null && abs(off) < reach
        place = if (held) softly(finger, event, reach) else finger.roundToLong()
        return held && place == event && was != event
    }

    /** The beginning of a movement that lies nearest to the finger. */
    private fun event(): Long? {
        val at = finger.roundToLong()
        return listOfNotNull(lanes.before(at.inc()), lanes.next(at)).minByOrNull { abs(finger - it) }
    }

    /**
     * One second is one second while somebody moves anywhere. In between the clock hurries, slows down before the next
     * movement and never misses its beginning. A page that lay under another one goes on where it was.
     */
    fun tick(sinceMs: Long) {
        val ms = sinceMs.coerceAtMost(LONGEST_MS)
        val run = showing
        val end = minOf(run?.until ?: clock.places.last, clock.places.last)
        val goal = if (run != null) run.goal(ms, place) else (lanes.next(place) ?: end).takeUnless { lanes.busy(place) }
        val pace = if (goal == null) ms else maxOf(ms, (goal - place) * ms / HURRY_MS)
        hurrying = pace > ms * VISIBLE
        go(minOf(place + pace, goal ?: end, end))
        if (run != null && place >= run.from) untold = false
        if (place == end) pause()
    }

    /** The first moments run at the pace of life, until the picture has come to the front. */
    private class Showing(
        val from: Long,
        val until: Long,
    ) {
        private var lead = LEAD_MS

        fun goal(
            ms: Long,
            place: Long,
        ): Long? {
            lead -= ms
            return from.takeIf { lead < NONE && place < it }
        }
    }

    /** Single frames of the camera in front, exact as long as they lie in one film. */
    fun step(frames: Int) {
        pause()
        val part = lanes[front].firstOrNull { it.film != null && it.holds(place) }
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
        const val FIRST = 0
        const val VISIBLE = 4
        const val LEAD_MS = 460L
        const val LONGEST_MS = 100L
        const val NONE = 0L
        const val HURRY_MS = 300
        const val FRAME_MS = 40L
    }
}

/** Stands still at [event] for half the way of [reach] and is where the finger is at the end of it, without a jump. */
internal fun softly(
    finger: Double,
    event: Long,
    reach: Double,
): Long {
    val off = finger - event
    return event + (sign(off) * maxOf(NOTHING, abs(off) * TWICE - reach)).roundToLong()
}

private const val NOTHING = 0.0
private const val TWICE = 2
