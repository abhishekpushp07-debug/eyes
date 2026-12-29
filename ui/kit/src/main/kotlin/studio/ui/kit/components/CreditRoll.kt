package studio.ui.kit.components

import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The names at the end rise over the screen at the speed of reading. [lines] is their height and [window] that of the
 * screen, in pixels of this [density], so larger letters take longer and are not faster. [share] of the way already lies
 * behind him, and [stopped] says whether he had stopped it.
 *
 * Every time is in milliseconds since the roll was made. Its place depends on the time alone, so a dropped frame is no jump.
 */
public class CreditRoll(
    lines: Float,
    window: Float,
    density: Float,
    share: Float = START,
    stopped: Boolean = false,
) {
    private val way = lines + window
    private val pace = min(READING_DP * density / SECOND, window / STAYS_MS)
    private val push = pace / SOFT_MS

    /** Whatever he does begins here: it leaves [from] with this [speed], rests softly, and rolls on after [wait]. */
    private var from = share * way
    private var speed = START
    private var since = AT_ONCE

    /** Null: nothing goes on without him. */
    private var wait: Long? = if (stopped) null else AT_ONCE
    private var told = false

    public var stopped: Boolean = stopped
        private set

    /** How far the names have come: nothing at first, and the whole way when the last line has left at the top. */
    public fun placeAt(now: Long): Float {
        val time = now - since
        val pause = wait ?: return resting(time)
        if (time <= pause) return resting(time)
        val rested = resting(pause)
        return rested + risen(time - pause, way - rested)
    }

    /** The part of the way that he has seen, for a screen that is made anew. */
    public fun shareAt(now: Long): Float = placeAt(now) / way

    /** His finger lies on it, or he goes away: it stands until [letGo]. */
    public fun take(now: Long): Unit = leave(placeAt(now), START, now, null)

    /** His finger moves it, forward or back. */
    public fun drag(by: Float) {
        from = (from + by).coerceIn(START, way)
    }

    /** It runs out with the [thrown] speed in pixels a millisecond, and goes on after a second if he had not stopped it. */
    public fun letGo(
        now: Long,
        thrown: Float = START,
    ): Unit = leave(placeAt(now), thrown, now, if (stopped) null else AGAIN_MS)

    /** One tap stops it, and one lets it go on. */
    public fun tap(now: Long) {
        val at = placeAt(now)
        val moving = placeAt(now + INSTANT) - at
        stopped = !stopped
        if (stopped) leave(at, moving, now, null) else leave(at, START, now, AT_ONCE)
    }

    public fun skip(now: Long): Unit = leave(way, START, now, AT_ONCE)

    /** True exactly once: when nothing is left to come, and not while he holds it. */
    public fun ends(now: Long): Boolean {
        val pause = wait ?: return false
        if (told || now - since < pause + lasts(way - resting(pause))) return false
        told = true
        return true
    }

    private fun leave(
        at: Float,
        moving: Float,
        now: Long,
        pause: Long?,
    ) {
        from = at
        speed = moving
        since = now
        wait = pause
    }

    private fun resting(time: Long): Float =
        (from + speed * REST_MS * (WHOLE - exp(-time / REST_MS))).coerceIn(START, way)

    /** It gets its [pace] softly, and loses it as softly before the end. A short way never reaches it. */
    private fun risen(
        time: Long,
        left: Float,
    ): Float {
        val soft = softly(left)
        val last = lasts(left) - time
        return when {
            last <= START -> left
            last < soft -> left - push * last * last * HALF
            time < soft -> push * time * time * HALF
            else -> push * soft * (time - soft * HALF)
        }
    }

    private fun softly(left: Float): Float = min(SOFT_MS, sqrt(left / push))

    private fun lasts(left: Float): Float = softly(left).let { if (it > START) left / (push * it) + it else START }

    private companion object {
        const val START = 0f
        const val HALF = 0.5f
        const val WHOLE = 1f
        const val SECOND = 1_000f
        const val READING_DP = 34f

        /** A line is never gone before he could read it, however small the window is. */
        const val STAYS_MS = 5_000f
        const val SOFT_MS = 900f
        const val REST_MS = 200f
        const val AGAIN_MS = 1_000L
        const val AT_ONCE = 0L
        const val INSTANT = 1L
    }
}
