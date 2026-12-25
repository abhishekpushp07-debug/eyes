package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.RowStyle
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.thread.subtitle
import studio.apps.chat.thread.threadHeader
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ThreadHeaderShotsTest {
    private val words = HeaderWords("online", { "seen $it" }, { it.joinToString() }, { a, b -> "$a $b" })
    private val base = HeaderState(sampleRow(1).label)

    @Test
    fun subtitlePriorityAndSkinPolicy() {
        val chat = Skin.forKind(ChatKind.CHAT)
        val seen = base.copy(lastSeen = "10:25")
        val online = seen.copy(online = true)
        assertEquals("seen 10:25", seen.subtitle(chat, words, "typing"))
        assertEquals("online", online.subtitle(chat, words, "typing"))
        assertEquals("typing", online.copy(typing = true).subtitle(chat, words, "typing"))
        assertEquals("", online.subtitle(Skin.forKind(ChatKind.MESSAGES), words, "typing"))
        val group = base.copy(label = base.label.copy(kind = ThreadKind.GROUP), members = listOf("One A", "Two B"))
        assertEquals("One, Two", group.subtitle(chat, words, "typing"))
    }

    @Test
    fun aNameAloneStandsInTheMiddleAndMakesWaySoftlyWhileTheHeadKeepsItsHeight() {
        val state = mutableStateOf(base)
        val style = sampleStyle()
        val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
        withConversation(content = { threadHeader(state, style, words, actions) }) { view ->
            val head = view.head()
            val alone = view.title()
            assertEquals(head.center.y, alone.center.y, 1f)
            state.value = base.copy(online = true)
            val way = List(40) { view.settleChat(1).let { view.title().top } }
            assertTrue(view.chatNodes().any { it.chatLabel() == "Contact 1 online" })
            assertTrue(way.last() < alone.top - 4f)
            assertTrue((listOf(alone.top) + way).zipWithNext { before, after -> before - after }.all { it <= 3f })
            assertEquals(head, view.head())
            state.value = base
            view.settleChat(40)
            assertEquals(alone, view.title())
            assertEquals(head, view.head())
        }
    }

    private fun ComposeView.head(): Rect =
        chatNodes()
            .single {
                it.chatLabel()?.startsWith("Contact 1") == true
            }.boundsInRoot

    private fun ComposeView.title(): Rect =
        mediaNodes()
            .single {
                it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.singleOrNull()
                    ?.text == base.label.title
            }.boundsInRoot

    @Test
    fun fiftyRevealsDoNotTouchHeader() {
        var draws = 0
        val style = sampleStyle()
        val header = RowStyle(style.palette, { SideEffect { draws++ } }, style.typing, style.describe)
        val backing = mutableStateOf(base.copy(online = true))
        var reads = 0
        val state =
            object : State<HeaderState> {
                override val value: HeaderState
                    get() {
                        reads++
                        return backing.value
                    }
            }
        val messages = mutableStateOf(0)
        val actions = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
        withConversation(content = {
            Column {
                threadHeader(state, header, words, actions)
                BasicText(messages.value.toString())
            }
        }) { view ->
            val initial = draws
            val initialReads = reads
            assertTrue(initialReads > 0)
            assertTrue(initial > 0)
            repeat(50) {
                messages.value++
                view.settleChat()
                assertTrue(messages.value.toString() in view.chatTexts())
            }
            assertEquals(initial, draws)
            assertEquals(initialReads, reads)
            val nodes = view.chatNodes()
            assertEquals(2, nodes.count { it.config.getOrNull(SemanticsProperties.Disabled) != null })
            assertTrue(nodes.any { it.chatLabel() == "Contact 1 online" })
        }
    }
}
