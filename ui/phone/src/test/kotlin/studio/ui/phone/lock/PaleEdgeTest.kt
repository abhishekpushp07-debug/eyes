package studio.ui.phone.lock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.lockStyle
import studio.ui.phone.resizeShell
import studio.ui.phone.settleShell
import studio.ui.phone.shellNodes
import studio.ui.phone.withShell
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A moment that is longer than the lock of a small phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaleEdgeTest {
    /** He sees by the paleness that more stands above, and none where all of it stands there. */
    @Test
    fun theWordsGrowPaleOnlyWhereTheyGoOn() {
        moment(LONG) {
            assertEquals(listOf(true, false), pale(), "he comes in at the end")
            scroll(-FAR)
            assertEquals(listOf(false, true), pale(), "at the beginning")
            scroll(FAR / HALF)
            assertEquals(listOf(true, true), pale(), "in the middle")
        }
        moment(ONCE) { assertEquals(listOf(false, false), pale(), "all of it is there") }
    }

    private fun moment(
        times: Int,
        look: ComposeView.() -> Unit,
    ) {
        val road = persistentListOf(scene(ONCE, ASKED.repeat(times), SAID.repeat(times)))
        withShell({
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), LocalRoad provides Road({ road }) {}) {
                StudioTheme(reduceMotion = true) {
                    recapSurface(Recap(StoryInstant(NOW), persistentListOf()), lockStyle(true), "") {}
                }
            }
        }) { view ->
            view.resizeShell(WIDE, HIGH)
            view.turn()
            view.look()
        }
    }

    /** The card around them speaks for them, and the rows of the lock are a list too. */
    private fun ComposeView.words() =
        shellNodes(unmerged = true).first { SemanticsProperties.VerticalScrollAxisRange in it.config }

    private fun ComposeView.scroll(by: Float) {
        assertTrue(words().config[SemanticsActions.ScrollBy].action?.invoke(ASIDE, by) == true)
        settleShell()
    }

    /** Whether only the wallpaper is left on the first and on the last line of dots of his words. */
    private fun ComposeView.pale(): List<Boolean> {
        val place = words().boundsInRoot
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
        val wall = picture.getPixel(EDGE, place.center.y.roundToInt())
        return listOf(place.top.roundToInt(), place.bottom.roundToInt().dec()).map { line ->
            (place.left.roundToInt() until place.right.roundToInt()).all { near(picture.getPixel(it, line), wall) }
        }
    }

    private fun near(
        one: Int,
        other: Int,
    ) = listOf(Color::red, Color::green, Color::blue).all { part -> part(one) - part(other) in -LITTLE..LITTLE }

    private companion object {
        const val ONCE = 1
        const val LONG = 24
        const val ASKED = "Who was up here after six? "
        const val SAID = "Wick had a key. "
        const val WIDE = 360
        const val HIGH = 640
        const val NOW = 9_000L
        const val FAR = 5_000f
        const val HALF = 40
        const val LITTLE = 12
        const val EDGE = 0
        const val ASIDE = 0f
    }
}
