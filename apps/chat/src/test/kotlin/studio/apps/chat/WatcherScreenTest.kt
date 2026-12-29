package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.WatchedConversation.Companion.LINE
import studio.apps.chat.watch.Sight
import studio.apps.chat.watch.sight
import studio.script.model.ir.Body
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val NOT_READ = "not read"

@Suppress("MagicNumber") // Rows of a conversation of six, counted.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class WatcherScreenTest {
    /** A row as it is heard, and where it stands from left to right. */
    private data class Row(
        val spoken: String,
        val left: Int,
        val right: Int,
    )

    private fun WatchedConversation.play(
        viewport: ChatViewport = ChatViewport(),
        check: ComposeView.(MediaSession) -> Unit,
    ) = given().use { time ->
        val phone = InstalledChat(time.director, title, pack)
        val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
        withConversation(viewport, {
            StudioTheme(reduceMotion = true) { plugin.Screen(route, phone.host) }
        }) { view ->
            view.layoutChat()
            view.check(time)
        }
    }

    private fun ComposeView.labels() = chatNodes().map { it.label() }

    /** A pill has only its letters, any other node a description. */
    private fun SemanticsNode.label(): String =
        chatLabel() ?: config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

    private fun ComposeView.buttons(): List<SemanticsNode> =
        chatNodes().filter { it.config.getOrNull(SemanticsActions.OnClick) != null }

    private fun ComposeView.press(label: String) {
        assertTrue(
            buttons()
                .single { it.label() == label }
                .config[SemanticsActions.OnClick]
                .action
                ?.invoke() == true,
        )
        layoutChat()
    }

    /** The messages on the screen from the top down. */
    private fun ComposeView.messages(): List<Row> =
        chatNodes()
            .filter { node -> SENTENCES.any { it in node.spoken() } }
            .sortedBy { it.boundsInRoot.top }
            .map { Row(it.spoken(), it.boundsInRoot.left.toInt(), it.boundsInRoot.right.toInt()) }

    private fun SemanticsNode.spoken() =
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString(" | ")

    @Test
    fun theRowsAreTheChatsRowsInTheChatsPlaces() {
        WatchedConversation().play {
            val chat = messages()
            assertEquals(5, chat.size)
            press(LINE)
            val his = messages()
            assertEquals(chat.map { it.left to it.right }, his.map { it.left to it.right })
            assertEquals(chat.take(3), his.take(3), "what he read is said as ever")
            assertEquals(chat.drop(3).map { "${it.spoken} | $NOT_READ" }, his.drop(3).map { it.spoken })
        }
    }

    @Test
    fun hisWindowDecidesHowManyRowsAreNotRead() {
        for ((conversation, unread) in listOf(
            WatchedConversation(until = null) to 0,
            WatchedConversation(from = 6, until = null) to 5,
            WatchedConversation(from = 3, until = 5) to 3,
        )) {
            conversation.play {
                press(LINE)
                assertEquals(unread, messages().count { it.spoken.endsWith(NOT_READ) })
                assertEquals(5, messages().size)
            }
        }
    }

    @Test
    fun thereIsNothingToPressButTheWayBack() {
        WatchedConversation().play {
            assertTrue("Shut it." in labels().joinToString(), "in the chat the next message waits for the player")
            press(LINE)
            assertEquals(listOf("Back"), buttons().map { it.label() })
            assertFalse("Shut it." in labels().joinToString())
            assertTrue(chatNodes().none { it.config.getOrNull(SemanticsActions.SetText) != null })
            assertEquals(LINE, chatNodes().single { SemanticsProperties.Heading in it.config }.label())
            press("Back")
            assertTrue("Shut it." in labels().joinToString())
            assertTrue(messages().none { it.spoken.endsWith(NOT_READ) })
        }
    }

    @Test
    fun thePhonesOwnBackLeavesThePageAndNotTheChat() {
        WatchedConversation().play {
            press(LINE)
            assertEquals(listOf("Back"), buttons().map { it.label() }, "the page is there")
            (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            layoutChat()
            assertTrue("Shut it." in labels().joinToString())
        }
    }

    /** What lies between the second and the fourth message. */
    private fun ComposeView.third(): List<SemanticsNode> {
        val above = chatNodes().first { "a spare key" in it.spoken() }.boundsInRoot.bottom
        val below = chatNodes().first { "your boots" in it.spoken() }.boundsInRoot.top
        return chatNodes().filter { it.boundsInRoot.top >= above && it.boundsInRoot.bottom <= below }
    }

    @Test
    fun aPictureAndAVoiceAreOpenedInTheChatAndOnlyLookedAtHere() {
        for ((body, words) in listOf(
            Body.Media("photo", caption = "Blue sky") to "Blue sky",
            Body.Media("voice", seconds = 60, transcript = "Spoken words") to "Attachment",
        )) {
            WatchedConversation(third = body).play(ChatViewport(height = 1200)) {
                assertTrue(third().any { SemanticsActions.OnClick in it.config }, "in the chat it can be opened")
                press(LINE)
                assertEquals(listOf("Back"), buttons().map { it.label() })
                assertEquals(setOf(words), third().map { it.label() }.filter(String::isNotEmpty).toSet())
            }
        }
    }

    @Test
    fun whatComesInMeanwhileWaitsInTheChat() {
        WatchedConversation().play { time ->
            press(LINE)
            time.sendNext()
            layoutChat()
            assertEquals(5, messages().size)
            press("Back")
            assertTrue("He was there the whole time." in labels().joinToString())
        }
    }

    @Test
    fun aRowThatNamesNobodyWhoReadsOpensNothing() {
        WatchedConversation(rule = "nobody").play {
            assertTrue(LINE in labels())
            assertTrue(buttons().none { it.label() == LINE })
        }
    }

    @Test
    fun strongLettersAreNeverDimmed() {
        assertEquals(listOf(Sight.READ, Sight.READ), listOf(sight(true, false), sight(true, true)))
        assertEquals(listOf(Sight.DIMMED, Sight.LINED), listOf(sight(false, false), sight(false, true)))
    }

    private companion object {
        val SENTENCES = listOf("Is the boat empty?", "a spare key", "My left shoe", "your boots", "With the lamp")
    }
}
