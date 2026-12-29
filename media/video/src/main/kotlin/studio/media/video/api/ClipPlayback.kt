package studio.media.video.api

import android.view.Surface
import kotlinx.coroutines.flow.StateFlow
import studio.kernel.AssetId

public sealed interface PlaybackState {
    public data object Opening : PlaybackState

    public data object Ready : PlaybackState

    public data object Playing : PlaybackState

    public data class Paused(
        val frame: Int,
    ) : PlaybackState

    public data object Ended : PlaybackState

    /** The clip cannot run at all, not even as stills. A lost decoder is not a failure, see [ClipPlayback.live]. */
    public data class Failed(
        val reason: String,
    ) : PlaybackState
}

/** Time is counted in frames of the clip. All calls come from the main thread. */
public interface ClipPlayback {
    /** Changes of state only. Ask [frame] while drawing, it is never pushed. */
    public val state: StateFlow<PlaybackState>

    /**
     * True while the attached surface shows this clip's own picture. While it is false, draw the still that belongs to
     * [frame]: the first picture has not come yet, no decoder is free, or the decoder was lost. The clock runs on all
     * the same, so a question about a frame has one answer on every phone.
     */
    public val live: StateFlow<Boolean>

    public fun frame(): Int

    public fun attach(surface: Surface)

    /** Gives the surface back. The clip goes on without a picture until somebody pauses it. */
    public fun detach()

    public fun play()

    public fun pause()

    /** Lands exactly on the frame, held inside the clip. A playing clip plays on from there. */
    public fun seekTo(frame: Int)

    /** Pauses and moves by single frames, back when negative. */
    public fun step(frames: Int)

    /** Normal or half. Anything else changes nothing. */
    public fun speed(times: Float)

    public fun close()
}

/** Pieces of film that join without a gap. [frame] counts inside the [current] piece. */
public interface ClipSequence : ClipPlayback {
    /**
     * Right whenever it is asked. To whoever only collects it, a decoder tells the change by itself; stills have nobody
     * who would, so ask [frame] while drawing.
     */
    public val current: StateFlow<AssetId>

    /**
     * Puts a piece behind the others. A looping piece finishes the pass it is in and then gives way. After the end the
     * new piece begins at once.
     */
    public fun next(
        clip: ClipRef,
        loop: Boolean = false,
    )
}
