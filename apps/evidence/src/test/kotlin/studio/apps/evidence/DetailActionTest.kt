package studio.apps.evidence

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.detail.EvidenceAnswers
import studio.apps.evidence.detail.PinDestination
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DetailActionTest {
    @Test
    fun revokedAndRepeatedActionsCannotRouteOrSubmit() {
        val events = mutableListOf<String>()
        val destination = PinDestination("thread", "proof", true, "Station")
        var open by mutableStateOf(listOf(destination))
        val links = EvidenceAnswers({ open }, events::add, { target, pin -> events += "$target $pin" })
        withShell({ StudioTheme { links.Answers("pin") } }) { view ->
            fun buttons() = view.shellNodes().filter { it.config.contains(SemanticsActions.OnClick) }
            assertEquals(ONE_DESTINATION, buttons().size)
            open = listOf(destination.copy(acceptsPins = false))
            view.settleShell()
            assertTrue(buttons().isEmpty())
            assertTrue(events.isEmpty())
            open = listOf(destination)
            view.settleShell()
            val current = assertNotNull(buttons().single().config[SemanticsActions.OnClick].action)
            assertTrue(current())
            assertTrue(current())
            assertEquals(listOf("thread", "proof pin"), events)
        }
    }
}

private const val ONE_DESTINATION = 1
