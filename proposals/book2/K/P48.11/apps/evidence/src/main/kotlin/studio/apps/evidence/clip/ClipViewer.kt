package studio.apps.evidence.clip

import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine

// One serialized owner per route and surface lifetime. The host owns the surface.
internal class ClipViewer(
    engine: VideoEngine,
    private val clip: ClipRef,
    resume: ClipResume? = null,
) : AutoCloseable {
    private val playback = engine.open(clip)
    val playbackState = playback.state
    private val controls = MutableStateFlow(ClipViewerState())
    val state = controls.asStateFlow()
    private var last = resume?.forClip(clip) ?: 0
    private var prepared = false
    private var poster = true
    private var closed = false
    private var retryClose = false

    init {
        onReady()
    }

    fun attach(surface: Surface) {
        if (!closed) playback.attach(surface)
    }

    // Forward an asynchronous Ready transition here. A seek can itself change state.
    fun onReady() {
        if (closed || prepared || playbackState.value != PlaybackState.Ready) return
        prepared = true
        if (last != 0) playback.seekTo(last)
    }

    // Only the host can confirm that the requested picture actually replaced the poster.
    fun drawFrame(firstPresented: Int = POSTER): Int {
        if (closed || !prepared || (poster && firstPresented != last)) return POSTER
        val at = playback.frame()
        // Sampling can deliver Ended and close the viewer before this call returns.
        if (closed) return POSTER
        val status = playbackState.value
        if (status is PlaybackState.Failed || status == PlaybackState.Opening || at !in 0 until clip.frameCount) {
            poster = true
            return POSTER
        }
        if (poster && at != last) return POSTER
        poster = false
        last = at
        return at
    }

    fun togglePlay() {
        if (closed || poster) return
        when (playbackState.value) {
            PlaybackState.Playing -> playback.pause()
            PlaybackState.Ready, is PlaybackState.Paused, PlaybackState.Ended -> playback.play()
            PlaybackState.Opening, is PlaybackState.Failed -> Unit
        }
    }

    fun tap() {
        if (!closed) controls.value = state.value.copy(controls = !state.value.controls)
    }

    fun toggleWords() {
        if (!closed) controls.value = state.value.copy(words = !state.value.words)
    }

    fun toggleSpeed() {
        if (closed || poster) return
        val half = !state.value.halfSpeed
        playback.speed(if (half) 0.5f else 1f)
        if (closed) return
        controls.value = state.value.copy(halfSpeed = half)
    }

    fun resumePoint(): ClipResume = ClipResume(clip, last)

    override fun close() {
        if (closed && !retryClose) return
        // Retire controls before callbacks. Only a thrown close permits a later retry.
        closed = true
        retryClose = false
        try {
            playback.close()
        } catch (failure: Throwable) {
            retryClose = true
            throw failure
        }
    }

    companion object {
        const val POSTER = -1
    }
}
