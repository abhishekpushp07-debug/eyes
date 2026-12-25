package studio.apps.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ConversationCells
import studio.apps.chat.list.ROW_HEIGHT_DP
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import studio.engine.query.mediaPreview
import studio.engine.world.Item
import studio.kernel.Graphemes
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.membershipText
import studio.ui.kit.StudioTheme
import studio.ui.phone.notify.callLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal enum class ListMoment { FIRST_GROUP, SECOND_GROUP, END }

internal enum class PreviewCategory { TEXT, MEDIA, PILL }

internal data class ListObservation(
    val thread: ThreadId,
    val kind: PreviewCategory?,
    val graphemes: Int,
    val unread: Int,
)

/** The baseline stores cast ordinals, category, grapheme length and badge, never dialogue or contact names. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
internal class E1ListCheckpointsTest {
    private val route = EpisodeListRoute()
    private val cast = route.title.cast
    private val words = ChatStrings(route.words)
    private val plugin = ChatPlugin.fromManifest(route.app, ChatKind.CHAT, cast.threads)
    private val cells = ConversationCells(plugin, words.kinds)
    private val actions = RowActions({})
    private val scroll = LazyListState()

    @Test
    fun threeMountedBestRouteListsMatchTheRecordedOrderAndPreview() {
        val samples = EpisodeListSession(route).play()
        val expected = expected()
        val last = expected.getValue(ListMoment.END).map { it.thread }
        assertTrue(last == route.finalOrder, "Ending order disagrees with the accepted route")
        val actual = mutableMapOf<ListMoment, List<ListObservation>>()
        val height = (expected.values.maxOf { it.size } + 1) * ROW_HEIGHT_DP
        withConversation(ChatViewport(height = height), {
            StudioTheme {
                val style = rememberChatStyle(cast, route.words)
                threadList(cells.order, scroll, movement = { Modifier }) { data, typing, placement ->
                    threadRow(data, typing, style.row, actions, placement)
                }
            }
        }) { view ->
            for ((moment, frame) in samples) {
                cells.update(frame.rows)
                view.layoutChat()
                val ordered = cells.order.value
                val labels = view.chatNodes().mapNotNull { it.chatLabel() }
                val descriptions =
                    ordered.map { cell ->
                        val row = cell.row.value
                        words.row(row, if (cell.typing.value) words.typing else row.preview)
                    }
                assertTrue(descriptions == labels, "Mounted order or preview differs at $moment")
                actual[moment] =
                    ordered.map { cell ->
                        val row = cell.row.value
                        E1ListCheckpointsTest.observe(cell.id, frame.kind(cell.id), row.preview, row.unread)
                    }
            }
        }
        E1ListCheckpointsTest.compare(expected, actual)
    }

    private fun expected(): Map<ListMoment, List<ListObservation>> {
        val source = checkNotNull(javaClass.getResourceAsStream("/list-checkpoints.tsv"))
        return source.bufferedReader().useLines { rows ->
            rows.associate { line ->
                val (_, moment, observations) = line.split('\t')
                ListMoment.entries[moment.toInt()] to
                    observations.split(' ').map {
                        val (order, kind, length, unread) = it.split(',').map(String::toInt)
                        ListObservation(cast.threads[order].id, PreviewCategory.entries.getOrNull(kind), length, unread)
                    }
            }
        }
    }

    private fun MomentFrame.kind(id: ThreadId): PreviewCategory? =
        state.view.items(OpContext.InThread(id)).asReversed().firstNotNullOfOrNull { row ->
            when (row) {
                is Item.Bubble -> {
                    if (row.body is Body.Text) PreviewCategory.TEXT else PreviewCategory.MEDIA
                }

                is Item.Pill -> {
                    PreviewCategory.PILL.takeIf { displaysPill(id, row) }
                }

                is Item.Deleted, is Item.PinDrop, is Item.CardEarned -> {
                    PreviewCategory.PILL
                }

                else -> {
                    null
                }
            }
        }

    private fun MomentFrame.displaysPill(
        id: ThreadId,
        row: Item.Pill,
    ): Boolean {
        val event = row.event
        if (event.kind in setOf("reminder", "app.notice", "banners")) return false
        if ("label" in event.fields || "text" in event.fields) return true
        return cast.membershipText(event, route.words) != null ||
            row.callLabel(id) != null || state.view.mediaPreview(id, row, route.words) != null
    }

    /** Local-only expectations and observations. Never include title text, thread IDs or counts in failure logs. */
    companion object {
        fun observe(
            thread: ThreadId,
            kind: PreviewCategory?,
            preview: String,
            unread: Int,
        ): ListObservation = ListObservation(thread, kind, Graphemes.count(preview), unread)

        fun compare(
            expected: Map<ListMoment, List<ListObservation>>,
            actual: Map<ListMoment, List<ListObservation>>,
        ) {
            assertEquals(ListMoment.entries.toSet(), expected.keys)
            assertEquals(expected.keys, actual.keys)
            for (moment in ListMoment.entries) {
                val golden = expected.getValue(moment)
                val observed = actual.getValue(moment)
                assertTrue(golden.isNotEmpty(), "empty checkpoint at $moment")
                assertTrue(golden.size == observed.size, "list length at $moment")
                golden.zip(observed).forEachIndexed { index, (before, now) ->
                    val row = "$moment row ${index.inc()}"
                    assertTrue(before.thread == now.thread, "$row order")
                    assertTrue(before.kind == now.kind, "$row preview kind")
                    assertTrue(before.graphemes == now.graphemes, "$row preview length")
                    assertTrue(before.unread == now.unread, "$row unread")
                }
            }
        }
    }
}
