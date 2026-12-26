// Synthetic mdpi phone, fixed row counts and frame advances.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.LocalPhoneFrame
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class WaitingHistoryTest {
    private val sample = ArtworkEpisode()
    private val cast = sample.titlePack.cast
    private val chat = cast.threads.single()
    private val me = cast.contacts.single { it.kind == ContactKind.ME }.id
    private val peer = cast.contacts.single { it.id != me }.id
    private val guest = Contact(ContactId("other"), "Other")
    private val other = ThreadDef(ThreadId("other"), "Other", ThreadKind.CHAT, "Other", chat.host, listOf(me, guest.id))
    private val demo = sample.titlePack.copy(cast = Cast(cast.contacts + guest, listOf(chat, other)))
    private val context = OpContext.InThread(chat.id)
    private val bundle = "Summary, 8 messages"

    private fun passage(photo: Boolean): EpisodePack {
        val prior = if (photo) 9 else 3
        val sender = if (photo) peer else me
        val focus = if (photo) Body.Media("photo") else Body.Forward(bundle)
        val assets = if (photo) listOf(AssetRef("wide", "image", true, "4:3", op = prior + 1)) else emptyList()
        val ops =
            buildList {
                add(Op.Enter(context))
                repeat(prior) { add(Op.Say(peer, Body.Text("Earlier #$it"))) }
                add(Op.Say(sender, focus))
                add(Op.Say(sender, Body.Media("attachment")))
                repeat(12) { add(Op.Say(sender, Body.Text("Next #$it"))) }
                add(Op.Enter(OpContext.InThread(other.id)))
                add(Op.Say(guest.id, Body.Text("Arrival")))
                add(Op.Say(me, Body.Text("Continue")))
                add(Op.Lock("Finished", true))
            }
        return EpisodePack(sample.pack.header, ops).withAssets(false, assets).withHashes()
    }

    @Test
    fun revealClippedForwardWhileAnotherThreadWaitsForFocus() = checkHistory(photo = false)

    @Test
    fun revealTallPhotoLeavesRoomForTheLatestMessagesChip() = checkHistory(photo = true)

    @Test
    fun retainedCornerRefusesAsTheShadeOpens() = checkHistory(photo = false, press = HistoryPress.IMMEDIATE)

    @Test
    fun retainedCornerRefusesBehindTheShade() = checkHistory(photo = false, press = HistoryPress.SETTLED)

    @Test
    fun shadeCancelsPhotoRevealBeforeFooterLayout() = checkHistory(photo = true, press = HistoryPress.BEFORE_LAYOUT)

    @Test
    fun shortShadeDragRetiresTheCornerBeforeSnapBack() = checkHistory(photo = false, press = HistoryPress.SHORT_DRAG)

    @Test
    fun firstUseAfterShortShadeDragStillRefuses() = checkHistory(photo = false, press = HistoryPress.AFTER_DRAG)

    @Test
    fun headerOffersRetireWhenTheShadeOpens() = checkHistory(photo = false, press = HistoryPress.HEADER)

    private fun checkHistory(
        photo: Boolean,
        press: HistoryPress? = null,
    ) {
        val pack = passage(photo)
        val time: MediaSession =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, demo, pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            session.intent(Intent.View(ViewState(route = "app/${chat.host.value}", openThread = chat.id)))
            val notice =
                session.state.value.director.notices
                    .single()
            session.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            repeat(if (photo) 0 else 14) {
                session.intent(Intent.Play(Input.Send))
                time.advanceUntilIdle()
            }
            val frame = session.state.value
            val items = frame.view.items(context)
            session.intent(Intent.Read(chat.id, items.last().seq, frame.playback))
            time.advance(0)
            time.checkPhone(pack, photo, press?.let(::CoveredHistory))
        }
    }

    private fun MediaSession.checkPhone(
        pack: EpisodePack,
        photo: Boolean,
        shade: CoveredHistory?,
    ) {
        val images =
            object : SessionPhotosTest.RecordingImages() {
                override fun thumbnailSize(bounds: IntSize): IntSize = bounds
            }
        val graph = InstalledChat(director, demo, pack, images)
        val plugins = Plugins(ChatPlugins.forTitle(demo), listOf(ExchangeSheet))
        val phone = PhoneInstallation(director, demo, plugins, clock) { graph.services }
        val anchors = EvidenceAnchors()
        graph.host.use { host ->
            withConversation(ChatViewport(412, 915, 1.3f), {
                StudioTheme(demo.manifest.phone, reduceMotion = true) {
                    CompositionLocalProvider(
                        LocalEvidenceAnchors provides anchors,
                        LocalPhoneFrame provides shade?.publish,
                    ) {
                        StoryPhone(phone, { null }, emit = {}, leave = {})
                    }
                }
            }) { view -> view.revealClipped(this, host.lex, photo, shade) }
        }
    }

    private fun ComposeView.clippedReply(
        reply: String,
        top: Float,
    ) = mediaNodes(true).single { node ->
        val actions = node.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        node.layoutInfo.isPlaced && node.computeEffectiveAlpha() > 0f &&
            node.boundsInRoot.top == top && actions.any { it.label == reply }
    }

    private fun ComposeView.revealClipped(
        time: MediaSession,
        words: Lexicon,
        photo: Boolean,
        shade: CoveredHistory?,
    ) {
        settleChat(26)
        val reply = words.text(LexKeys.LIVE_REPLY_ACTION)
        val show = words.text(LexKeys.MEDIA_SHOW_IN_CHAT)
        val history = timelineNode().boundsInRoot
        val alert = messageNode("Arrival").boundsInRoot
        val source = clippedReply(reply, history.top)
        val clipped = source.boundsInRoot
        val expected = source.size.height.toFloat()
        val button = messageNode(show)
        val target = button.touchBoundsInRoot
        assertEquals(alert.bottom, history.top)
        assertTrue(expected >= 48f && clipped.height in 1f..47f && source.positionInRoot.y < history.top)
        assertTrue(target.width >= 48f && target.height >= 48f)
        assertFalse(target.overlaps(clipped) || target.overlaps(alert))
        if (!photo) assertEquals(bundle, button.config[SemanticsProperties.StateDescription])
        val image = if (photo) imageInside(source) else null
        val before = time.director.state.value
        assertEquals(DirectorMode.WAITING_FOCUS, before.director.mode)
        settleChat(26)
        val held = clippedReply(reply, history.top)
        assertEquals(source.id, held.id)
        assertEquals(clipped, held.boundsInRoot)
        if (shade == null) {
            TimelineFinger(this, target.center).lift()
        } else {
            if (photo) assertEquals(clipped, image?.boundsInRoot)
            shade.check(this, button, held, words) { time.checkUnchanged(before) }
        }
        layoutChat()
        settleChat(24)
        checkRevealed(clippedReply(reply, history.top), source.id, image, expected, history)
        time.checkUnchanged(before)
        assertEquals(alert, messageNode("Arrival").boundsInRoot)
    }

    private fun MediaSession.checkUnchanged(before: SessionState) {
        advance(0)
        val after = director.state.value
        assertEquals(before.director.mode, after.director.mode)
        assertEquals(before.director.focus, after.director.focus)
        assertEquals(before.director.notices, after.director.notices)
        assertEquals(before.readThrough, after.readThrough)
        assertEquals(before.viewState.readThrough, after.viewState.readThrough)
        assertEquals(before.committedInputs, after.committedInputs)
    }

    private fun ComposeView.imageInside(source: SemanticsNode) =
        mediaNodes(true).single {
            it.layoutInfo.isPlaced && it.positionInRoot == source.positionInRoot &&
                SemanticsActions.OnLongClick in it.config && SemanticsActions.OnClick in it.config
        }

    private fun ComposeView.checkRevealed(
        full: SemanticsNode,
        originalId: Int,
        image: SemanticsNode?,
        expected: Float,
        history: Rect,
    ) {
        assertEquals(originalId, full.id)
        assertEquals(expected, full.boundsInRoot.height)
        assertEquals(full.boundsInRoot, full.touchBoundsInRoot)
        assertEquals(history.top, full.boundsInRoot.top)
        if (image != null) {
            val opened = imageInside(full)
            assertEquals(image.id, opened.id)
            assertTrue(opened.computeEffectiveAlpha() > 0f)
            assertTrue(timelineNode().boundsInRoot.bottom < history.bottom)
            assertEquals(full.boundsInRoot, opened.boundsInRoot)
            assertEquals(full.boundsInRoot, opened.touchBoundsInRoot)
        } else {
            val summary = timelineText("Summary")
            assertTrue(summary.layoutInfo.isPlaced && summary.computeEffectiveAlpha() > 0f)
        }
    }
}
