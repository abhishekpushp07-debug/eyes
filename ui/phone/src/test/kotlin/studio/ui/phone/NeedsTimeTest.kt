package studio.ui.phone

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import studio.ui.phone.clock.needsTime
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals

/** No clock may run for somebody who listens to the screen, moves by a switch, or told the phone that he needs longer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NeedsTimeTest {
    private val frames = ViewFrames()
    private val manager =
        RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)

    @Test
    fun nobodyIsGivenTimeWhoDidNotAskForIt() {
        assertEquals(listOf(false), told {})
        assertEquals(listOf(false), told { serves(takesKeys = false) }, "A password keeper is no switch")
    }

    @Test
    fun whoeverListensMovesByASwitchOrWaitsLongerIsGivenTime() {
        assertEquals(listOf(true), told { shadowOf(manager).setTouchExplorationEnabled(true) })
        shadowOf(manager).setTouchExplorationEnabled(false)
        assertEquals(listOf(true), told { serves(takesKeys = true) })
        shadowOf(manager).setEnabledAccessibilityServiceList(emptyList())
        assertEquals(listOf(true), told { ReflectionHelpers.setField(manager, "mInteractiveUiTimeout", LONGER_MS) })
    }

    /** He turns the reader on in the middle of the evening, and the clock knows it at once. */
    @Test
    fun theReaderMayComeLater() =
        assertEquals(listOf(false, true), told(later = { shadowOf(manager).setTouchExplorationEnabled(true) }) {})

    /** Every answer that was given, in order. */
    private fun told(
        later: () -> Unit = {},
        before: () -> Unit,
    ): List<Boolean> {
        before()
        val told = mutableListOf<Boolean>()
        frames.mount { view ->
            view.setContent {
                val needs = needsTime()
                if (told.lastOrNull() != needs) told += needs
            }
            frames.advance(A_MOMENT)
            later()
            frames.advance(A_MOMENT)
        }
        return told
    }

    private fun serves(takesKeys: Boolean) {
        val service = AccessibilityServiceInfo()
        val takes = AccessibilityServiceInfo.CAPABILITY_CAN_REQUEST_FILTER_KEY_EVENTS
        ReflectionHelpers.callInstanceMethod<Unit>(
            service,
            "setCapabilities",
            ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, if (takesKeys) takes else NONE),
        )
        shadowOf(manager).setEnabledAccessibilityServiceList(listOf(service))
    }

    private companion object {
        const val A_MOMENT = 100L
        const val LONGER_MS = 10_000
        const val NONE = 0
    }
}
