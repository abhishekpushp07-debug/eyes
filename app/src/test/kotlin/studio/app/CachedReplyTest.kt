package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.script.model.LexKeys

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
        val row = raw().cachedReply(label)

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
        val fresh = raw().mapNotNull { it.returnedReply(row, label) }.single()
        val exposed =
            nodes().single { node ->
                node.config
                    .getOrNull(SemanticsActions.CustomActions)
                    .orEmpty()
                    .any { it.action === fresh }
            }
        exposed.checkTarget()
        check(fresh !in row.stale && fresh())
        settle()
        verify(ONE_QUOTE)
        val close = nodes().single { it.visibleAtCheckpoint() && dismiss in it.labels() }
        check(close.directClick()())
        settle()
        verify(NO_QUOTES)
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
        const val BEFORE_FIRST = 0
        const val FIRST_INDEX = 0
        const val NO_QUOTES = 0
        const val ONE_QUOTE = 1
        const val CHECKPOINT = 55
        const val LARGE = 1.3f
        const val SCROLL_FRAMES = 24
    }
}
