// Synthetic photo, fixed mdpi phone and frame advances.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.LocalPhoneFrame
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class CoveredRowsTest {
    private enum class Action { REPLY, HOLD, PHOTO, SEND }

    private val fixture = MediaSessionFixture()
    private val cast = fixture.cast
    private val chat = cast.threads.single()
    private val me = cast.contacts.single { it.kind == ContactKind.ME }.id
    private val peer = cast.contacts.single { it.id != me }.id
    private val images = SessionPhotosTest.RecordingImages()
    private var frame: PhoneFrameTag? = null
    private var sendCues = 0
    private val publish: (PhoneFrameTag?) -> Unit = { frame = it }

    @Test
    fun replyOnOpening() = exercise(Action.REPLY, false)

    @Test
    fun replyWhileCovered() = exercise(Action.REPLY, true)

    @Test
    fun holdOnOpening() = exercise(Action.HOLD, false)

    @Test
    fun holdWhileCovered() = exercise(Action.HOLD, true)

    @Test
    fun photoOnOpening() = exercise(Action.PHOTO, false)

    @Test
    fun photoWhileCovered() = exercise(Action.PHOTO, true)

    @Test
    fun sendOnOpening() = exercise(Action.SEND, false)

    @Test
    fun sendWhileCovered() = exercise(Action.SEND, true)

    private fun passage(): EpisodePack {
        val ops =
            listOf(
                Op.Enter(fixture.context),
                Op.Say(peer, Body.Media("photo")),
                Op.Say(peer, Body.Text("Sample line")),
                Op.Say(me, Body.Text("Continue")),
                Op.Say(me, Body.Text("Next")),
                Op.Lock("Finished", true),
            )
        val assets = listOf(AssetRef("wide", "image", false, "4:3", hash = "a".repeat(64), op = 1))
        return EpisodePack(fixture.pack.header, ops).withAssets(false, assets).withHashes()
    }

    private fun exercise(
        action: Action,
        settled: Boolean,
    ) {
        val pack = passage()
        fixture.playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            session.intent(Intent.View(ViewState(route = "app/${chat.host.value}", openThread = chat.id)))
            val notices = session.state.value.director.notices
            session.intent(Intent.Unlock(notices.single()))
            time.advanceUntilIdle()
            val visit = TimelinePassage(fixture, time, pack)
            visit.readThrough(visit.items.size)
            val before = session.state.value
            assertEquals(fixture.context, before.director.focus)
            assertEquals("Continue", before.director.ready?.text)
            assertEquals(fixture.context, before.director.ready?.context)
            assertNull(before.director.ready?.autoSendRemainingMs)
            time.mount(pack) { view, words ->
                view.checkCover(action, words, settled) {
                    time.advanceUntilIdle()
                    time.checkUnchanged(before)
                    val after = session.state.value
                    assertEquals(before.director.ready, after.director.ready)
                    assertEquals(before.view.items(fixture.context).size, after.view.items(fixture.context).size)
                    assertEquals(0, sendCues)
                }
                if (action == Action.SEND) time.checkSentOnce(before) else time.checkUnchanged(before)
            }
        }
    }

    private fun MediaSession.checkUnchanged(before: SessionState) {
        advance(0)
        val after = director.state.value
        assertEquals(before.director.focus, after.director.focus)
        assertEquals(before.committedInputs, after.committedInputs)
        assertEquals(before.readThrough, after.readThrough)
        assertEquals(before.viewState.readThrough, after.viewState.readThrough)
    }

    private fun MediaSession.checkSentOnce(before: SessionState) {
        advanceUntilIdle()
        val after = director.state.value
        val rows = after.view.items(fixture.context)
        assertEquals(before.director.focus, after.director.focus)
        assertEquals(fixture.context, after.director.ready?.context)
        assertEquals("Next", after.director.ready?.text)
        assertEquals(before.view.items(fixture.context).size + 1, rows.size)
        val sent = assertIs<Item.Bubble>(rows.last())
        assertEquals(me, sent.from)
        assertEquals(Body.Text("Continue"), sent.body)
        assertEquals(1, sendCues)
        assertNull(after.lastRejection)
    }

    private fun MediaSession.mount(
        pack: EpisodePack,
        inspect: (ComposeView, Lexicon) -> Unit,
    ) {
        val demo = fixture.title
        val graph = InstalledChat(director, demo, pack, images)
        val plugins = Plugins(ChatPlugins.forTitle(demo), listOf(ExchangeSheet))
        val phone = PhoneInstallation(director, demo, plugins, clock) { graph.services }
        graph.host.use { host ->
            withConversation(ChatViewport(412, 915, 1.3f), {
                StudioTheme(demo.manifest.phone, reduceMotion = true) {
                    CompositionLocalProvider(LocalPhoneFrame provides publish) {
                        StoryPhone(phone, { null }, emit = { if (it == "ui.send") sendCues++ }, leave = {})
                    }
                }
            }) { view -> inspect(view, host.lex) }
        }
    }

    private fun ComposeView.checkCover(
        action: Action,
        words: Lexicon,
        settled: Boolean,
        checkNotSent: () -> Unit,
    ) {
        settleChat(36)
        val page = PhoneFrameTag(PhoneFrameTag.Screen.CHAT, null)
        assertEquals(page, frame)
        checkEffects(words, null)
        val retained = press(action, words)
        val open =
            chatNodes().firstNotNullOf { node ->
                node.config.getOrNull(SemanticsActions.CustomActions)?.find { it.label == "Notifications" }
            }
        assertTrue(open.action())
        assertFalse(open.action())
        if (settled) settleChat(36)
        val accepted = retained()
        settleChat(36)
        assertEquals(page.copy(surface = PhoneFrameTag.Surface.SHADE), frame)
        checkEffects(words, null)
        if (action == Action.SEND) checkNotSent()
        assertFalse(accepted)
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        settleChat(36)
        assertEquals(page, frame)
        val stale = retained()
        settleChat()
        if (action == Action.SEND) checkNotSent()
        assertFalse(stale)
        checkEffects(words, null)
        assertTrue(press(action, words)())
        settleChat(36)
        checkEffects(words, action)
    }

    private fun ComposeView.press(
        action: Action,
        words: Lexicon,
    ): () -> Boolean {
        val line = messageNode("Sample line")
        val reply = words.text(LexKeys.LIVE_REPLY_ACTION)
        val send = words.text(LexKeys.LIVE_SEND)
        return when (action) {
            Action.REPLY -> line.config[SemanticsActions.CustomActions].single { it.label == reply }.action
            Action.HOLD -> assertNotNull(line.config[SemanticsActions.OnLongClick].action)
            Action.PHOTO -> assertNotNull(messageNode("wide").config[SemanticsActions.OnClick].action)
            Action.SEND -> assertNotNull(messageNode(send).config[SemanticsActions.OnClick].action)
        }
    }

    private fun ComposeView.checkEffects(
        words: Lexicon,
        expected: Action?,
    ) {
        val labels = mediaLabels()
        assertEquals(expected == Action.REPLY, words.text(LexKeys.LIVE_QUOTE_DISMISS) in labels)
        assertEquals(expected == Action.HOLD, words.text(LexKeys.LIVE_MENU_INFO) in labels)
        assertEquals(expected == Action.PHOTO, true in images.lifetimes)
    }
}
