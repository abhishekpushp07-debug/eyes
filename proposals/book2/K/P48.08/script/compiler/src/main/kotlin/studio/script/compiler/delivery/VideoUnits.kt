package studio.script.compiler.delivery

import studio.kernel.AssetId

/** Complete encoded file sizes supplied after clip validation. Never use the header byte count. */
internal data class ClipBytes(val id: AssetId, val small: Long, val large: Long)
internal data class VideoUnit(val name: String, val shortSide: Int, val files: Map<AssetId, Long>)
internal data class VideoUnits(val episode: Int, val required: VideoUnit, val companion: VideoUnit?)

internal fun cutVideoUnits(episode: Int, requiredName: String, clips: List<ClipBytes>): VideoUnits {
    val companionName = "video_$episode"
    require(episode > 0 && requiredName.isNotBlank() && !requiredName.startsWith("video_"))
    val ordered = clips.sortedBy { it.id.value }
    require(ordered.all { clip ->
        clip.small > 0 && clip.large > 0 && clip.id.value.isNotBlank() &&
            clip.id.value.none { it.isWhitespace() || it.isISOControl() }
    })
    val required = VideoUnit(requiredName, 360, ordered.associate { it.id to it.small })
    require(required.files.size == ordered.size)
    val companion = if (ordered.isEmpty()) null
    else VideoUnit(companionName, 540, ordered.associate { it.id to it.large })
    return VideoUnits(episode, required, companion)
}
