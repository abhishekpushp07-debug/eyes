package studio.apps.chat

import kotlinx.coroutines.CoroutineDispatcher
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ConfirmedReply
import studio.apps.chat.composer.OptionTray
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.SessionControls
import studio.apps.chat.live.ChatPlayback
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Synthetic operation indexes and milliseconds around acknowledgement and hold boundaries.
@Suppress("MagicNumber")
class SessionControlsTest {
    private val fixture = ArtworkEpisode()
    private val thread = fixture.thread
    private val ctx = OpContext.InThread(thread)
    private val base = BottomRequest(thread)
    private val choices =
        listOf(
            OptionDef("Try", say = "Hello", result = ChoiceResult.WRONG),
            OptionDef("Pass", result = ChoiceResult.RIGHT),
        )
    private val prompt = InteractionDef(Presentation.REPLY, null, Resolution.RETRY, "Pick", null, choices)
    private var visible = true

    private fun open(send: Boolean = false): VirtualDirector<TitleSession, SessionState> {
        val ops =
            buildList {
                add(Op.Enter(ctx))
                if (send) add(Op.Say(fixture.start.player, Body.Text("Message")))
                add(Op.Ask(0))
                add(Op.Ask(1))
            }
        val pack = EpisodePack(fixture.pack.header, ops, listOf(prompt, prompt))
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.titlePack, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).also { run ->
            run.director.intent(Intent.Unlock())
            run.director.intent(Intent.Focus(ctx))
            run.advance(0)
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.controls(): SessionControls {
        val playback = ChatPlayback(director, director.state.value.playback)
        return SessionControls(playback, scope, { visible }, { nowMs })
    }

    @Test
    fun completionRechecksFocusAndTheOriginalPlayback() {
        open().use { run ->
            val session = run.director
            val controls = run.controls()
            val expected = session.state.value
            val tray = assertNotNull(controls.project(expected, base, thread).tray)
            session.intent(Intent.Focus(null))
            assertTrue(tray.pick(0, 0))
            run.advance(0)
            assertNull(tray.chosen)
            assertFalse(tray.pick(0, 1))
            session.intent(Intent.StartEpisode(fixture.pack.header.episode))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(ctx))
            run.advance(0)
            assertFalse(tray.pick(0, 2))
            assertNull(controls.project(session.state.value, base, thread).tray)
            assertNotNull(run.controls().project(session.state.value, base, thread).tray)
        }
    }

    @Test
    fun openingAnotherChatAndReturningKeepsTheSameQuestionInItsOriginalChat() {
        open().use { run ->
            val session = run.director
            val controls = run.controls()
            val initial = assertNotNull(session.state.value.interaction)
            assertEquals(ctx, initial.context)
            assertNotNull(controls.project(session.state.value, base, thread).tray)
            val other = ThreadId("elsewhere")
            session.intent(Intent.Focus(OpContext.InThread(other)))
            run.advance(0)
            val away = session.state.value
            assertEquals(OpContext.InThread(other), away.director.focus)
            assertEquals(initial, away.interaction)
            assertNull(controls.project(away, BottomRequest(other), other).tray)
            session.intent(Intent.Focus(ctx))
            run.advance(0)
            assertNotNull(controls.project(session.state.value, base, thread).tray)
            assertEquals(initial, session.state.value.interaction)
        }
    }

    @Test
    fun selectedWordsRemainHiddenUntilAcceptedThenRetryDisablesOnlyTheTriedReply() {
        open().use { run ->
            val session = run.director
            val controls = run.controls()
            val tray = assertNotNull(controls.project(session.state.value, base, thread).tray)
            assertTrue(tray.options.all { it.spokenLine == null })
            assertTrue(tray.pick(0, 0))
            assertFalse(tray.pick(1, 0))
            assertTrue(tray.options.none { it.enabled })
            assertNull(tray.chosen)
            run.advanceUntilIdle()
            assertEquals("Hello", tray.chosen?.ready?.text)
            val retry = assertNotNull(controls.project(session.state.value, base, thread).tray)
            assertFalse(retry.options.first().enabled)
            assertFalse(retry.pick(0, run.nowMs))
            assertTrue(retry.pick(1, run.nowMs))
            run.advanceUntilIdle()
            assertNull(assertNotNull(retry.chosen).ready)
            assertEquals(
                1,
                session.state.value.interaction
                    ?.index,
            )
        }
    }

    @Test
    fun pauseAfterSelectionNeverExposesASpokenLine() {
        open().use { run ->
            val controls = run.controls()
            val tray = assertNotNull(controls.project(run.director.state.value, base, thread).tray)
            assertTrue(tray.pick(0, 0))
            visible = false
            run.advanceUntilIdle()
            assertNull(tray.chosen)
            assertFalse(tray.pick(1, run.nowMs))
            assertNull(controls.project(run.director.state.value, base, thread).tray)
        }
    }

    @Test
    fun anExpiredFinishCannotSendAndOnlyTheCurrentReadyTapDoes() {
        open(send = true).use { run ->
            val session = run.director
            val controls = run.controls()
            val first = session.state.value
            val results = mutableListOf<Boolean>()
            assertTrue(controls.send(first, thread, results::add))
            run.advance(0)
            assertNotNull(session.state.value.director.ready)
            assertTrue(
                session.state.value.view
                    .items(ctx)
                    .isEmpty(),
            )
            assertFalse(controls.send(first, thread, results::add))
            visible = false
            assertFalse(controls.send(session.state.value, thread, results::add))
            visible = true
            val ready = session.state.value
            assertTrue(controls.send(ready, thread, results::add))
            run.advanceUntilIdle()
            assertEquals(listOf(true, true), results)
            assertEquals(
                1,
                session.state.value.view
                    .items(ctx)
                    .size,
            )
            assertFalse(controls.send(ready, thread, results::add))
        }
    }

    @Test
    fun aLateConfirmationCannotOverrideANewerPickOrShortenItsHold() {
        val callbacks = mutableListOf<(ConfirmedReply?, Long) -> Unit>()
        val options = listOf(ReplyOption("A", null), ReplyOption("B", null))
        val tray = OptionTray.deferred(thread, options) { _, _, done -> callbacks.add(done) }
        assertTrue(tray.pick(0, 1))
        callbacks.first()(null, 100)
        assertTrue(tray.pick(1, 101))
        callbacks.first()(ConfirmedReply("Stale"), 102)
        assertNull(tray.chosen)
        callbacks.last()(ConfirmedReply("Current"), 600)
        assertNull(tray.flight(749, 1))
        assertEquals("Current", tray.flight(750, 1)?.text)
    }
}
