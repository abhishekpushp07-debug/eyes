package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.live.rememberChatPlayback
import studio.apps.chat.live.rememberDirectorTyping
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.TypingSwap
import studio.apps.chat.timeline.rememberTypingSwap
import studio.apps.chat.timeline.typingSlot
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.director.Typing
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.script.model.Lexicons
import studio.script.model.ir.Body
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// A synthetic session measures real dots, then advances its first incoming item.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TypingSwapTest {
    private val fixture = ArtworkEpisode()
    private val thread = fixture.thread
    private val context = OpContext.InThread(thread)
    private val contact =
        fixture.start.cast.contacts
            .first { it.id != fixture.start.player }
    private val speaker = TypingSpeaker(contact.id, contact.name, contact.typing)
    private val words = Lexicons.defaults
    private val size = PixelSize(56, 36)
    private val typing = TypingPresence(thread, true, words)
    private val swap = TypingSwap(typing, thread, false)
    private val style = TypingStyle(PillStyle(Color.White, TextStyle.Default), Color.Black, "Typing")
    private val idle = DirectorState(locked = false, focus = context)
    private val waiting = idle.copy(typing = persistentMapOf(context to Typing(context, contact.id)))

    private fun frame(signal: DirectorState): SessionState =
        SessionState(RevealedWorld(fixture.step.world, signal.revealed), signal, SessionStatus.PLAYING)

    @Test
    fun aGroupHandoffMatchesOnlyANewItemFromTheDisplayedSender() {
        swap.measured(speaker, size, frame(waiting))
        swap.update(frame(idle.copy(revealed = 1)))
        val first = assertNotNull(swap.exit)
        assertEquals(speaker.name, first.name)
        assertEquals(1L, first.row)
        assertEquals(size, first.size)
        swap.update(frame(idle))
        assertNull(swap.exit)
        swap.measured(speaker, size, frame(waiting.copy(revealed = 1)))
        swap.update(frame(idle.copy(revealed = 1)))
        val hesitation = assertNotNull(swap.exit)
        assertNull(hesitation.row)
        assertTrue(swap.showsSlot)
        swap.finished(first)
        assertTrue(swap.exit === hesitation)
        val other = speaker.copy(id = ContactId("other"))
        val previous = waiting.copy(typing = persistentMapOf(context to Typing(context, other.id)))
        swap.measured(other, size, frame(previous))
        swap.update(frame(idle.copy(revealed = 1)))
        assertNull(assertNotNull(swap.exit).row)
    }

    @Test
    fun hiddenContextsAndReducedMotionNeverRetainTheName() {
        for (signal in listOf(
            idle.copy(focus = null),
            idle.copy(locked = true),
            idle.copy(mode = DirectorMode.PAUSED),
        )) {
            swap.measured(speaker, size, frame(waiting))
            swap.update(frame(signal))
            swap.update(frame(idle.copy(revealed = 1)))
            assertNull(swap.exit)
        }
        val reduced = TypingSwap(typing, thread, true)
        reduced.measured(speaker, size, frame(waiting))
        reduced.update(frame(idle.copy(revealed = 1)))
        assertNull(reduced.exit)
    }

    @Test
    fun aRealIncomingMessageConsumesTheMeasuredDotBoundsAndThenReleasesThem() {
        openSession().use { run ->
            var active: TypingSwap? = null
            withConversation(content = {
                val playback = rememberChatPlayback(run.director)
                val presence = rememberDirectorTyping(playback, thread, false, words) { speaker }
                val source = rememberTypingSwap(playback, thread, presence, false)
                SideEffect { active = source }
                Box { typingSlot(playback, source, style) }
            }) { view ->
                val source = assertNotNull(active)
                assertTrue(source.presence.preview.value)
                assertTrue(source.showsSlot)
                view.settleChat(60)
                run.advanceUntilIdle()
                view.settleChat(2)
                assertEquals(size, assertNotNull(source.exit).size)
                assertEquals(1L, source.exit?.row)
                assertTrue(!source.showsSlot)
                view.settleChat(12)
                assertNull(source.exit)
            }
        }
    }

    private fun openSession(): VirtualDirector<TitleSession, SessionState> {
        val options = listOf(OptionDef("Continue"))
        val ask = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, options)
        val incoming = Op.Say(contact.id, Body.Text("An incoming message"))
        val ops = listOf(Op.Enter(context), incoming, Op.Ask(0))
        val pack = EpisodePack(fixture.pack.header, ops, listOf(ask))
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.titlePack, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).also { run ->
            run.director.intent(Intent.Unlock())
            run.director.intent(Intent.Focus(context))
            while (context !in run.director.state.value.director.typing && run.nowMs < 10_000) run.advance(10)
        }
    }
}
