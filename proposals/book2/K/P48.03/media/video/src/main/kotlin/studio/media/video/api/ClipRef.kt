package studio.media.video.api

import studio.kernel.AssetId

public data class ClipRef(
    public val assetId: AssetId,
    public val hasSmall: Boolean,
    public val hasLarge: Boolean,
    public val frameCount: Int,
    public val fps: Int,
)
