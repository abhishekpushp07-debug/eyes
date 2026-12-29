package studio.script.compiler.resolve

import studio.script.model.ir.Body
import studio.script.model.ir.CLIP_KIND
import studio.script.model.ir.MAX_CLIP_SECONDS

/** A bracket payload, dispatched alongside MediaTags.voice. Unmatched input keeps Book 1 warnings. */
@ConsistentCopyVisibility
public data class ClipTag private constructor(public val seconds: Int) : Media {
    public companion object {
        private val duration = Regex("""video, ([0-9]+)\.([0-5][0-9])""")
        private const val SECONDS_PER_MINUTE = 60L

        public fun parse(tag: String): ClipTag? {
            val (minutes, seconds) = duration.matchEntire(tag)?.destructured ?: return null
            val total = (minutes.toIntOrNull() ?: return null) * SECONDS_PER_MINUTE + seconds.toInt()
            return if (total in 1..MAX_CLIP_SECONDS) ClipTag(total.toInt()) else null
        }
    }
}

/** Lower one clip. Forwarding stays in SayMeta and deletion remains a separate event. */
public fun MediaMessage.clipBodyOrNull(): Body.Media? {
    val clip = media.singleOrNull { it != Media.ForwardedLabel } as? ClipTag ?: return null
    return Body.Media(kind = CLIP_KIND, seconds = clip.seconds, caption = caption)
}
