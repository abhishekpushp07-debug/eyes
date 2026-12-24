package studio.render.scene3d.api

import studio.kernel.AssetId

private const val STRAIGHT = 0.0
private const val OPENING = 3.6
private const val CLOSE = 1.2
private const val FAR = 12.0
private const val BOTTOM = -10.0
private const val TOP = 80.0

@JvmInline
public value class RegionId(
    public val value: String,
)

public data class ModelHotspot(
    val node: String,
    val region: RegionId,
    val radiusMm: Double,
    val altLabel: String,
)

public data class PitchRange(
    val bottom: Double = BOTTOM,
    val top: Double = TOP,
)

/** Angles in degrees, distance and zoom limits in object radii. */
public data class CameraPose(
    val yaw: Double = STRAIGHT,
    val pitch: Double = STRAIGHT,
    val distance: Double = OPENING,
    val zoomRange: ClosedFloatingPointRange<Double> = CLOSE..FAR,
    val pitchRange: PitchRange = PitchRange(),
) {
    public val nearest: Double get() = zoomRange.start
    public val farthest: Double get() = zoomRange.endInclusive
}

public data class ModelRef(
    val asset: AssetId,
    val rig: String = "desk",
    val camera: CameraPose = CameraPose(),
    val hotspots: List<ModelHotspot> = emptyList(),
    val idleTurn: Boolean = false,
)
