package studio.apps.evidence

import android.view.ViewConfiguration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.detail.EvidenceAnswers
import studio.apps.evidence.detail.PinDestination
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DetailActionTest {
    @Test
    fun aPinAnswerWaitsForConfirmationAndRetiresWithTheQuestion() {
        val events = mutableListOf<String>()
        val first = PinDestination("thread", "compare", true, requiresConfirmation = true)
        var open by mutableStateOf(listOf(first))
        val answers = EvidenceAnswers({ open }, events::add, { target, pin -> events += "$target $pin" })
        withShell({ StudioTheme { answers.Answers("pin", "Station clock") } }) { view ->
            fun click() = view.shellNodes().single { it.config.contains(SemanticsActions.OnClick) }

            fun offer(): () -> Boolean {
                assertTrue(assertNotNull(click().config[SemanticsActions.OnClick].action)())
                view.settleShell()
                val text = view.shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
                assertTrue(text.any { "Station clock" in it.text })
                assertFalse(assertNotNull(click().config[SemanticsActions.OnClick].action)())
                view.advanceShell(ViewConfiguration.getDoubleTapTimeout().toLong())
                view.settleShell()
                val ready = click().config
                assertFalse(ready.contains(SemanticsProperties.Disabled))
                assertTrue(events.isEmpty())
                return assertNotNull(ready[SemanticsActions.OnClick].action)
            }
            val retired = offer()
            open = listOf(first.copy(interaction = "replacement"))
            view.settleShell()
            val confirm = offer()
            assertFalse(retired())
            assertTrue(events.isEmpty())
            assertTrue(confirm())
            assertFalse(confirm())
            assertEquals(listOf("thread", "replacement pin"), events)
        }
    }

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
