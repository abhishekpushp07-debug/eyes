package studio.media.video.api

import studio.kernel.AssetId
import studio.script.model.story.FrameClock

/** One film, by name. Both sizes carry the same frames, so a frame number means the same picture in either. */
public data class ClipRef(
    val assetId: AssetId,
    val hasSmall: Boolean,
    val hasLarge: Boolean,
    val frameCount: Int,
    val fps: Int,
) {
    /** Null when the numbers are none a film can have. Such a clip opens as [PlaybackState.Failed]. */
    public val clock: FrameClock? get() = FrameClock.of(frameCount, fps)
}
