package studio.media.video.api

import android.view.Surface
import kotlinx.coroutines.flow.StateFlow

public sealed interface PlaybackState {
    public data object Opening : PlaybackState
    public data object Ready : PlaybackState
    public data object Playing : PlaybackState
    public data class Paused(public val frame: Int) : PlaybackState
    public data object Ended : PlaybackState
    public data class Failed(public val reason: String) : PlaybackState
}

public interface ClipPlayback {
    public val state: StateFlow<PlaybackState>
    public fun frame(): Int
    public fun attach(surface: Surface)
    public fun detach()
    public fun play()
    public fun pause()
    public fun seekTo(frame: Int)
    public fun step(frames: Int)
    public fun speed(times: Float)
    public fun close()
}
