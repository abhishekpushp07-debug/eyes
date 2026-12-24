package studio.ui.phone

import androidx.compose.runtime.SideEffect
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.shell.BackHandling
import studio.ui.phone.shell.FocusReporter
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SavedPhone
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.restore
import studio.ui.phone.shell.shellLayers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

// Check the one-shot effects separately from route and focus changes.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ShellNavigationTest {
    private val saves = mutableListOf<SavedPhone<String>>()
    private val focus = mutableListOf<String?>()
    private var pulses = 0
    private var exits = 0
    private val controller = ShellController(PhoneUiState<String>(), { exits++ }, { pulses++ }) { saves.add(it) }
    private val reporter = FocusReporter<String, String>({ _, route -> route }, { it.value }) { focus.add(it) }
    private val slots = sampleSlots(controller::dispatch)

    @Test
    fun navigateWithSemanticsThenRecreate() {
        withShell({
            val state = controller.state
            shellLayers(controller::state, slots, controller::back)
            SideEffect { reporter.observe(state, resumed = true) }
        }) { view ->
            view.tapShell("Unlock")
            view.tapShell("Second")
            controller.back()
            view.settleShell()
            view.tapShell("First")
            view.tapShell("Inbox")
            val before = controller.state
            val gesture = BackHandling(before)
            gesture.cancel()
            gesture.commit(before, controller::back)
            assertSame(before, controller.state)
            controller.dispatch(PhoneAction.ShowOverlay(fixtureQuestion))
            view.settleShell()
            controller.back()
            assertEquals(1, pulses)
            assertNotNull(controller.state.modal)
            view.tapShell("Choose")
            assertEquals(before, controller.state)
            assertEquals(listOf(null, "Other", null, "Inbox", "Detail", null, "Detail"), focus)
        }
        val restored = saves.last().restore { app, _ -> app == fixtureApp }
        withShell({ shellLayers({ restored }, slots, controller::back) }) { view ->
            assertEquals(listOf("Detail"), view.shellText())
        }
        repeat(3) { controller.back() }
        assertEquals(1, exits)
    }
}
