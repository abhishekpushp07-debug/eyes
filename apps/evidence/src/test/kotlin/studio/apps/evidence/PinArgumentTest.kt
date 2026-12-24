package studio.apps.evidence

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.detail.DetailActions
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.EvidenceAnswers
import studio.apps.evidence.detail.MountedPinDetail
import studio.apps.evidence.detail.PinDestination
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PinArgumentTest {
    private val pin = HeldPin("map", "Map", "Letter", PinSource("first", "Letter", null, "Start"), false)
    private val use = Lexicons.defaults.text(LexKeys.ARGUMENT_USE)
    private val ordinary = Lexicons.defaults.text(LexKeys.EVIDENCE_USE)
    private val answers =
        EvidenceAnswers(
            { listOf(PinDestination("chat", "proof", true)) },
            { error("Unexpected navigation") },
            { _, _ -> error("Unexpected proof submission") },
        )

    @Test
    fun aPendingSlotReplacesTheAnswerButtonOnlyForAnEligibleGrant() {
        val selection = Requests()
        val item = mutableStateOf(pin)
        val controls = DetailActions(back = {})
        val actions = EvidenceActions(answers = answers)
        withShell({
            StudioTheme {
                CompositionLocalProvider(LocalArgumentLinks provides selection) {
                    MountedPinDetail(item.value, controls, actions, null)
                }
            }
        }) { view ->
            assertNotNull(view.pressFor(ordinary))
            assertNull(view.pressFor(use))
            selection.waiting.value = true
            item.value = pin.copy(player = true)
            view.settleShell()
            assertNull(view.pressFor(use))
            item.value = pin
            view.settleShell()
            assertNull(view.pressFor(ordinary))
            assertTrue(selection.accepted.isEmpty())
            assertTrue(assertNotNull(view.pressFor(use)).invoke())
            assertEquals(listOf<Target>(Target.Pin(PinId(pin.key))), selection.accepted)
            view.settleShell()
            assertNull(view.pressFor(use))
            assertNotNull(view.pressFor(ordinary))
        }
    }

    private fun ComposeView.pressFor(text: String): (() -> Boolean)? =
        shellNodes()
            .singleOrNull { node ->
                node.config.contains(SemanticsActions.OnClick) &&
                    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
            }?.config
            ?.getOrNull(SemanticsActions.OnClick)
            ?.action

    private class Requests : ArgumentOffers {
        val waiting = mutableStateOf(false)
        val accepted = mutableListOf<Target>()

        override fun offer(target: Target): (() -> Boolean)? {
            if (!waiting.value) return null
            return {
                waiting.value = false
                accepted.add(target)
            }
        }
    }
}
