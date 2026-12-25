package studio.apps.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.LocalQuote
import studio.apps.chat.composer.liveConversation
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
