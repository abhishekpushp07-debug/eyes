package studio.apps.chat

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ConfirmedReply
import studio.apps.chat.composer.GuardedControls
import studio.apps.chat.composer.InputGuard
import studio.apps.chat.composer.InteractionScope
import studio.apps.chat.composer.PendingArea
import studio.apps.chat.composer.PendingKind
import studio.apps.chat.composer.ReplyGate
import studio.apps.chat.composer.projectInteraction
import studio.engine.query.AnchorView
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Sparse option indices distinguish a chip position from a real engine index.
@Suppress("MagicNumber")
class OpenInteractionTest {
    private val here = ThreadId("current")
    private val elsewhere = ThreadId("elsewhere")
    private val scope = InteractionScope(here, priorRevealed = true, revealedThrough = 12)
    private val request = BottomRequest(here)
    private val asked = mutableListOf<Input.Choose>()
    private val choices = persistentListOf(OptionView(2, "Earlier", true), OptionView(5, "Continue", false))

    private fun view(presentation: Presentation = Presentation.REPLY): InteractionView =
        InteractionView(
            index = 17,
            present = presentation,
            tool = null,
            prompt = "",
            options = choices,
            anchor = null,
            patienceLeft = null,
            dismissible = false,
            hints = 0,
            actTargets = persistentSetOf(),
            context = OpContext.InThread(here),
        )

    private fun accept(input: Input.Choose): ConfirmedReply {
        asked.add(input)
        return ConfirmedReply("Only these words")
    }

    @Test
    fun resolvesOneEnabledPickByEngineIndexAndHoldsOnlyItsConfirmedSpeech() {
        val control = request.projectInteraction(scope, { view() }, ::accept)
        val tray = assertNotNull(control.tray)
        assertEquals(BottomKind.OPTIONS, control.request.resolve())
        assertEquals(choices.map { it.label }, tray.options.map { it.label })
        assertEquals(listOf(false, true), tray.options.map { it.enabled })
        assertTrue(tray.options.all { it.spokenLine == null })
        assertFalse(tray.pick(0, 10))
        assertFalse(tray.pick(2, 10))
        assertTrue(asked.isEmpty())
        assertTrue(tray.pick(1, 10))
        assertFalse(tray.pick(1, 11))
        assertEquals(listOf(Input.Choose(17, 5)), asked)
        assertEquals(BottomKind.COMPOSER, control.request.resolve())
        assertEquals("Only these words", tray.chosen?.ready?.text)
        assertNull(tray.flight(159, 1))
        assertEquals("Only these words", tray.flight(160, 1)?.text)
        assertNull(tray.flight(161, 2))
    }

    @Test
    fun aFullyRevealedQuestionCannotFollowThePlayerIntoAnotherChat() {
        val moved = InteractionScope(elsewhere, priorRevealed = true, revealedThrough = 12)
        val other = request.copy(thread = elsewhere)
        val prompt = view()
        assertNull(other.projectInteraction(moved, { prompt }, ::accept).tray)
        val scene = prompt.copy(context = OpContext.InScene)
        assertNull(request.projectInteraction(scope, { scene }, ::accept).tray)
        val original = request.projectInteraction(scope, { prompt }, ::accept)
        assertNotNull(original.tray)
        assertTrue(asked.isEmpty())
    }

    @Test
    fun selectionOrIncompletePlaybackNeverReadsTheInteraction() {
        val hidden = InteractionScope(here, priorRevealed = false, revealedThrough = 11)
        val selected = request.copy(selected = true)
        val actions = selected.projectInteraction(scope, { error("Under selection") }, ::accept)
        val unseen = request.projectInteraction(hidden, { error("Ahead of playback") }, ::accept)
        assertEquals(BottomKind.ACTIONS, actions.request.resolve())
        assertEquals(BottomKind.COMPOSER, unseen.request.resolve())
        assertNull(actions.tray)
        assertNull(unseen.tray)
        val wrong = request.copy(thread = elsewhere).projectInteraction(scope, { view() }, ::accept)
        assertNull(wrong.tray)
        val stale = request.copy(interaction = PendingArea(here, PendingKind.REPLY, true))
        assertNull(stale.projectInteraction(scope, { null }, ::accept).request.interaction)
        assertTrue(asked.isEmpty())
    }

    @Test
    fun proofUsesItsRevealedAnchorAndCardsAndToolsRequireARoute() {
        val indirect = InteractionScope(elsewhere, priorRevealed = true, revealedThrough = 12)
        val proof = view(Presentation.PROOF).copy(anchor = AnchorView(here, 12))
        val visible = request.projectInteraction(indirect, { proof }, ::accept)
        assertEquals(BottomKind.PROOF, visible.request.resolve())
        assertEquals(BottomKind.COMPOSER, visible.request.copy(proofHints = false).resolve())
        val future = proof.copy(anchor = AnchorView(here, 13))
        assertNull(request.projectInteraction(scope, { future }, ::accept).request.interaction)
        for (mode in listOf(Presentation.CARD, Presentation.TOOL)) {
            val local = request.projectInteraction(scope, { view(mode) }, ::accept)
            assertEquals(BottomKind.TOOL, local.request.resolve())
            assertNull(local.tray)
            assertNull(request.projectInteraction(indirect, { view(mode) }, ::accept).request.interaction)
        }
        for (mode in listOf(Presentation.DIALOG, Presentation.ACTION)) {
            val other = request.copy(readOnly = true).projectInteraction(scope, { view(mode) }, ::accept)
            assertEquals(BottomKind.READ_ONLY, other.request.resolve())
            assertNull(other.tray)
        }
        assertTrue(asked.isEmpty())
    }

    @Test
    fun aRejectedChoiceDoesNotConsumeTheNextValidPressOrStartAnAnimation() {
        val guard = InputGuard { 6 }
        val token = guard.drawn()
        val controls = GuardedControls(guard, token)
        val rejected = request.projectInteraction(scope, { view() }) { null }
        val tray = assertNotNull(rejected.tray)
        assertFalse(controls.option(tray, 1, 0))
        assertNull(tray.chosen)
        assertTrue(tray.open)
        assertTrue(guard.enabled(token, 1))
        val fresh = request.projectInteraction(scope, { view() }) { ConfirmedReply(null) }
        val active = assertNotNull(fresh.tray)
        assertTrue(controls.option(active, 1, 1))
        assertFalse(guard.enabled(token, 2))
        assertFalse(active.open)
        assertNull(active.chosen?.ready)
        assertNull(active.flight(200, 1))
    }

    @Test
    fun changedViewInvalidatesTheOldTrayAndOnlyARefreshedQueryCanReopenIt() {
        var current: InteractionView? = view()
        val old = assertNotNull(request.projectInteraction(scope, { current }, ::accept).tray)
        current = null
        assertFalse(old.pick(1, 1))
        assertTrue(asked.isEmpty())
        current = view().copy(index = 28)
        assertFalse(old.pick(1, 2))
        val fresh = assertNotNull(request.projectInteraction(scope, { current }, ::accept).tray)
        assertTrue(fresh.pick(1, 3))
        assertNotNull(fresh.flight(153, 1))
        val gate = ReplyGate(here, replyOpen = true, priorRevealed = true)
        assertNull(fresh.retryAfterReply(here, gate, setOf(1)) { error("Unconfirmed retry") })
        assertEquals(listOf(Input.Choose(28, 5)), asked)
    }

    @Test
    fun laterClaimSurvivesAnOlderRejection() {
        val guard = InputGuard { 1 }
        val token = guard.drawn()
        val accepted =
            guard.pressIfAccepted(token, 0) {
                assertTrue(guard.press(token, 401) {})
                false
            }
        assertFalse(accepted)
        assertFalse(guard.enabled(token, 402))
        assertTrue(guard.enabled(token, 801))
    }
}
