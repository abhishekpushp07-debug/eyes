package studio.apps.evidence.clip

import studio.media.video.api.ClipRef

internal data class ClipViewerState(
    val controls: Boolean = true,
    val words: Boolean = true,
    val halfSpeed: Boolean = false,
)

// A route-local bookmark. Changing the available sizes preserves the frame.
internal data class ClipResume(val clip: ClipRef, val frame: Int) {
    fun forClip(next: ClipRef): Int =
        if (clip.assetId == next.assetId && clip.frameCount == next.frameCount && clip.fps == next.fps &&
            frame in 0 until next.frameCount
        ) frame else 0
}
