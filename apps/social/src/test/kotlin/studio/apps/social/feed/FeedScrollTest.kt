package studio.apps.social.feed

import android.view.MotionEvent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.SocialHost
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
    private val two = listOf("n1", "n2").map { FeedSamples.curtains.copy(id = it) }
    private val feed = mutableStateOf(old)
    private var acts = FeedSamples.acts

    @Test
    fun aNewPostLeavesTheFirstVisiblePostWhereItWasUntilItIsAskedFor() =
        reading(FAR, HALFWAY) { list ->
            val before = list.places()
            arrive()
            assertEquals(before, list.places())
            assertTrue(NEWER in said())
            press(NEWER)
            advance(SETTLE)
            assertArrived(list)
        }

    @Test
    fun atRestAtTheTopItComesInByItself() = reading(TOP, TOP) { list -> assertArrived(list.also { arrive() }) }

    @Test
    fun withoutStoriesTheNewestIsStillWhatHeSees() {
        feed.value = old.copy(stories = persistentListOf())
        reading(TOP, TOP) { list -> assertArrived(list.also { arrive() }) }
    }

    @Test
    fun itWaitsForAFingerOnTheList() =
        reading(TOP, TOP) { list ->
            touch(MotionEvent.ACTION_DOWN)
            val before = list.places()
            arrive()
            assertEquals(before, list.places())
            assertTrue(NEWER in said())
            touch(MotionEvent.ACTION_CANCEL)
            advance(SETTLE)
            assertArrived(list)
        }

    @Test
    fun withoutAWayToSearchThereIsNoButton() {
        reading(TOP, TOP) { assertTrue(SEARCH in said()) }
        acts = FeedActs({}, {}, {})
        reading(TOP, TOP) { assertFalse(SEARCH in said()) }
    }

    private fun SocialHost.arrive() {
        feed.value = feed.value.copy(entries = (two + feed.value.entries).toPersistentList())
        advance(SETTLE)
    }

    private fun SocialHost.assertArrived(list: LazyListState) {
        assertEquals(TOP, list.firstVisibleItemIndex)
        assertTrue(list.places().any { it.first == "post:n1" })
        assertFalse(NEWER in said())
    }

    private fun reading(
        index: Int,
        offset: Int,
        block: SocialHost.(LazyListState) -> Unit,
    ) {
        val list = LazyListState(index, offset)
        val screen = SocialSamples
        onScreen({
            StudioTheme {
                spokenIn(ENGLISH) {
                    FeedScreen(feed.value, acts, { a, m -> screen.Painted(a, m) }, scroll = list)
                }
            }
        }) {
            advance(SETTLE)
            block(list)
        }
    }

    private fun LazyListState.places(): List<Pair<Any, Int>> = layoutInfo.visibleItemsInfo.map { it.key to it.offset }

    private companion object {
        const val TOP = 0
        const val FAR = 3
        const val HALFWAY = 40
        const val SETTLE = 640L
        const val SEARCH = "Search"
        const val NEWER = "2 newer posts"
    }
}
