@file:Suppress("MagicNumber") // Places counted by hand, and how long he listens.

package studio.surfaces

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAccessibilityRecord
import studio.script.model.ir.Target
import kotlin.test.assertEquals

/** The room for a player without eyes: what the phone's own reader says by itself, wherever his finger is. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HearingHeardTest {
    /** The paper has left his hand, and nobody answers yet. He hears that it lies there and that another place waits. */
    @Test
    fun heHearsThatHisFirstProofLiesThere() =
        listening(chain) {
            laid(GATE_BOOK, VAN)
            assertEquals(listOf(GATE), heard())
            assertEquals(1, screen.readAloud().count { it == GATE }, "He finds it once")
        }

    /** Every place of three says it once, when something comes to lie in it, and not again when he looks at another paper. */
    @Test
    fun everyProofIsHeardOnce() =
        listening(chainQuestion(setOf(vanLine, Target.File(ticket)), voices = 3)) {
            laid(GATE_BOOK, VAN)
            assertEquals(listOf("Proof 1 of 3: Gate book. $VAN"), heard())
            pull(TICKET)
            pick(words("hearing.paper.back"))
            screen.advance(OVER)
            assertEquals(emptyList(), heard(), "He has only looked at a paper")
            laid(TICKET, WEIGHT)
            assertEquals(listOf("Proof 2 of 3: Weighbridge ticket. $WEIGHT"), heard())
        }

    /** When the bench has something to say of his proofs, nothing else speaks into it. */
    @Test
    fun theBenchIsHeardEveryTimeAndAlone() =
        listening(chain) {
            laid(GATE_BOOK, VAN)
            val _ = heard()
            laid(GATE_BOOK, LOCKED)
            assertEquals(listOf("Both of these stand in one place: Gate book."), heard())
            laid(TICKET, WEIGHT)
            assertEquals(listOf(words("hearing.bench.full")), heard())
            nodes().single { it.description.startsWith("Proof 1 ") }.activate()
            screen.advance(OVER)
            assertEquals(emptyList(), heard(), "He has taken one out")
        }

    private fun Desk.laid(
        paper: String,
        line: String,
    ) {
        pull(paper)
        if (nodes().none { it.label == line && it.selected }) pick(line)
        lay()
        screen.advance(OVER)
    }

    private fun listening(
        question: HearingQuestion,
        play: Desk.() -> Unit,
    ) {
        shadowOf(manager()).run {
            setEnabledAccessibilityServiceList(
                listOf(AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }),
            )
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }
        sit(question, play = play)
    }

    /** What the places that speak for themselves have said since he last listened. The page that comes back says its newest line again. */
    private fun Desk.heard(): List<String> {
        val live = nodes().filter { it.live }.associateBy { it.id }
        val sent = shadowOf(manager()).sentAccessibilityEvents
        val new = sent.drop(listened)
        listened = sent.size
        return new
            .filter { it.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED }
            .mapNotNull { live[Shadow.extract<ShadowAccessibilityRecord>(it).virtualDescendantId] }
            .map { it.description.ifEmpty { it.label } }
            .filterNot { it.startsWith("Line ") }
    }

    private var listened = 0
    private val SemanticsNode.selected: Boolean get() = config.getOrNull(SemanticsProperties.Selected) == true
    private val SemanticsNode.live: Boolean get() =
        config.getOrNull(SemanticsProperties.LiveRegion) ==
            LiveRegionMode.Polite

    private fun manager(): AccessibilityManager =
        checkNotNull(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))

    private companion object {
        const val OVER = 1_000L
        const val VAN = "21:12, in, one van"
        const val LOCKED = "21:30, gate locked"
        const val WEIGHT = "One van, 21:12, gross 2,140 kg."
        const val GATE = "Proof 1 of 2: Gate book. $VAN"
        val chain = chainQuestion(setOf(vanLine, Target.File(ticket)))
    }
}
