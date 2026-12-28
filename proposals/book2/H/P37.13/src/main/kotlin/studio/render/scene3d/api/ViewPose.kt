package studio.render.scene3d.api

/** Standalone P37.02 value contract. Omit this file when using the shared viewer API. */
public data class ViewPose(
    val yaw: Float,
    val pitch: Float,
    val distance: Float,
    val state: String?,
    val lightAzimuth: Float,
    val lightElevation: Float,
)
