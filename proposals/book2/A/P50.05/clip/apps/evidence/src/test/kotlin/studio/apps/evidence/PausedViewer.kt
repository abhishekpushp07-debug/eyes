package studio.apps.evidence

import android.view.Surface
import studio.apps.evidence.clip.ClipViewer
import studio.media.video.api.ClipRef
import studio.media.video.api.VideoEngine

class PausedViewer(engine: VideoEngine, clip: ClipRef, prior: PausedViewer? = null) {
    private val viewer: ClipViewer = ClipViewer(engine, clip, prior?.viewer?.resumePoint()).apply {
        attach(Surface())
    }
    val state get() = viewer.playbackState.value
    val bookmark get() = viewer.resumePoint().frame

    fun draw(first: Int = ClipViewer.POSTER) = viewer.drawFrame(first)
    fun toggle() = viewer.togglePlay()
    fun close() = viewer.close()
}
