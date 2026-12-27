package studio.apps.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.composer.LocalCanQuote
import studio.apps.chat.composer.LocalQuote
import studio.apps.chat.composer.liveConversation
import studio.apps.chat.media.LocalMediaWords
import studio.apps.chat.timeline.QuoteGestures
import studio.engine.world.Item
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class QuotePreviewTest {
    @Test
    fun dismissAndSendingBothClearThePreviewWithoutJumping() {
        val photo = MediaSessionFixture()
        photo.playing().use { time ->
            photo.unlock(time)
            val session = time.director
            val graph = InstalledChat(session, photo.title, photo.pack)
            val before = session.state.value
            val ready = assertNotNull(before.director.ready)
            val item = before.view.items(photo.context).single() as Item.Bubble
            val close = graph.host.lex.text(LexKeys.LIVE_QUOTE_DISMISS)
            withConversation(content = {
                StudioTheme(reduceMotion = true) {
                    liveConversation(graph.host, photo.thread) {
                        val select = LocalQuote.current
                        BasicText("Quote", Modifier.clickable { select(item) })
                    }
                }
            }) { view ->
                val driver = SemanticDriver(view)
                driver.tap("Quote")
                assertTrue(close in view.visibleLabels())
                driver.tap(close)
                assertFalse(close in view.visibleLabels())
                time.advanceUntilIdle()
                assertEquals<List<Item>>(
                    listOf(item),
                    session.state.value.view
                        .items(photo.context),
                )
                driver.tap("Quote")
                assertTrue(close in view.visibleLabels())
                driver.tap(graph.host.lex.text(LexKeys.LIVE_SEND))
                time.advanceUntilIdle()
                view.layoutChat()
                assertEquals(listOf(Body.Text(ready.text)), time.sentBodies(photo))
                assertFalse(close in view.visibleLabels())
            }
            graph.host.close()
        }
    }

    @Test
    fun voiceReplyRequiresFreshFocusAndCreatesOnePreview() {
        val fixture = MediaSessionFixture(voice = true)
        fixture.playing().use { time ->
            fixture.unlock(time)
            val session = time.director
            val graph = InstalledChat(session, fixture.title, fixture.pack)
            val before = session.state.value
            val item = before.view.items(fixture.context).single() as Item.Bubble
            val close = graph.host.lex.text(LexKeys.LIVE_QUOTE_DISMISS)
            val focus = mutableStateOf(false)
            val calls = mutableListOf<Item.Bubble>()
            withConversation(content = {
                StudioTheme(reduceMotion = true) {
                    liveConversation(graph.host, fixture.thread) {
                        CompositionLocalProvider(LocalMediaWords provides graph.host.lex) {
                            voiceRow(item, { focus.value }) { calls.add(it) }
                        }
                    }
                }
            }) { view ->
                view.checkVoiceFocus(focus, calls, item, close)
            }
            graph.host.close()
        }
    }

    private fun ComposeView.checkVoiceFocus(
        focus: MutableState<Boolean>,
        calls: List<Item.Bubble>,
        item: Item.Bubble,
        close: String,
    ) {
        val waiting = voiceReply()
        assertFalse(waiting())
        focus.value = true
        settleChat()
        assertFalse(waiting())
        assertTrue(calls.isEmpty())
        assertFalse(close in visibleLabels())
        val active = voiceReply()
        assertTrue(active())
        focus.value = false
        assertFalse(active())
        layoutChat()
        assertEquals(listOf(item), calls)
        assertTrue(close in visibleLabels())
        SemanticDriver(this).tap(close)
        focus.value = true
        settleChat()
        assertFalse(active())
        assertFalse(close in visibleLabels())
        assertEquals(listOf(item), calls)
    }

    @Composable
    private fun voiceRow(
        item: Item.Bubble,
        focused: () -> Boolean,
        record: (Item.Bubble) -> Unit,
    ) {
        val quote = LocalQuote.current
        val live = LocalCanQuote.current
        val select: (Item.Bubble) -> Unit = {
            record(it)
            quote(it)
        }
        val gestures = remember(select) { QuoteGestures({}, select) { false } }
        CompositionLocalProvider(LocalCanQuote provides { focused() && live() }) {
            gestures.bubble(item, false) { Box(Modifier.size(CHAT_TARGET_DP.dp)) }
        }
    }

    private fun ComposeView.voiceReply() =
        mediaNodes(true)
            .single { SemanticsActions.CustomActions in it.config }
            .config[SemanticsActions.CustomActions]
            .single()
            .action

    private fun MediaSession.sentBodies(photo: MediaSessionFixture): List<Body> {
        val player =
            photo.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        return director.state.value.view
            .items(photo.context)
            .filterIsInstance<Item.Bubble>()
            .filter { it.from == player }
            .map { it.body }
    }
}
