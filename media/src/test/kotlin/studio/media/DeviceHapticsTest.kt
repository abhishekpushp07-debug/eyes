package studio.media

import android.Manifest
import android.os.VibratorManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.media.haptics.DeviceHaptics
import studio.media.haptics.Pattern

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DeviceHapticsTest : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this)

    @Test
    fun activeHardwareStopsAtPauseEvenBeforeForegroundSettingsChange() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.VIBRATE)
        val vibrator = requireNotNull(app.getSystemService(VibratorManager::class.java)).defaultVibrator
        val motor = shadowOf(vibrator)
        motor.setHasVibrator(true)
        val pulse = Pattern(emptyList(), longArrayOf(DURATION), intArrayOf(AMPLITUDE))
        val touch = DeviceHaptics(app, pulse)
        touch.bind(lifecycle)
        touch.configure(foreground = true, on = true, lightTouch = false)
        lifecycle.currentState = Lifecycle.State.STARTED
        touch.play(pulse)
        check(!motor.isVibrating)
        lifecycle.currentState = Lifecycle.State.RESUMED
        touch.play(pulse)
        check(motor.isVibrating)
        lifecycle.currentState = Lifecycle.State.STARTED
        check(!motor.isVibrating)
        touch.play(pulse, ring = true)
        check(!motor.isVibrating)
        lifecycle.currentState = Lifecycle.State.RESUMED
        touch.play(pulse)
        check(motor.isVibrating)
        touch.close()
        touch.configure(foreground = true, on = true, lightTouch = false)
        touch.play(pulse, ring = true)
        check(!motor.isVibrating)
    }

    private companion object {
        const val DURATION = 120L
        const val AMPLITUDE = 180
    }
}
