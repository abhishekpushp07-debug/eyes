package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.replyAction
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.photoBubbleView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Visible heights in a synthetic mdpi message.
internal class PhotoActionTest {
    @Test
    fun clippingOnlyThePhotoRetiresBothReaderActions() = interrupt(unplace = false)

    @Test
    fun unplacingOnlyThePhotoRetiresBothReaderActions() = interrupt(unplace = true)

    @Test
    fun placedClipRetiresReplyOpenAndHold() {
        val scales = listOf(1f, 1.3f, 2f)
        val observed = mutableListOf<Pair<Boolean, List<String>>>()
        for (scale in scales) {
            var y by mutableIntStateOf(-9)
            val hits = mutableListOf<String>()
            withConversation(ChatViewport(scale = scale), content = { photoAndNeighbor({ y }, hits) }) { view ->
                val photo = view.mediaNodes(merged = true).single { SemanticsActions.OnLongClick in it.config }
                val parent = checkNotNull(photo.parent)

                fun readActions(): List<() -> Boolean> {
                    val nodes = view.mediaNodes(merged = true)
                    val row = nodes.single { it.id == parent.id }
                    val child = nodes.single { it.id == photo.id }
                    for (node in listOf(row, child)) {
                        assertTrue(node.layoutInfo.isPlaced)
                        assertEquals(y.toFloat(), node.positionInRoot.y)
                        assertEquals(53f + y, node.boundsInRoot.height)
                    }
                    val neighbor = nodes.single { it.id != row.id && SemanticsActions.CustomActions in it.config }
                    assertTrue(neighbor.layoutInfo.isPlaced && !neighbor.boundsInRoot.isEmpty)
                    return listOf(
                        row.config[SemanticsActions.CustomActions].single().action,
                        checkNotNull(child.config[SemanticsActions.OnClick].action),
                        checkNotNull(child.config[SemanticsActions.OnLongClick].action),
                    )
                }

                val saved = readActions()
                y = -53
                view.settleChat(1)
                val hidden = readActions()
                y = -9
                view.settleChat(1)
                val fresh = readActions()
                for (invoke in saved + hidden + fresh) {
                    observed += invoke() to hits.toList()
                    hits.clear()
                }
            }
        }
        val stale = List(6) { false to emptyList<String>() }
        val live = listOf("reply", "open", "hold").map { true to listOf(it) }
        assertEquals(scales.flatMap { stale + live }, observed)
    }

    @Composable
    private fun photoAndNeighbor(
        y: () -> Int,
        hits: MutableList<String>,
    ) {
        val size = DpSize(240.dp, 53.dp)
        val actions = remember(hits) { PhotoActions({ hits += "open" }, { hits += "hold" }) }
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Column(Modifier.offset { IntOffset(0, y()) }) {
                withMessageActions({ true }) {
                    Box(Modifier.messageBounds().replyAction("Reply") { hits += "reply" }) {
                        photoBubbleView(PhotoBubble("12.30", false), size, actions) {
                            Box(Modifier.fillMaxSize())
                        }
                    }
                }
                withMessageActions({ true }) {
                    Box(Modifier.size(size).messageBounds().replyAction("Reply") { hits += "neighbor" })
                }
            }
        }
    }

    @Test
    fun aReplacementCannotInheritATapOrHold() {
        var index by mutableIntStateOf(0)
        val hits = mutableListOf<String>()
        withConversation(content = {
            val id = index
            val actions = remember(id) { PhotoActions({ hits += "open $id" }, { hits += "hold $id" }) }
            Box(Modifier.fillMaxSize()) {
                photoBubbleView(PhotoBubble("12.30", false), DpSize(240.dp, 180.dp), actions) {
                    Box(Modifier.fillMaxSize())
                }
            }
        }) { view ->
            fun photo() = view.mediaNodes(merged = true).single { SemanticsActions.OnLongClick in it.config }

            for (hold in listOf(false, true)) {
                val saved = photo().actions()
                val finger = TimelineFinger(view, Offset(120f, 90f))
                index++
                view.layoutChat()
                assertEquals(false to false, saved())
                if (hold) view.settleChat(40)
                finger.lift()
                view.settleChat()
                assertTrue(hits.isEmpty(), "Replacement received $hits")
            }
            assertEquals(true to true, photo().actions()())
            assertEquals(listOf("open 2", "hold 2"), hits)
            val fresh = TimelineFinger(view, Offset(120f, 90f))
            fresh.lift()
            view.settleChat()
            assertEquals(listOf("open 2", "hold 2", "open 2"), hits)
        }
    }

    private fun interrupt(unplace: Boolean) {
        var visible by mutableIntStateOf(48)
        var placed by mutableStateOf(true)
        val opens = mutableListOf<Float>()
        var holds = 0
        val actions = PhotoActions({ opens += it.height }, { holds++ })
        withConversation(content = { clippedPhoto(actions, { placed }, { visible }) }) { view ->
            fun photo() = view.mediaNodes(merged = true).single { SemanticsActions.OnLongClick in it.config }

            val original = photo()
            assertEquals(48f, original.boundsInRoot.height)
            val saved = original.actions()
            visible = 47
            view.settleChat(1)
            assertEquals(47f, photo().boundsInRoot.height)
            assertEquals(true to true, saved())

            if (unplace) placed = false else visible = 0
            view.settleChat(1)
            val away = photo()
            assertEquals(original.id, away.id)
            assertEquals(!unplace, away.layoutInfo.isPlaced)
            if (!unplace) assertTrue(away.boundsInRoot.isEmpty)
            val hidden = away.actions()
            assertEquals(false to false, saved())
            assertEquals(false to false, hidden())

            placed = true
            visible = 48
            view.settleChat(1)
            val back = photo()
            assertEquals(original.id, back.id)
            assertTrue(back.layoutInfo.isPlaced)
            assertEquals(48f, back.boundsInRoot.height)
            assertEquals(false to false, saved())
            assertEquals(false to false, hidden())
            assertEquals(true to true, back.actions()())
            assertEquals(listOf(47f, 48f), opens)
            assertEquals(2, holds)
        }
    }

    @Composable
    private fun clippedPhoto(
        actions: PhotoActions,
        placed: () -> Boolean,
        visible: () -> Int,
    ) {
        val size = DpSize(240.dp, 180.dp)
        Box(Modifier.fillMaxSize()) {
            withMessageActions({ true }) {
                Layout(
                    modifier = Modifier.size(size).clipToBounds().messageBounds(),
                    content = {
                        photoBubbleView(PhotoBubble("12.30", false), size, actions) { Box(Modifier.fillMaxSize()) }
                    },
                ) { children, constraints ->
                    val photo = children.single().measure(constraints)
                    layout(photo.width, photo.height) {
                        if (placed()) photo.place(0, visible() - photo.height)
                    }
                }
            }
        }
    }

    private fun SemanticsNode.actions(): () -> Pair<Boolean, Boolean> {
        val open = checkNotNull(config[SemanticsActions.OnClick].action)
        val select = checkNotNull(config[SemanticsActions.OnLongClick].action)
        return { open() to select() }
    }
}
