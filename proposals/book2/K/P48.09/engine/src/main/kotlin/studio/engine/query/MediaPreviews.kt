package studio.engine.query

import studio.kernel.Lexicon
import studio.script.model.ir.Body
import studio.script.model.ir.CLIP_KIND
import studio.script.model.ir.MAX_CLIP_SECONDS

/** Visible previews share the voice clock. A chat caption is never passed to the duration template. */
internal class ClipPreview private constructor(val durationMs: Long) : PreviewMedia {
    fun phrase(words: Lexicon, time: String): MediaPreview =
        MediaPreview("clip", words.text(DURATION_KEY, "duration" to time))

    companion object {
        const val DURATION_KEY = "media.video.duration"
        private const val MILLIS = 1000L

        fun from(body: Body.Media): ClipPreview? {
            val seconds = body.seconds ?: return null
            if (body.kind != CLIP_KIND || seconds !in 1..MAX_CLIP_SECONDS) return null
            return ClipPreview(seconds * MILLIS)
        }
    }
}
