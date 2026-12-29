package studio.media.video.host.rules

import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.time.FilmPiece
import studio.media.video.time.InStep
import studio.media.video.time.Order

private const val START = 0L
private const val EVEN = 1f

/** What a silent second film can do beyond what a screen may ask of it. */
internal interface Follower {
    /** Where it stands. */
    fun millis(): Long

    /** True when no decoder shows a picture, so that the clock of its stills could simply be set. */
    fun place(millis: Long): Boolean

    /** On top of normal or half speed. */
    fun nudge(times: Float)
}

/**
 * Two films of one event. The first leads and is heard; the second shows the same moment, [offsetMs] later in its own
 * time. Standing still, stepping or dragged, both stand on that moment exactly. Before it begins and after it is over
 * the second film stands on its nearest picture. Without a decoder of its own it goes along as stills.
 *
 * Both films may be put in a window and watched, but only be steered here. Call [keep] once for every drawn frame.
 */
public class TakesInStep(
    engine: VideoEngine,
    first: ClipRef,
    second: ClipRef,
    private val offsetMs: Long,
) : AutoCloseable {
    public val first: ClipPlayback = engine.open(first, ClipRole.MAIN)
    public val second: ClipPlayback = engine.open(second, ClipRole.SECOND)
    private val leading = FilmPiece(first, loop = false).clock
    private val following = FilmPiece(second, loop = false).clock
    private val rule = InStep(following)

    /** The frame of the first film for which the second was last made to stand. */
    private var stood = NO_FRAME

    init {
        settle(sent = false)
    }

    public fun play() {
        first.play()
        settle(sent = false)
    }

    public fun pause() {
        first.pause()
        settle(sent = false)
    }

    /** A frame of the first film. */
    public fun seekTo(frame: Int) {
        first.seekTo(frame)
        settle(sent = true)
    }

    /** By frames of the first film. */
    public fun step(frames: Int) {
        first.step(frames)
        settle(sent = false)
    }

    public fun speed(times: Float) {
        first.speed(times)
        second.speed(times)
    }

    /** [nowMs] is any clock that only goes forward. The first film may have stopped by itself since the last call. */
    public fun keep(nowMs: Long) {
        if (!settle(sent = false)) return
        val film = second as? Follower ?: return
        val moment = moment()
        if (film.place(moment)) {
            rule.await()
            return film.nudge(EVEN)
        }
        when (val order = rule.look(nowMs, film.millis() - moment)) {
            Order.Leave -> Unit
            is Order.Speed -> film.nudge(order.times)
            is Order.Jump -> film.nudge(EVEN).also { second.seekTo(following.frameAt(moment + order.leadMs)) }
        }
    }

    override fun close() {
        second.close()
        first.close()
    }

    /** True when both run. [sent] when the first film has jumped, so that the second has to jump as well. */
    private fun settle(sent: Boolean): Boolean {
        if (first.state.value != PlaybackState.Playing) return stand()
        stood = NO_FRAME
        val moment = moment()
        val state = second.state.value
        val left = following.durationMs - moment
        if (!sent && state == PlaybackState.Ended && left <= rule.reach) return false
        if (moment < START || left <= START) return hold(moment)
        if (sent || state != PlaybackState.Playing) {
            rest()
            second.seekTo(following.frameAt(moment))
            second.play()
        }
        return second.state.value == PlaybackState.Playing
    }

    private fun stand(): Boolean {
        val frame = first.frame()
        if (frame == stood) return false
        stood = frame
        return hold(leading.millisAt(frame) + offsetMs)
    }

    private fun hold(moment: Long): Boolean {
        rest()
        second.pause()
        val frame = following.frameAt(moment)
        if (second.frame() != frame) second.seekTo(frame)
        return false
    }

    private fun rest() {
        rule.rest()
        (second as? Follower)?.nudge(EVEN)
    }

    /** Where the second film should be. */
    private fun moment() = ((first as? Follower)?.millis() ?: leading.millisAt(first.frame())) + offsetMs
}
