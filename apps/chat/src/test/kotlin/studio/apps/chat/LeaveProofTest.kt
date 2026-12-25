package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A proof of the first episode in the mounted chat. The player may leave it, and may come back to it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LeaveProofTest {
    private val plan = ProofPacks()

    @Test
    fun theWayPastAProofStandsBesideItsLineAndTheStoryGoesOn() =
        atProof { view, open ->
            assertFalse(open.says(view, LexKeys.PROOF_LEAVE))
            view.settleChat(AFTER_THE_WAIT)
            assertTrue(open.says(view, LexKeys.PROOF_STRIP))
            open.leave(view)
            assertNotNull(open.session.state.value.director.ready)
            assertTrue(open.says(view, LexKeys.PROOF_STRIP))
            assertFalse(open.says(view, LexKeys.PROOF_LEAVE))
        }

    @Test
    fun aProofThatWasLeftIsTakenUpAgainFromItsLineAndTheReadyLineWaits() =
        atProof { view, open ->
            view.settleChat(AFTER_THE_WAIT)
            open.leave(view)
            open.tap(view, LexKeys.PROOF_STRIP)
            assertTrue(open.says(view, LexKeys.EVIDENCE_PICKER_TITLE))
            view.press(open.piece)
            view.settleChat(SENT)
            open.settle(view)
            val input = open.slot.committed(open.session).last()
            assertEquals(open.piece, (input as Input.Present).pin.value.let(open::title))
            assertNull(open.session.state.value.interaction)
            assertNotNull(open.session.state.value.director.ready)
        }

    @Test
    fun closingTheEvidenceBringsTheReadyLineBack() =
        atProof { view, open ->
            view.settleChat(AFTER_THE_WAIT)
            open.leave(view)
            val made = open.session.state.value.committedInputs
            open.tap(view, LexKeys.PROOF_STRIP)
            assertFalse(open.says(view, LexKeys.LIVE_SEND))
            view.dismissSheet()
            assertTrue(open.says(view, LexKeys.LIVE_SEND))
            assertEquals(made, open.session.state.value.committedInputs)
        }

    @Test
    fun theEvidenceHasTheWayPastTheProofAtItsFoot() =
        atProof { view, open ->
            view.openEvidence(open.lexicon)
            open.leave(view)
            assertNotNull(open.session.state.value.director.ready)
            assertFalse(open.says(view, LexKeys.EVIDENCE_PICKER_TITLE))
        }

    /** The setting turns off the word that something waits, never the way past it. */
    @Test
    fun aPlayerWithoutHintsStillGetsPast() =
        atProof(hints = false) { view, open ->
            view.settleChat(AFTER_THE_WAIT)
            assertFalse(open.says(view, LexKeys.PROOF_STRIP))
            open.leave(view)
        }

    private inner class Open(
        val slot: ExchangeSlot,
        val session: TitleSession,
        val lexicon: Lexicon,
    ) {
        val index = assertNotNull(session.state.value.interaction).index
        val piece =
            plan.episode.interactions[index]
                .options
                .first()
                .pins
                .first()
                .value
                .let(::title)

        fun title(key: String): String =
            plan.episode.pins
                .single { it.id.value == key }
                .title

        fun says(
            view: ComposeView,
            key: String,
        ): Boolean = view.visibleLabels().any { it == lexicon.text(key) }

        fun tap(
            view: ComposeView,
            key: String,
        ) {
            SemanticDriver(view).tap(lexicon.text(key))
            settle(view)
        }

        fun leave(view: ComposeView) {
            val before = slot.committed(session)
            tap(view, LexKeys.PROOF_LEAVE)
            assertEquals(before + Input.Dismiss(index), slot.committed(session))
        }

        fun settle(view: ComposeView) {
            slot.timer.settle(session)
            view.layoutChat()
            view.layoutChat()
        }
    }

    private fun atProof(
        hints: Boolean = true,
        check: (ComposeView, Open) -> Unit,
    ) = ExchangeSlot(plan.title, plan.episode).use { slot ->
        val session = slot.open()
        slot.replayTo(session, plan.episode, Presentation.PROOF)
        val thread = assertNotNull(assertNotNull(session.state.value.interaction).anchor).thread
        session.intent(Intent.Focus(OpContext.InThread(thread)))
        session.intent(Intent.SetPace(Pace.NORMAL))
        slot.timer.advanceUntilIdle()
        val proof = ProofShotPicker(plan.episode, session.selectors)
        val graph = InstalledChat(session, plan.title, plan.episode, tools = ChatTools(proof = proof))
        graph.services.hints = { hints }
        val app =
            plan.title.cast.threads
                .single { it.id == thread }
                .host
        val kind =
            plan.title.manifest.apps
                .single { it.id == app }
                .kind
        val plugin = ChatPlugins.forTitle(plan.title).single { it.kind == kind }
        withConversation(content = {
            CompositionLocalProvider(LocalStudioLexicon provides graph.host.lex) {
                StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(app, thread), graph.host) }
            }
        }) { view ->
            slot.timer.advanceUntilIdle()
            view.layoutChat()
            check(view, Open(slot, session, graph.host.lex))
        }
        graph.host.close()
        slot.release(session)
    }

    private fun ComposeView.openEvidence(lexicon: Lexicon) {
        val label = lexicon.text(LexKeys.EVIDENCE_ATTACH)
        val actions = chatNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        assertTrue(actions.first { it.label == label }.action())
        layoutChat()
        layoutChat()
    }

    private fun ComposeView.press(card: String) {
        val tile = chatNodes().single { card in it.chatLabel().orEmpty() && !it.boundsInRoot.isEmpty }
        assertTrue(assertNotNull(tile.config[SemanticsActions.OnClick].action)())
        layoutChat()
    }

    private fun ComposeView.dismissSheet() {
        val close = chatNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.Dismiss)?.action }
        assertTrue(close())
        settleChat(SENT)
        layoutChat()
    }

    private companion object {
        /** More than twenty-five seconds without a touch. */
        const val AFTER_THE_WAIT = 1_600
        const val SENT = 40
    }
}
