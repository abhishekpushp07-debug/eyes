package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

/** Only counts leave the private test. Real title images stay in memory and are recycled. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ViewportEpisodeListTest {
    private val route = ListBestRoute()
    private val words = ChatStrings(route.words)
    private val plugin = ChatPlugin.fromManifest(route.app, ChatKind.CHAT, route.title.cast.threads)
    private val actions = RowActions({})
    private val samples = ListSession(route).play()
    private val tall = ShotConfig.PhoneTall
    private val small = ShotConfig.PhoneSmall

    @Test
    fun titleLabelsAndTargetsSurviveEachScreenAndTheme() {
        val profiles = listOf(
            ChatViewport(tall.widthDp, tall.heightDp, tall.fontScale),
            ChatViewport(small.widthDp, small.heightDp, ShotConfig.LARGE_FONT),
            ChatViewport(small.widthDp, small.heightDp, 1.5f),
        )
        for (viewport in profiles) for (dark in listOf(false, true)) checkProfile(viewport, dark)
    }

    private fun checkProfile(viewport: ChatViewport, dark: Boolean) {
        val cells = ConversationCells(plugin, words.kinds)
        val scroll = LazyListState()
        val ink = sampleStyle(dark)
        val base = RowStyle(ink.palette, ink.avatar, words.typing, words::row)
        val fill = if (dark) Color(0xFF121823) else Color.White
        var checked = 0
        withConversation(viewport, {
            Box(Modifier.fillMaxSize().background(fill)) {
                threadList(cells.order, scroll, movement = { Modifier }) { data, typing, placement ->
                    val style = words.kinds.style(data.label.kind, base, base.palette.accent)
                    threadRow(data, typing, style, actions, placement)
                }
            }
        }) { view ->
            for (snapshot in samples.values) {
                cells.update(snapshot.rows)
                view.layoutChat()
                val labels = cells.order.value.map { item ->
                    val row = item.row.value
                    words.row(row, if (item.typing.value) words.typing else row.preview)
                }
                checkRows(view, scroll, labels, viewport)
                checked += labels.size
            }
        }
        val scale = (viewport.scale * 100).toInt()
        val theme = if (dark) 1 else 0
        println("LIST_VIEWPORT\t${viewport.width}\t${viewport.height}\t$scale\t$theme\t${samples.size}\t$checked")
    }

    private fun checkRows(view: ComposeView, scroll: LazyListState, labels: List<String>, viewport: ChatViewport) {
        val seen = mutableSetOf<Int>()
        for (index in labels.indices step (viewport.height / ROW_HEIGHT_DP)) {
            scroll.requestScrollToItem(index)
            view.layoutChat()
            if (index == 0) verifyPixels(view, viewport)
            val nodes = view.chatNodes()
            val collection = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.CollectionInfo) }.first()
            check(collection.rowCount == labels.size)
            val targets = nodes.filter {
                it.config.getOrNull(SemanticsProperties.Role) == Role.Button && it.boundsInRoot.height > 0f
            }
            val visible = scroll.layoutInfo.visibleItemsInfo.filter {
                it.offset < viewport.height && it.offset + it.size > 0
            }
            check(targets.map { it.chatLabel() } == visible.map { labels[it.index] })
            check(targets.zipWithNext().all { (a, b) -> a.boundsInRoot.bottom <= b.boundsInRoot.top })
            for ((target, item) in targets.zip(visible)) {
                check(target.size.height >= 48 && target.size.width >= 48)
                check(target.config.getOrNull(SemanticsActions.OnClick)?.action != null)
                if (target.boundsInRoot.height >= 48f) seen.add(item.index)
            }
        }
        check(seen == labels.indices.toSet())
    }

    private fun verifyPixels(view: ComposeView, profile: ChatViewport) {
        val bitmap = view.captureChat()
        try {
            check(bitmap.width == profile.width && bitmap.height == profile.height)
            val backdrop = bitmap.getPixel(0, 0)
            check((0 until bitmap.height step 6).any { y ->
                (0 until bitmap.width step 8).any { x -> bitmap.getPixel(x, y) != backdrop }
            })
        } finally {
            bitmap.recycle()
        }
    }
}
