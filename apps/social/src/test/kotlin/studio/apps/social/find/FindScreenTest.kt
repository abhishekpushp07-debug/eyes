package studio.apps.social.find

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.SocialHost
import studio.apps.social.feed.FeedSamples
import studio.apps.social.feed.Said
import studio.apps.social.feed.Stamp
import studio.apps.social.node
import studio.apps.social.onScreen
import studio.apps.social.said
import studio.apps.social.spokenIn
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the page of a search does by itself, without the story behind it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class FindScreenTest {
    private val many =
        List(MANY) {
            FoundFace("$it", Stamp(if (it < NEW) LATER else BEFORE, "20:00"), FeedSamples.ben, Said("Gate $it"))
        }
    private var face by mutableStateOf(FindFace("g", many.toPersistentList()))
    private val opened = mutableListOf<String>()

    private fun looking(check: SocialHost.() -> Unit) =
        onScreen({
            StudioTheme(reduceMotion = true) {
                spokenIn(ENGLISH) { FindScreen(TextFieldState(face.typed), face, { opened += it.id }, {}) }
            }
        }) {
            advance(SETTLE)
            check()
        }

    @Test
    fun aDayStandsOnceOverAllThatWasFoundOnIt() {
        face = FindFace("g", many.take(FEW).toPersistentList())
        looking { assertEquals(listOf(LATER, BEFORE), said().filter { it == LATER || it == BEFORE }) }
    }

    /** What he read far below for one word is no place to begin with the next. */
    @Test
    fun theNextLetterBeginsAtTheTop() =
        looking {
            val scroll = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollToIndex) }
            assertTrue(scroll.action?.invoke(BELOW) == true)
            advance(SETTLE)
            assertTrue(rows().none { "Gate 0" in it }, "${rows()}")
            face = FindFace("ga", face.found)
            advance(SETTLE)
            assertTrue("Gate 0" in rows().first(), "${rows()}")
        }

    /** Nobody who only hears the page asks again after every letter. */
    @Test
    fun howManyThereAreIsReadOutByItself() =
        looking {
            assertEquals(listOf("Found: $MANY"), told())
            face = FindFace("harbour", emptyList<FoundFace>().toPersistentList())
            advance(SETTLE)
            assertEquals(listOf("“harbour” appears nowhere"), told())
        }

    /** The writing says where he stands, and a touch that does nothing would be a broken promise. */
    @Test
    fun whatLeadsNowhereIsNoButton() {
        val lost = many.first().copy(id = "lost", what = Found.COMMENT, leads = false)
        face = FindFace("g", listOf(lost, many.last()).toPersistentList())
        looking {
            assertEquals(listOf(false, true), rows().map { SemanticsActions.OnClick in node(it).config })
        }
    }

    private fun SocialHost.rows() = said().filter { "Gate" in it }

    private fun SocialHost.told() =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }
            .flatMap { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }
            }

    private companion object {
        const val MANY = 40
        const val BELOW = 20
        const val NEW = 2
        const val FEW = 4
        const val SETTLE = 640L
        const val LATER = "Yesterday"
        const val BEFORE = "13 Mar 2030"
    }
}
