package studio.apps.social.feed

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.SampleWords
import studio.apps.social.SocialSamples
import studio.apps.social.onScreen
import studio.apps.social.press
import studio.apps.social.said
import studio.apps.social.spokenIn
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class FeedScrollTest {
    private val old = FeedFace("Square", FeedSamples.posts, SocialSamples.lasting)
    private val two = listOf("n1", "n2").map { FeedSamples.posts.last().copy(id = it) }
    private val feed = mutableStateOf(old)

    @Test
    fun aNewPostLeavesTheFirstVisiblePostWhereItWasUntilItIsAskedFor() = reading(FAR, HALFWAY)

    @Test
    fun atTheTopNothingMovesEither() = reading(TOP, TOP)

    private fun reading(
        index: Int,
        offset: Int,
    ) {
        val list = LazyListState(index, offset)
        val screen = SocialSamples
        onScreen({
            StudioTheme {
                spokenIn(SampleWords.english) {
                    FeedScreen(feed.value, FeedSamples.acts, { a, m -> screen.Painted(a, m) }, scroll = list)
                }
            }
        }) {
            advance(SETTLE)
            val before = list.places()
            feed.value = old.copy(posts = (two + old.posts).toPersistentList())
            advance(SETTLE)
            assertEquals(before, list.places())
            assertTrue(NEWER in said())
            press(NEWER)
            advance(SETTLE)
            assertEquals("stories", list.places().first().first)
            assertTrue(list.places().any { it.first == "post:n1" })
            assertFalse(NEWER in said())
        }
    }

    private fun LazyListState.places(): List<Pair<Any, Int>> = layoutInfo.visibleItemsInfo.map { it.key to it.offset }

    private companion object {
        const val TOP = 0
        const val FAR = 3
        const val HALFWAY = 40
        const val SETTLE = 96L
        const val NEWER = "2 newer posts"
    }
}
