package studio.app

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext

internal class CachedReply(
    val route: Any,
    val key: Long,
    val stale: List<() -> Boolean>,
)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class CachedReplyTest {
    @get:Rule val frames = ActivityFrames()

    private class AtCache : RuntimeException()

    @Test
    fun returningMessageRequiresFreshReply() {
        val previous = RuntimeEnvironment.getFontScale()
        var observation = BEFORE_FIRST
        try {
            RuntimeEnvironment.setFontScale(LARGE)
            SlicePlayer(frames) { _, _ ->
                if (++observation == CHECKPOINT) throw AtCache()
            }.use { player ->
                assertThrows(AtCache::class.java) { player.playEpisodeOne() }
                player.checkReturn()
            }
            checkTwins()
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private fun SlicePlayer.checkReturn() {
        val before = state
        val label = words(LexKeys.LIVE_REPLY_ACTION)
        val dismiss = words(LexKeys.LIVE_QUOTE_DISMISS)
        val mounted = nodes()
        val owners = buildList<SemanticsOwner> { root.collectShownOwners(this) }

        fun raw() = owners.flatMap { it.getAllSemanticsNodes(false) }
        val row = raw().cachedReply(label, mounted)
        val thread = OpContext.InThread(checkNotNull(before.viewState.openThread))
        val expected = before.view.items(thread).single { it.seq.toLong() == row.key } as Item.Bubble

        fun verify(quotes: Int) {
            check(root === activity.window.decorView)
            check(row.stale.none { it() })
            check(nodes().count { it.visibleAtCheckpoint() && dismiss in it.labels() } == quotes)
            val current = state
            check(current.viewState.openThread == before.viewState.openThread && current.director == before.director)
            check(
                current.readThrough == before.readThrough &&
                    current.viewState.readThrough == before.viewState.readThrough,
            )
            check(current.committedInputs == before.committedInputs && current.lastRejection == null)
        }

        verify(NO_QUOTES)
        mounted.reveal(row.key)
        repeat(SCROLL_FRAMES) {
            frames.step()
            verify(NO_QUOTES)
        }
        val merged = nodes()
        val fresh = raw().mapNotNull { it.returnedReply(row, label, merged) }.single()
        check(fresh !in row.stale)
        val selected = checkQuote(expected, fresh)
        settle()
        verify(ONE_QUOTE)
        check(selected.row() == expected)
        val close = nodes().single { it.visibleAtCheckpoint() && dismiss in it.labels() }
        check(close.directClick()())
        settle()
        verify(NO_QUOTES)
        check(selected.value == null)
    }

    // Watch the composer's actual selection, independently of preview text and the dismiss button.
    private fun checkQuote(
        expected: Item.Bubble,
        reply: () -> Boolean,
    ): MutableState<*> {
        val writes = mutableListOf<MutableState<*>>()
        Snapshot.observe(writeObserver = { state ->
            if (state is MutableState<*> && selection.isInstance(state.value)) writes.add(state)
        }) { check(reply()) }
        return writes.single().also { check(it.row() == expected) }
    }

    private fun MutableState<*>.row() =
        selection.getDeclaredMethod("getRow").apply { isAccessible = true }.invoke(checkNotNull(value)) as Item.Bubble

    private fun checkTwins() {
        val body = Body.Text("same")
        val left = Item.Bubble(LEFT, null, ContactId("synthetic"), body)
        val right = left.copy(seq = RIGHT)
        val selected = mutableStateOf<Any?>(null)
        val make = selection.declaredConstructors.single().apply { isAccessible = true }
        val label = LexKeys.LIVE_REPLY_ACTION
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val view = ComposeView(controller.get())
            view.setContent {
                Row {
                    for (row in listOf(left, right)) {
                        val reply =
                            CustomAccessibilityAction(label) {
                                selected.value = make.newInstance(row, RIGHT)
                                true
                            }
                        BasicText(body.text, Modifier.size(SIDE.dp).semantics { customActions = listOf(reply) })
                    }
                }
            }
            controller.get().setContentView(view)
            val replies = view.twinReplies(label)
            checkQuote(left, replies.first())
            checkQuote(right, replies.last())
            assertThrows(IllegalStateException::class.java) { checkQuote(right, replies.first()) }
        }
    }

    private fun ComposeView.twinReplies(label: String): List<() -> Boolean> {
        val spec = View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY)
        measure(spec, spec)
        layout(FIRST_INDEX, FIRST_INDEX, WIDTH, WIDTH)
        val root = getChildAt(FIRST_INDEX) as RootForTest
        root.measureAndLayoutForTest()
        val owners =
            root.semanticsOwner
                .getAllSemanticsNodes(true)
                .filter { SemanticsActions.CustomActions in it.config }
                .sortedBy { it.boundsInWindow.left }
        check(owners.size == PAIR && owners.first().boundsInWindow.right <= owners.last().boundsInWindow.left)
        return owners.map { owner ->
            owner.checkTarget()
            owner.config[SemanticsActions.CustomActions].single { it.label == label }.action
        }
    }

    private fun List<SemanticsNode>.reveal(key: Long) {
        val (scroll, index) =
            mapNotNull { node ->
                val action = node.config.getOrNull(SemanticsActions.ScrollToIndex)?.action ?: return@mapNotNull null
                val index =
                    node.config.getOrNull(SemanticsProperties.IndexForKey)?.invoke(key) ?: return@mapNotNull null
                if (index < FIRST_INDEX) null else action to index
            }.single()
        check(scroll(index))
    }

    private companion object {
        val selection = Class.forName("studio.apps.chat.composer.QuoteSelection")
        const val LEFT = 1
        const val RIGHT = 2
        const val SIDE = 64
        const val PAIR = 2
        const val WIDTH = SIDE * PAIR
        const val BEFORE_FIRST = 0
        const val FIRST_INDEX = 0
        const val NO_QUOTES = 0
        const val ONE_QUOTE = 1
        const val CHECKPOINT = 55
        const val LARGE = 1.3f
        const val SCROLL_FRAMES = 24
    }
}
