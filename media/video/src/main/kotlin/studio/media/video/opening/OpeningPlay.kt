package studio.media.video.opening

import studio.media.video.api.ClipPlayback
import studio.media.video.api.PlaybackState

private const val FADE_MS = 300L
private const val PATIENCE_MS = 600_000L
private const val SLACK_MS = 2_000L
private const val WHOLE = 1f

/** What stands on the screen: the film, the film giving way (0 to 1), or the phone. */
public sealed interface OpeningState {
    public data object Film : OpeningState

    public data class Leaving(
        val part: Float,
    ) : OpeningState

    public data object Phone : OpeningState
}

/**
 * The film before the first episode. Watched to the end, skipped, broken or left alone for ten minutes, it always comes
 * out at the phone, and nothing brings it back. Ask [state] once a frame. With [calm] nothing fades.
 */
public class OpeningPlay(
    private val playback: ClipPlayback,
    lengthMs: Long,
    private val calm: Boolean = false,
    private val now: () -> Long,
) {
    private var leavesAt: Long? = null
    private var awaySince: Long? = null
    private var phone = false

    // A clip that says it plays and never ends must not keep anybody from the phone. Time away does not count.
    private var latest = now() + lengthMs + SLACK_MS

    init {
        playback.play()
    }

    public fun state(): OpeningState {
        val left = leavesAt ?: return showing()
        val part = if (calm) WHOLE else (now() - left).toFloat() / FADE_MS
        return if (part < WHOLE && !phone) OpeningState.Leaving(part) else land()
    }

    /** Skip and the back gesture are one thing. A second one changes nothing. */
    public fun skip() {
        leavesAt = leavesAt ?: now()
    }

    /** A call, another app or a dark screen. The film waits. */
    public fun away() {
        if (awaySince != null || leavesAt != null) return
        awaySince = now()
        playback.pause()
    }

    public fun back() {
        val since = awaySince ?: return
        val gone = now() - since
        awaySince = null
        latest += gone
        if (gone > PATIENCE_MS) land() else playback.play()
    }

    private fun showing(): OpeningState {
        playback.frame()
        val over = playback.state.value.let { it == PlaybackState.Ended || it is PlaybackState.Failed }
        if (over || (awaySince == null && now() > latest)) skip()
        return if (leavesAt == null) OpeningState.Film else state()
    }

    private fun land(): OpeningState {
        if (!phone) playback.close()
        phone = true
        leavesAt = leavesAt ?: now()
        return OpeningState.Phone
    }
}
