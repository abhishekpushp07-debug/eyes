package studio.apps.social

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.social.reel.ReelSamples
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What the player's own character puts up can be long. It never pushes the page off the screen or its own button with it, and
 * he reads all of it before it goes up, on the smallest phone and in the largest print too (decision 167).
 */
@Suppress("MagicNumber")
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
internal class OwnWordsTest(
    private val print: Float,
) {
    private val before = RuntimeEnvironment.getFontScale()
    private val evening =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, HOME, 20),
            say(me, LONG, 20, 5),
            Op.Lock("Night", true),
            social = SocialTable(post = listOf(Post("home", lineAt(1)), Post("mine", lineAt(2)))),
        )

    @BeforeTest
    fun enlarge() = RuntimeEnvironment.setFontScale(print)

    @AfterTest
    fun back() = RuntimeEnvironment.setFontScale(before)

    @Test
    fun thePageStaysOverThemAndTheButtonBesideThem() =
        played(evening) {
            turnTo(OpContext.InApp(square))
            assertTrue(sees(LONG) && sees("Post"), "${screen.said()}")
            touch(HOME)
            val glass = screen.view
            for (label in listOf("Back", "Post")) {
                val place = screen.places(label).single()
                assertTrue(place.height >= 48 && place.width >= 48 && place.bottom <= glass.height, "$label at $place")
            }
            assertTrue(screen.places(LONG).single().height <= glass.height / 2f, "${screen.places(LONG)}")
            assertEquals(568, glass.height)
            // It stands at the last word, where he writes. From there he draws it down to the first one.
            val words = screen.node(LONG).config
            val range = words[SemanticsProperties.VerticalScrollAxisRange]
            assertTrue(range.reverseScrolling && range.value() == 0f)
            assertTrue(checkNotNull(words[SemanticsActions.ScrollBy].action)(0f, range.maxValue()))
            settle()
            assertEquals(range.maxValue(), range.value())
        }

    companion object {
        private const val HOME = "Home by nine"
        private const val WALK = "I walked along the river tonight and nobody was there, only the lamp over the boat."
        private val LONG = List(4) { WALK }.joinToString(" ")

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "print {0}")
        fun prints(): List<Float> = listOf(1f, 1.5f, 2f)
    }
}
