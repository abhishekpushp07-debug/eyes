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

    // The last piece in the row. Whatever stands before it on the screen has to end first.
    private var last: Piece? = null
    private var reached: Int? = null

    /** What the surface shows. Null: the still. A new value only at the first piece, after a fault, or when the player hurried. */
    val screen: StateFlow<ClipSequence?> = playing.asStateFlow()

    /** The story has reached [pc]. A restored call reaches the place of [CallReel.face] first. */
    fun reach(pc: Int) {
        val piece = reel.at(pc) ?: return
        val film = running()
        if (pc == reached && film != null) return
        reached = pc
        if (!piece.loop) {
            speak(piece)
        } else {
            // While she speaks this face is already queued behind her words.
            if (film == null || piece != last) play(piece)
            face = piece
        }
    }

    fun close() {
        playing.value?.close()
        playing.value = null
        last = null
    }

    private fun running(): ClipSequence? = playing.value?.takeIf { it.state.value !is PlaybackState.Failed }

    /** A clip without a length cannot be played, and would take the one before it along. */
    private fun clip(piece: Piece): ClipRef? = clips(piece.clip)?.takeIf { it.clock != null }

    private fun speak(piece: Piece) {
        play(piece)
        val behind = reel.behind(piece)
        // What follows her words by itself needs no face before it: a face stays for a whole pass.
        val waiting = if (behind.isEmpty()) face ?: reel.face(piece.at) else behind.singleOrNull()?.takeIf { it.loop }
        val clip = waiting?.let(::clip) ?: return
        running()?.next(clip, loop = true) ?: return
        face = waiting
        last = waiting
    }

    /** A face never cuts her off. Her words cut everything that would keep them waiting. */
    private fun play(piece: Piece) {
        val clip = clip(piece) ?: return close()
        val now = running()
        if (now == null || (!piece.loop && hurried(now))) {
            playing.value = engine.sequence(clip, piece.loop).also { it.play() }
        } else {
            now.next(clip, piece.loop)
        }
        last = piece
    }

    private fun hurried(now: ClipSequence): Boolean {
        // The frame first: asking for it is what brings the name of the piece up to date.
        val frame = now.frame()
        val shown = clips(now.current.value) ?: return false
        return shown.assetId != last?.clip || (shown.frameCount - frame) * SECOND > NEARLY_OVER * shown.fps
    }

    private companion object {
        const val SECOND = 1_000

        // Milliseconds. A piece this close to its end is left to end.
        const val NEARLY_OVER = 400
    }
}
