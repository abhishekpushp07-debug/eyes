package studio.app.debug

import android.Manifest
import android.app.Application
import android.media.AudioManager
import android.os.Looper
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class, qualifiers = "w412dp-h915dp-mdpi")
internal class HapticAuditionTest {
    @Test
    fun pauseStopsPlaybackAndResumeRequiresAFreshAction() =
        samples {
            val old = pressRing()
            owner.pause()
            assertFalse(motor.isVibrating)
            // The old control remains attached until the next frame. Its session has already ended.
            assertTrue(old.click())
            assertFalse(motor.isVibrating)
            owner.resume()
            settle()
            assertRetired(old)
            pressRing()
        }

    @Test
    fun collapseDisableAndExitCancelPlaybackAndRetireTheSample() =
        samples {
            val collapsed = pressRing()
            expandOrCollapse()
            assertRetired(collapsed)
            expandOrCollapse()
            val beforeDisable = pressRing()
            enabled.value = false
            settle()
            assertRetired(beforeDisable)
            val disabled = pressRing(expectedPlayback = false)
            enabled.value = true
            settle()
            assertRetired(disabled)
            pressRing()
            view.disposeComposition()
            assertFalse(view.hasComposition)
            assertFalse(motor.isVibrating)
        }

    @Test
    fun idleSamplerDoesNotCancelAnotherVibration() =
        samples {
            startOtherVibration()
            owner.pause()
            assertTrue(motor.isVibrating)
            view.disposeComposition()
            assertTrue(motor.isVibrating)
            vibrator.cancel()
        }

    @Test
    fun leavingAfterTheRingEndsDoesNotStopANewerVibration() =
        samples {
            pressRing()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(POST_RING_SECONDS))
            assertFalse(motor.isVibrating)
            startOtherVibration()
            view.disposeComposition()
            assertTrue(motor.isVibrating)
            vibrator.cancel()
        }

    private fun samples(test: Samples.() -> Unit) {
        withAuditionFrames { owner, clock -> Samples(owner, clock).test() }
    }

    private class Control(
        val id: Int,
        val click: () -> Boolean,
    )

    private class Samples(
        val owner: ActivityController<ComponentActivity>,
        private val clock: BroadcastFrameClock,
    ) {
        private val activity = owner.get()
        val view = ComposeView(activity)
        val enabled = mutableStateOf(true)
        val vibrator = checkNotNull(activity.getSystemService(VibratorManager::class.java)).defaultVibrator
        val motor = shadowOf(vibrator)

        init {
            shadowOf(activity.application).grantPermissions(Manifest.permission.VIBRATE)
            val audio = checkNotNull(activity.getSystemService(AudioManager::class.java))
            audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
            motor.setHasVibrator(true)
            activity.setContentView(view)
            view.setContent { StudioTheme { Column { HapticSamples(enabled.value) } } }
            settle()
            expandOrCollapse()
            assertFalse(motor.isVibrating)
        }

        fun settle() {
            repeat(SETTLE_FRAMES) { clock.auditionFrame() }
        }

        fun expandOrCollapse() {
            assertTrue(action("Vibration samples").click())
            settle()
        }

        fun pressRing(expectedPlayback: Boolean = true): Control {
            val press = action("Ring")
            assertTrue(press.click())
            assertEquals(expectedPlayback, motor.isVibrating)
            return press
        }

        fun startOtherVibration() {
            vibrator.vibrate(VibrationEffect.createOneShot(OUTSIDE_MS, VibrationEffect.DEFAULT_AMPLITUDE))
            assertTrue(motor.isVibrating)
        }

        fun assertRetired(old: Control) {
            assertFalse(motor.isVibrating)
            val root = view.getChildAt(FIRST) as RootForTest
            val nodes = root.semanticsOwner.getAllSemanticsNodes(true)
            assertTrue(nodes.none { it.id == old.id })
        }

        private fun action(label: String): Control {
            repeat(MAX_FRAMES) {
                findAction(label)?.let { return it }
                clock.auditionFrame()
            }
            return checkNotNull(findAction(label)) {
                val root = view.getChildAt(FIRST) as RootForTest
                val nodes = root.semanticsOwner.getAllSemanticsNodes(true)
                val controls = nodes.count { it.config.getOrNull(SemanticsActions.OnClick) != null }
                "Missing action for $label, controls=$controls"
            }
        }

        private fun findAction(label: String): Control? {
            val root = view.getChildAt(FIRST) as RootForTest
            val nodes = root.semanticsOwner.getAllSemanticsNodes(true)
            val control =
                nodes.singleOrNull {
                    it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text == label
                } ?: return null
            val click = control.config.getOrNull(SemanticsActions.OnClick)?.action ?: return null
            return Control(control.id, click)
        }
    }

    private companion object {
        const val FIRST = 0
        const val MAX_FRAMES = 20
        const val SETTLE_FRAMES = 3
        const val POST_RING_SECONDS = 1L
        const val OUTSIDE_MS = 1_000L
    }
}
