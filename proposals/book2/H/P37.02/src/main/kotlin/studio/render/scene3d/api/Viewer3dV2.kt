package studio.render.scene3d.api

public data class ViewPose(
    val yaw: Float,
    val pitch: Float,
    val distance: Float,
    val state: String?,
    val lightAzimuth: Float,
    val lightElevation: Float,
)

public interface Viewer3dV2 : Viewer3d {
    public fun state(id: String)
    public fun light(azimuth: Float, elevation: Float)
    public fun pose(): ViewPose
    public fun restore(pose: ViewPose)
    public suspend fun snapshot(width: Int, height: Int): IntArray?
}
