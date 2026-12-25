package studio.apps.chat

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.InfoActions
import studio.apps.chat.info.groupInfoScreen
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadCell
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.UnreadDivider
import studio.apps.chat.thread.threadHeader
import studio.apps.chat.thread.unreadDivider
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChatListA11yTest {
    private val words = ChatStrings(Lexicons.defaults)
    private val style = sampleStyle()

    @Test
    fun largeTextKeepsEachConversationOneFullSizeTarget() {
        val cells =
            List(4) { index ->
                val row = sampleRow(index).copy(preview = "Preview ".repeat(20))
                ThreadCell(row.label.id, mutableStateOf(row), mutableStateOf(false))
            }
        val list = mutableStateOf(cells)
        val scroll = LazyListState()
        val actions = RowActions({})
        withConversation(ChatViewport(scale = 1.5f), {
            threadList(list, scroll) { row, typing, placement -> threadRow(row, typing, style, actions, placement) }
        }) { view ->
            val nodes = view.chatNodes()
            val items = nodes.filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
            val collection = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.CollectionInfo) }.first()
            assertEquals(4, collection.rowCount)
            assertEquals(4, items.size)
            assertTrue(items.all { it.size.height >= 48 && it.size.width >= 48 })
            assertTrue(items.zipWithNext().all { (a, b) -> a.boundsInRoot.bottom <= b.boundsInRoot.top })
            assertTrue(items.all { it.chatLabel()?.contains("Preview ".repeat(20)) == true })
        }
    }

    @Test
    fun headingAndDividerHaveOneAnnouncementEach() {
        val header = mutableStateOf(HeaderState(sampleRow(1).label, online = true))
        var back = 0
        val actions = HeaderActions("Back", { back++ }, {}, "No call", "No video")
        withConversation(content = {
            Column {
                threadHeader(header, style, words.header, actions)
                unreadDivider(UnreadDivider(3L, 7), words::divider, style.palette.title)
            }
        }) { view ->
            val nodes = view.chatNodes()
            val head = nodes.single { it.config.getOrNull(SemanticsProperties.Heading) != null }
            assertEquals("Contact 1, online", head.chatLabel())
            val controls =
                listOf("Back", "No call", "No video").map { label -> nodes.single { it.chatLabel() == label } }
            assertTrue(controls.all { it.size.width == 48 && it.size.height == 48 })
            val navigate =
                assertNotNull(
                    controls
                        .first()
                        .config
                        .getOrNull(SemanticsActions.OnClick)
                        ?.action,
                )
            assertTrue(navigate())
            assertEquals(1, back)
            controls.drop(1).forEach { control ->
                assertNotNull(control.config.getOrNull(SemanticsProperties.Disabled))
                assertNull(control.config.getOrNull(SemanticsActions.OnClick))
            }
            val region = nodes.single { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
            assertEquals(LiveRegionMode.Polite, region.config[SemanticsProperties.LiveRegion])
            assertTrue("7 new messages" in view.chatTexts())
        }
    }

    @Test
    fun headingsFollowVisualOrder() {
        withConversation(content = {
            groupInfoScreen(sampleGroup(), style, ScrollState(0), InfoActions({}))
        }) { view ->
            val headings = view.chatNodes().filter { it.config.getOrNull(SemanticsProperties.Heading) != null }
            val names = headings.flatMap { it.config[SemanticsProperties.Text] }.map { it.text }
            assertEquals(listOf("Group", "Pinned", "Members", "Past"), names)
        }
    }
}
