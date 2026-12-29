package studio.render.scene3d.filament

import studio.render.scene3d.api.ViewPose

/** Only the key angles change. The rig retains environment, exposure and shadow settings. */
internal data class HeldLight(val yaw: Double, val elevation: Double) {
    val azimuth = yaw.mod(360.0).toFloat().mod(360f)

    fun pose(view: ViewPose): ViewPose = view.copy(lightAzimuth = azimuth, lightElevation = elevation.toFloat())

    fun matches(other: HeldLight): Boolean =
        azimuth == other.azimuth && elevation.toFloat() == other.elevation.toFloat()
}
