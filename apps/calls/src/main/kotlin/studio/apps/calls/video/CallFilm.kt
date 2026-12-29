package studio.apps.calls.video

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipSequence
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.script.model.story.CallReel
import studio.script.model.story.VideoCall.Piece

/**
 * Puts every piece of a filmed call behind the one on the screen, so that the player never sees a joint. After her words
 * the waiting face comes back by itself. A clip that is missing or broken takes the film away and leaves the still:
 * the call goes on, and the next good piece brings the picture back.
 */
internal class CallFilm(
    private val engine: VideoEngine,
    private val reel: CallReel,
    private val clips: (AssetId) -> ClipRef?,
) {
    private val playing = MutableStateFlow<ClipSequence?>(null)
    private var face: Piece? = null
    private var speaking: ClipRef? = null

    /** What the surface shows. Null: the still. A new value only at the first piece, after a fault, or when the player hurried. */
    val screen: StateFlow<ClipSequence?> = playing.asStateFlow()

    /** The story has reached [pc]. */
    fun reach(pc: Int) {
        val piece = reel.at(pc) ?: return
        if (piece.loop) wait(piece) else speak(piece)
    }

    fun close() {
        playing.value?.close()
        playing.value = null
    }

    private fun wait(piece: Piece) {
        // While she speaks this face is already queued behind her words.
        val queued = piece == face
        face = piece
        if (!queued) play(piece)
    }

    private fun speak(piece: Piece) {
        play(piece)
        face = reel.ahead(reel.lines(piece).lastOrNull() ?: piece.at).singleOrNull { it.loop } ?: face
        val waiting = face?.let { clips(it.clip) } ?: return
        playing.value?.next(waiting, loop = true)
    }

    private fun play(piece: Piece) {
        val clip = clips(piece.clip) ?: return close()
        val now = playing.value?.takeIf { it.state.value !is PlaybackState.Failed }
        if (now == null || stillSpeaking(now)) cut(clip, piece.loop) else now.next(clip, piece.loop)
        speaking = clip.takeUnless { piece.loop }
    }

    private fun stillSpeaking(now: ClipSequence): Boolean {
        // The frame first: asking for it is what brings the name of the piece up to date.
        val frame = now.frame()
        val clip = speaking?.takeIf { it.assetId == now.current.value } ?: return false
        return (clip.frameCount - frame) * SECOND > NEARLY_OVER * clip.fps
    }

    private fun cut(
        clip: ClipRef,
        loop: Boolean,
    ) {
        playing.value = engine.sequence(clip, loop).also { it.play() }
    }

    private companion object {
        const val SECOND = 1_000

        // Milliseconds. A piece this close to its end is left to end.
        const val NEARLY_OVER = 400
    }
}
