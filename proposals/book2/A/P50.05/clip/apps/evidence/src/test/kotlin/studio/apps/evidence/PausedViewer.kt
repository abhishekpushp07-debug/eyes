package studio.apps.evidence

import android.view.Surface
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import studio.apps.evidence.clip.ClipResume
import studio.apps.evidence.clip.ClipViewer
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine

class PausedViewer private constructor(engine: VideoEngine, clip: ClipRef, resume: ClipResume?) {
    constructor(engine: VideoEngine, clip: ClipRef, prior: PausedViewer? = null) :
        this(engine, clip, prior?.viewer?.resumePoint())

    private val viewer: ClipViewer = ClipViewer(engine, clip, resume).apply {
        attach(Surface())
    }
    val state get() = viewer.playbackState.value
    val bookmark get() = viewer.resumePoint().frame

    fun draw(first: Int = ClipViewer.POSTER) = viewer.drawFrame(first)
    fun toggle() = viewer.togglePlay()
    fun close() = viewer.close()

    // Test-only route storage. A pause must already be visible before the process can die.
    fun persist(file: File, route: String, revision: Int) {
        val (clip, frame) = viewer.resumePoint()
        check(state == PlaybackState.Paused(frame) && viewer.drawFrame() == frame)
        FileOutputStream(file).use { out ->
            with(DataOutputStream(out)) {
                writeUTF(route)
                writeInt(revision)
                writeUTF(clip.assetId.value)
                writeInt(clip.frameCount)
                writeInt(clip.fps)
                writeInt(frame)
                flush()
            }
            out.fd.sync()
        }
    }

    companion object {
        fun restore(engine: VideoEngine, clip: ClipRef, file: File, route: String, revision: Int): PausedViewer {
            val saved = DataInputStream(file.inputStream()).use { input ->
                if (input.readUTF() != route || input.readInt() != revision) return@use null
                val old = clip.copy(
                    assetId = AssetId(input.readUTF()),
                    frameCount = input.readInt(),
                    fps = input.readInt(),
                )
                ClipResume(old, input.readInt()).also { check(input.read() == -1) }
            }
            return PausedViewer(engine, clip, saved)
        }
    }
}
