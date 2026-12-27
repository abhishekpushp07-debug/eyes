// Synthetic mdpi phone, fixed row counts and frame advances.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.engine.world.Item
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
    private enum class Pause { PLAYBACK, LIFECYCLE }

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
    fun clippedForwardCanBeRevealedAgainAfterPlaybackResumes() = checkHistory(photo = false, pause = Pause.PLAYBACK)

    @Test
    fun retainedCornerExpiresBeforeTheFirstPauseFrame() = checkHistory(photo = false, pause = Pause.LIFECYCLE)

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
        pause: Pause? = null,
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
            time.checkPhone(pack, photo, press?.let(::CoveredHistory), pause)
        }
    }

    private fun MediaSession.checkPhone(
        pack: EpisodePack,
        photo: Boolean,
        shade: CoveredHistory?,
        pause: Pause?,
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
            // With the banner dismissed, 907 leaves a 595 px history and 47 px of the forward.
            val height = if (pause != null) 907 else 915
            withConversation(ChatViewport(412, height, 1.3f), {
                StudioTheme(demo.manifest.phone, reduceMotion = true) {
                    CompositionLocalProvider(
                        LocalEvidenceAnchors provides anchors,
                        LocalPhoneFrame provides shade?.publish,
                    ) {
                        StoryPhone(phone, { null }, emit = {}, leave = {})
                    }
                }
            }) { view ->
                if (pause != null) {
                    view.revealAfterResume(this, host.lex, pause)
                } else {
                    view.revealClipped(this, host.lex, photo, shade, anchors)
                }
            }
        }
    }

    private fun ComposeView.dismissAlertAndReturnToTail() {
        settleChat(26)
        val alert = messageNode("Arrival").boundsInRoot
        val swipe = TimelineFinger(this, alert.center)
        swipe.moveBy(-alert.height)
        swipe.lift()
        settleChat(36)
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollToIndex].action)(0))
        settleChat(36)
    }

    private fun ComposeView.revealAfterResume(
        time: MediaSession,
        words: Lexicon,
        pause: Pause,
    ) {
        dismissAlertAndReturnToTail()
        val reply = words.text(LexKeys.LIVE_REPLY_ACTION)
        val show = words.text(LexKeys.MEDIA_SHOW_IN_CHAT)
        val history = timelineNode().boundsInRoot
        val source = clippedReply(reply, history.top)
        val clipped = source.boundsInRoot
        val expected = source.size.height.toFloat()
        assertEquals(47f, clipped.height)
        assertTrue(expected >= 48f && source.positionInRoot.y < history.top)

        fun corner(): Rect {
            val button = messageNode(show)
            assertTrue(button.layoutInfo.isPlaced && button.computeEffectiveAlpha() > 0f)
            assertEquals(bundle, button.config[SemanticsProperties.StateDescription])
            assertEquals(Role.Button, button.config[SemanticsProperties.Role])
            assertFalse(SemanticsProperties.Disabled in button.config)
            val hit = button.touchBoundsInRoot
            assertTrue(hit.width >= 48f && hit.height >= 48f && !hit.overlaps(clipped))
            return hit
        }

        val target = corner()
        val before = time.director.state.value
        assertEquals(DirectorMode.WAITING_FOCUS, before.director.mode)
        val rows = before.view.items(this@WaitingHistoryTest.context)
        assertEquals(14, rows.count { it is Item.Bubble && it.from == me })
        if (pause == Pause.LIFECYCLE) {
            checkHistoryPause(messageNode(show), words.text(LexKeys.CHAT_BACK), time)
        } else {
            time.director.intent(Intent.Pause)
            time.advance(0)
            settleChat(36)
            assertEquals(DirectorMode.PAUSED, time.director.state.value.director.mode)
            assertTrue(chatNodes().none { it.layoutInfo.isPlaced && it.chatLabel() == show })
            time.director.intent(Intent.Resume)
            time.advance(0)
        }
        settleChat(36)
        time.checkHistoryUnchanged(before)
        assertEquals(history, timelineNode().boundsInRoot)
        assertEquals(clipped, clippedReply(reply, history.top).boundsInRoot)
        val restored = corner()
        assertEquals(target, restored)
        TimelineFinger(this, restored.center).lift()
        layoutChat()
        settleChat(24)
        checkRevealed(clippedReply(reply, history.top), source.id, null, expected, history)
        time.checkHistoryUnchanged(before)
    }

    private fun ComposeView.revealClipped(
        time: MediaSession,
        words: Lexicon,
        photo: Boolean,
        shade: CoveredHistory?,
        anchors: EvidenceAnchors,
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
        val before = time.director.state.value
        assertEquals(DirectorMode.WAITING_FOCUS, before.director.mode)
        val image = if (photo) checkClippedPhoto(source, words) else null
        settleChat(26)
        val held = clippedReply(reply, history.top)
        assertEquals(source.id, held.id)
        assertEquals(clipped, held.boundsInRoot)
        if (shade == null) {
            TimelineFinger(this, target.center).lift()
        } else {
            if (photo) assertEquals(clipped, image?.boundsInRoot)
            shade.check(this, button, held, words) { time.checkStationaryHistory(before) }
        }
        layoutChat()
        settleChat(24)
        checkRevealed(clippedReply(reply, history.top), source.id, image, expected, history)
        time.checkHistoryUnchanged(before)
        if (photo) time.checkHistoryAnchor(before, anchors)
        assertEquals(alert, messageNode("Arrival").boundsInRoot)
    }
}
