package studio.apps.social.find

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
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
import studio.apps.social.drawn
import studio.apps.social.feed.FeedSamples
import studio.apps.social.feed.Said
import studio.apps.social.feed.Stamp
import studio.apps.social.node
import studio.apps.social.onScreen
import studio.apps.social.press
import studio.apps.social.print
import studio.apps.social.said
import studio.apps.social.spokenIn
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    private val keyboard =
        object : SoftwareKeyboardController {
            var up = false

            override fun show() {
                up = true
            }

            override fun hide() {
                up = false
            }
        }

    private fun looking(
        field: TextFieldState? = null,
        check: SocialHost.() -> Unit,
    ) = onScreen({
        CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
            StudioTheme(reduceMotion = true) {
                spokenIn(ENGLISH) { FindScreen(field ?: TextFieldState(face.typed), face, { opened += it.id }, {}) }
            }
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
            val places = rows().map { node(it).boundsInRoot }
            val signs = places.map { it.copy(left = it.right - SIGN, bottom = it.top + SIGN) }
            assertEquals(listOf(false, true), signs.map(::drawn), "and the eye sees which one is")
        }
    }

    /** It stands there until he types. Who only hears the page knows the field by it, also later. */
    @Test
    fun theFieldSaysWhatToType() {
        face = FindFace()
        looking { assertTrue(HINT in print() && HINT in said(), "${said()}") }
        face = FindFace("g", many.toPersistentList())
        looking { assertTrue(HINT !in print() && HINT in said(), "${print()}") }
    }

    /** He came back from what he found, or put the keyboard away to read. Either way he wants to write now. */
    @Test
    fun oneTouchEmptiesItAndTheKeyboardIsThereAgain() {
        val field = TextFieldState("gate")
        looking(field) {
            assertFalse(keyboard.up, "he reads")
            for (word in listOf("boat", "lamp")) {
                press("Clear")
                advance(SETTLE)
                assertEquals("", field.text.toString())
                assertTrue(node(HINT).config.getOrNull(SemanticsProperties.Focused) == true)
                assertTrue(keyboard.up, "before $word")
                keyboard.hide()
                field.setTextAndPlaceCursorAtEnd(word)
                advance(SETTLE)
            }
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
        const val SIGN = 32f
        const val HINT = "Type a word or a name"
        const val LATER = "Yesterday"
        const val BEFORE = "13 Mar 2030"
    }
}
