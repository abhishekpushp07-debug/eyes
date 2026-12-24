package studio.apps.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ConversationCells
import studio.apps.chat.list.ROW_HEIGHT_DP
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import studio.engine.ListBestRoute
import studio.kernel.ThreadId
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class EpisodeListTest {
    private val route = ListBestRoute()
    private val strings = ChatStrings(route.words)
    private val plugin = ChatPlugin.fromManifest(route.app, ChatKind.CHAT, route.title.cast.threads)
    private val cells = ConversationCells(plugin, strings.kinds)
    private val actions = RowActions({})
    private val scroll = LazyListState()
    private val draws = mutableMapOf<ThreadId, Int>()
    private val style = sampleStyle().let { RowStyle(it.palette, it.avatar, strings.typing, strings::row) }
    private val expected = mutableMapOf<ListMoment, List<ListObservation>>()
    private val actual = mutableMapOf<ListMoment, List<ListObservation>>()
    private val observations = mutableListOf<List<Int>>()

    @Test
    fun bestRouteMatchesTheThreeMountedLists() {
        val samples = ListSession(route).play()
        val oracle = ListOracle(route)
        val capacity = samples.values.maxOf { frame -> frame.rows.size }
        withConversation(ChatViewport(height = (capacity + 1) * ROW_HEIGHT_DP), { content() }) { view ->
            for (moment in ListMoment.entries) {
                val frame = samples.getValue(moment)
                expected[moment] = oracle.expected(moment, frame.state)
                verifyList(view, moment, frame)
            }
        }
        E1ListCheckpointsTest.compare(expected, actual)
        for (row in observations) println("LIST_CHECK\t" + row.joinToString("\t"))
        println("GROUP_CREATION\t" + route.groupKinds.joinToString("\t") { if (it) "1" else "0" })
        println("LIST_ROUTE\t${route.inputs.size}\t1")
    }

    @Composable
    private fun content() {
        threadList(cells.order, scroll, movement = { Modifier }) { data, typing, placement ->
            SideEffect { draws[data.label.id] = draws.getOrDefault(data.label.id, 0) + 1 }
            threadRow(data, typing, style, actions, placement)
        }
    }

    private fun verifyList(view: ComposeView, moment: ListMoment, frame: MomentFrame) {
        val before = draws.values.sum()
        val kinds = route.previewKinds(frame.state)
        cells.update(frame.rows)
        view.layoutChat()
        val updates = draws.values.sum() - before
        val ordered = cells.order.value
        val labels = view.chatNodes().mapNotNull { it.chatLabel() }
        val descriptions = ordered.map { cell ->
            val row = cell.row.value
            strings.row(row, if (cell.typing.value) strings.typing else row.preview)
        }
        check(descriptions == labels) { "Mounted order or preview differs at ${moment.ordinal}" }
        check(ordered.all { draws.getOrDefault(it.id, 0) > 0 })
        val result = ordered.map { cell ->
            val data = cell.row.value
            val category = kinds.getValue(cell.id)?.let(PreviewCategory::valueOf)
            E1ListCheckpointsTest.observe(cell.id, category, data.preview, data.unread)
        }
        actual[moment] = result
        val marks = result.associate { it.thread to it.unread }
        check(plugin.badge(marks) == expected.getValue(moment).sumOf { it.unread })
        val last = draws.values.sum()
        cells.update(frame.rows)
        view.settleChat()
        val same = draws.values.sum() - last
        check(same == 0)
        observations += listOf(
            moment.ordinal, result.size, result.count { it.kind == PreviewCategory.TEXT },
            result.count { it.kind == PreviewCategory.MEDIA }, result.count { it.kind == PreviewCategory.PILL },
            result.count { it.kind == null }, result.sumOf { it.graphemes }, result.sumOf { it.unread }, updates, same,
        )
        val ordinals = route.title.cast.threads.map { it.id }
        val fingerprint = result.joinToString(" ") { row ->
            listOf(ordinals.indexOf(row.thread), row.kind?.ordinal ?: -1, row.graphemes, row.unread).joinToString(",")
        }
        println("ORDERED_NUMBERS\t${moment.ordinal}\t$fingerprint")
    }
}
