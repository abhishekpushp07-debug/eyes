package studio.apps.chat

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.SessionControls
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.Receipts
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.live.rememberDirectorReceipts
import studio.apps.chat.live.rememberDirectorTyping
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleReceipts
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.TickLayer
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.receiptBubble
import studio.apps.chat.timeline.receiptTicks
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.apps.chat.timeline.typingRows
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import studio.engine.director.Receipt as SignalReceipt

// Synthetic two-person conversation. Virtual time runs only up to each real director publication.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class SessionReceiptTest {
    private val fixture = ArtworkEpisode()
    private val ctx = OpContext.InThread(fixture.thread)
    private val peer =
        fixture.titlePack.cast.contacts
            .single { it.id != fixture.start.player }
    private val sent = StoryInstant(50)
    private val observed = mutableListOf<Receipt?>()
    private val dots =
        TypingStyle(PillStyle(Color.Gray, TextStyle.Default), Color.White, "") { observed.add(owner.preview.value) }
    private lateinit var owner: Receipts
    private var compositions = 0
    private val referenceVisible = mutableStateOf(true)
    private lateinit var glyphBounds: Rect

    @Test
    fun directReplyPublishesReadAtTheFirstMountedTypingFrame() {
        open().use { run ->
            val session = run.director
            val playback = ChatPlayback(session, session.state.value.playback)
            val outgoing = run.send(playback)
            val key = outgoing.seq
            assertEquals(sent, outgoing.at)
            assertTrue(
                session.state.value.director.typing
                    .isEmpty(),
            )
            withConversation(content = { conversation(playback, outgoing) }) { view ->
                assertTrue(observed.isEmpty())
                assertNotEquals(Receipt.READ, assertNotNull(owner.preview.value))
                val count = compositions
                run.until { it.director.typing[ctx]?.contact == peer.id }
                val frame = run.timeline().first { ctx in it.state.director.typing }.state
                assertEquals(SignalReceipt.READ, frame.director.receipts[key])
                assertEquals(1, frame.view.items(ctx).size)
                view.layoutChat()
                assertEquals(listOf<Receipt?>(Receipt.READ), observed)
                assertTrue(view.chatNodes().any { it.chatLabel() == Lexicons.defaults.text(LexKeys.CHAT_TYPING) })
                view.settleChat(15)
                assertEquals(count, compositions)
                run.until { it.view.items(ctx).size == 2 }
                view.layoutChat()
                assertFalse(view.chatNodes().any { it.chatLabel() == Lexicons.defaults.text(LexKeys.CHAT_TYPING) })
                assertEquals(Receipt.READ, owner.preview.value)
                println("session_send=1 first_typing_frame_read=1 typing_exit=1 outgoing_recompositions=0")
            }
        }
    }

    @Test
    fun pauseDuringReadSettlesTheGlyphWithoutAnotherDirectorPublication() {
        open().use { run ->
            val session = run.director
            val playback = ChatPlayback(session, session.state.value.playback)
            val key = run.send(playback).seq.toLong()
            withConversation(content = { receiptProbe(playback, key) }) { view ->
                val expected = view.glyph()
                referenceVisible.value = false
                view.settleChat()
                val initial = view.glyph()
                assertFalse(expected.sameAs(initial))
                run.until { it.director.typing[ctx]?.contact == peer.id }
                view.settleChat(4)
                val publication = session.state.value
                val middle = view.glyph()
                assertEquals(Receipt.READ, owner.status(key))
                assertFalse(initial.sameAs(middle))
                assertFalse(middle.sameAs(expected))
                val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
                lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                view.settleChat()
                lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                view.settleChat(14)
                val resumed = view.glyph()
                assertTrue(resumed.sameAs(expected), "Size $glyphBounds, still partial: ${resumed.sameAs(middle)}")
                assertTrue(publication === session.state.value)
                println("paused_fades=1 settled_on_resume=1 extra_publications=0")
            }
        }
    }

    private fun ComposeView.glyph(): Bitmap {
        val bounds = glyphBounds
        return Bitmap.createBitmap(
            captureChat(),
            bounds.left.toInt(),
            bounds.top.toInt(),
            bounds.width.toInt(),
            bounds.height.toInt(),
        )
    }

    @Composable
    private fun receiptProbe(
        playback: ChatPlayback,
        key: Long,
    ) {
        owner = rememberDirectorReceipts(playback, ctx.id)
        val reference = remember { TickLayer(Receipt.READ) }
        val live =
            remember(owner, key) {
                owner.sent(key, sent)
                owner.observe(key)
            }
        DisposableEffect(owner, key) {
            val source = owner
            onDispose { source.release(key, live) }
        }
        val style = TickStyle(Color.Gray, Color.Blue)
        val target = if (referenceVisible.value) reference else live
        receiptTicks(target, style, true, Modifier.onGloballyPositioned { glyphBounds = it.boundsInRoot() })
    }

    @Composable
    private fun conversation(
        playback: ChatPlayback,
        item: Item.Bubble,
    ) {
        owner = rememberDirectorReceipts(playback, ctx.id)
        val typing =
            rememberDirectorTyping(playback, ctx.id, false, Lexicons.defaults) { id ->
                TypingSpeaker(peer.id, peer.name, peer.typing).takeIf { id == peer.id }
            }
        val key = item.seq.toLong()
        DisposableEffect(owner, key) {
            owner.sent(key, checkNotNull(item.at))
            owner.showPreview(key)
            onDispose { owner.showPreview(null) }
        }
        val ink = BubbleInk(Color.White.value.toLong(), 0, Color.Black.value.toLong(), Color.Black.value.toLong(), 0)
        val body = (item.body as Body.Text).text
        val style = BubbleStyle(BubbleSpec.corners(true, true, 1f), ink, body, onComposed = { compositions++ })
        val paths = rememberBubblePaths()
        val cache = rememberRowLayouts(360, 0, RowCacheBudget(4, 16), style = { TextStyle(fontSize = 16.sp) })
        val input = BubbleInput(key, body, null, "")
        Column {
            receiptBubble(
                cache.prepare(input, ticks = true),
                style,
                paths,
                BubbleReceipts(owner, TickStyle(Color.Gray, Color.Blue)),
            )
            typingRows(typing, dots)
        }
    }

    private fun open(): VirtualDirector<TitleSession, SessionState> {
        val ops =
            listOf(
                Op.Enter(ctx),
                Op.Say(fixture.start.player, Body.Text("Message"), sent),
                Op.Say(peer.id, Body.Text("Incoming response to the message"), StoryInstant(51)),
                Op.Say(fixture.start.player, Body.Text("Next")),
            )
        val pack = EpisodePack(fixture.pack.header, ops)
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

    private fun VirtualDirector<TitleSession, SessionState>.send(playback: ChatPlayback): Item.Bubble {
        val controls = SessionControls(playback, scope, { true }, { nowMs })
        val accepted = mutableListOf<Boolean>()
        repeat(2) {
            assertTrue(controls.send(director.state.value, ctx.id, accepted::add))
            advance(0)
        }
        until { it.view.items(ctx).isNotEmpty() }
        assertEquals(listOf(true, true), accepted)
        return director.state.value.view
            .items(ctx)
            .single() as Item.Bubble
    }

    private fun VirtualDirector<TitleSession, SessionState>.until(condition: (SessionState) -> Boolean) {
        val deadline = nowMs + 15_000
        while (!condition(director.state.value)) {
            check(nowMs < deadline)
            advance(5)
        }
    }
}
