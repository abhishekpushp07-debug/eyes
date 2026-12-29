package studio.app.book3

import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import studio.platform.device.HeldTilt
import studio.ui.phone.paper.HandTilt
import studio.ui.phone.paper.LocalHandTilt
import studio.ui.phone.paper.LocalPaperPictures

/** Phase 59: paper as an object. */
internal object P59Wiring : PhaseWiring {
    /** A paper in the hand, in Files as well as on a table, takes its pictures and the tilt of the phone from here. */
    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) {
        val sensors = LocalContext.current.getSystemService(SensorManager::class.java)
        val tilt = remember(sensors) { sensors?.let(::handTilt) }
        val pictures =
            remember(at) {
                at.tools.media
                    ?.images
                    ?.forComparison(at.title, at.pack)
            }
        if (pictures == null) return CompositionLocalProvider(LocalHandTilt provides tilt, content = content)
        CompositionLocalProvider(LocalHandTilt provides tilt, LocalPaperPictures provides pictures, content = content)
    }

    /** The sensor runs from the moment a sheet is taken up until it is put down. */
    private fun handTilt(sensors: SensorManager) =
        HandTilt { moved ->
            val held = HeldTilt(sensors, moved)
            held.observe(lifted = true, resumed = true, reduceMotion = false)
            AutoCloseable { held.observe(lifted = false, resumed = true, reduceMotion = false) }
        }
}
