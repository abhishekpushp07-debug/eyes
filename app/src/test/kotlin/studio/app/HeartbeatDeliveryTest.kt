package studio.app

import android.Manifest
import android.app.Application
import android.os.Looper
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.app.cues.Delivery
import studio.testkit.TestDispatchers
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
internal class HeartbeatDeliveryTest {
    @Test
    fun peakAndReminderRespectTheTitleWhilePinFeedbackStaysIndependent() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            shadowOf(owner.get().application).grantPermissions(Manifest.permission.VIBRATE)
            for (mode in listOf("auto", "bound", "off")) checkDelivery(owner, mode)
        }
    }

    private fun checkDelivery(
        owner: ActivityController<ComponentActivity>,
        mode: String,
    ) {
        val activity = owner.get()
        val motor = shadowOf(checkNotNull(activity.getSystemService(VibratorManager::class.java)).defaultVibrator)
        motor.setHasVibrator(true)
        val tasks = TestDispatchers()
        val scope = CoroutineScope(tasks.dispatchers.main)
        val host = RootHost(TestGraph(tasks, TestPacks(emptyList())).graph, scope, null)
        val data = Json.parseToJsonElement("""{"heartbeat":{"mode":"$mode"},"tension":{"rampMs":900}}""").jsonObject
        try {
            Feedback(host, activity, TitleCues(overrides = data)).use { player ->
                player.touch.bind(activity.lifecycle)
                player.visible = true
                player.refresh()
                player.router.tension(PEAK)
                val half = Duration.ofMillis(HALF_RAMP_MS)
                shadowOf(Looper.getMainLooper()).idleFor(half)
                host.tension.tick()
                assertEquals(MIDPOINT, host.tension.level.floatValue)
                shadowOf(Looper.getMainLooper()).idleFor(half)
                val job = scope.launch { player.render() }
                tasks.scheduler.runCurrent()
                assertEquals(mode, mode == "auto", motor.isVibrating)
                assertEquals(PEAK, host.tensionGain)
                job.cancel()
                settle()
                player.router.live("reminder", false, Delivery.VIBRATE)
                assertEquals(mode, mode != "off", motor.isVibrating)
                settle()
                player.router.live("pin.saved", false, Delivery.VIBRATE)
                assertTrue(motor.isVibrating)
                owner.pause()
                player.router.live("pin.saved", false, Delivery.VIBRATE)
                assertFalse(motor.isVibrating)
                owner.resume()
            }
        } finally {
            scope.cancel()
        }
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SETTLE_MS))

    private companion object {
        const val HALF_RAMP_MS = 450L
        const val MIDPOINT = 0.5f
        const val PEAK = 1f
        const val SETTLE_MS = 1200L
    }
}
