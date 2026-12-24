package studio.ui.phone

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellSlots
import studio.ui.phone.shell.shellLayers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BackPreviewTest {
    private val controller =
        ShellController(
            PhoneUiState<String>(locked = false),
            { error("Unexpected leave") },
            { error("Unexpected pulse") },
            {},
        )
    private val owners = mutableListOf<Lifecycle>()
    private val slots =
        ShellSlots<String>(
            {},
            {
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                SideEffect { owners.add(lifecycle) }
                BasicText("Home")
            },
            { BasicText(it.route) },
            {},
            {},
        )

    @Test
    fun cancellationDisposesTheInertPreviewAndOnlyCommitActivatesIt() {
        controller.dispatch(PhoneAction.OpenApp(fixtureApp, "Inbox"))
        val start = controller.state
        withShell({ shellLayers(controller::state, slots, controller::back) }) { view ->
            val back = (view.context as ComponentActivity).onBackPressedDispatcher
            val edge = BackEventCompat(ORIGIN, ORIGIN, ORIGIN, BackEventCompat.EDGE_LEFT)
            val drag = BackEventCompat(ORIGIN, ORIGIN, HALF, BackEventCompat.EDGE_LEFT)
            back.dispatchOnBackStarted(edge)
            back.dispatchOnBackProgressed(drag)
            view.settleShell()
            val preview = owners.last()
            assertEquals(Lifecycle.State.CREATED, preview.currentState)
            assertEquals(listOf("Inbox"), view.shellText())
            back.dispatchOnBackCancelled()
            view.settleShell()
            assertSame(start, controller.state)
            assertEquals(Lifecycle.State.DESTROYED, preview.currentState)
            assertEquals(listOf("Inbox"), view.shellText())
            back.dispatchOnBackStarted(edge)
            back.dispatchOnBackProgressed(drag)
            view.settleShell()
            val second = owners.last()
            assertEquals(Lifecycle.State.CREATED, second.currentState)
            back.onBackPressed()
            view.settleShell()
            assertEquals(Lifecycle.State.DESTROYED, second.currentState)
            assertEquals(Lifecycle.State.RESUMED, owners.last().currentState)
            assertEquals(listOf("Home"), view.shellText())
        }
    }

    @Test
    fun replacingAConversationBeforeTheNextFrameInvalidatesTheDrag() {
        controller.dispatch(PhoneAction.OpenApp(fixtureApp, "Inbox"))
        withShell({ shellLayers(controller::state, slots, controller::back) }) { view ->
            val back = (view.context as ComponentActivity).onBackPressedDispatcher
            val edge = BackEventCompat(ORIGIN, ORIGIN, ORIGIN, BackEventCompat.EDGE_LEFT)
            val drag = BackEventCompat(ORIGIN, ORIGIN, HALF, BackEventCompat.EDGE_LEFT)
            for (cancel in listOf(false, true)) {
                back.dispatchOnBackStarted(edge)
                back.dispatchOnBackProgressed(drag)
                view.settleShell()
                val preview = owners.last()
                assertEquals(Lifecycle.State.CREATED, preview.currentState)
                val next = if (cancel) "Second" else "First"
                controller.dispatch(PhoneAction.OpenApp(fixtureApp, next))
                val replacement = controller.state
                // Both routes pop to Home. No composition frame separates replacement and delivery.
                if (cancel) back.dispatchOnBackCancelled() else back.onBackPressed()
                view.settleShell()
                assertSame(replacement, controller.state)
                assertEquals(listOf(next), view.shellText())
                assertEquals(Lifecycle.State.DESTROYED, preview.currentState)
            }
            back.onBackPressed()
            view.settleShell()
            assertEquals(listOf("Home"), view.shellText())
        }
    }

    private companion object {
        const val ORIGIN = 0f
        const val HALF = 0.5f
    }
}
