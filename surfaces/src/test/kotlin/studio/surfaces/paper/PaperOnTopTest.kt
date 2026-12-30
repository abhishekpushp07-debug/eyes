package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.label
import studio.surfaces.paper.TornTray.FAR
import studio.surfaces.paper.TornTray.LONG
import studio.surfaces.paper.TornTray.NEAR

/** What the hand holds is on top. The same part of it is looked at over an empty table and over other things. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperOnTopTest {
    private lateinit var view: View

    @Test
    fun aPieceInTheHandIsOverTheTray() =
        paperPage(PaperSample.torn, still = true, { view = it }) {
            alike(thumb(NEAR).center, Offset(0f, -60f), Offset(0f, -330f), thumb(FAR))
        }

    @Test
    fun aNameInTheHandIsOverTheOtherNames() =
        paperPage(PaperSample.covered, still = true, { view = it }) {
            val (name, last) =
                listOf("Weatherby", "Lee").map { word ->
                    nodes().single { it.clickable && it.label == word }.boundsInRoot
                }
            val way = last.center - name.center
            alike(name.center, way, way - Offset(0f, 200f), last.deflate(1f))
        }

    /** The finger goes from [from] over [what] lies on the screen, and from there to the free place. */
    private fun SpokenScreen.alike(
        from: Offset,
        over: Offset,
        free: Offset,
        what: Rect,
    ) {
        val before = seen(what)
        val hand = PaperHand(view)
        hand.down(listOf(from))
        hand.move(listOf(from + over))
        advance(LONG)
        val covered = seen(what)
        hand.move(listOf(from + free))
        advance(LONG)
        assertFalse("Nothing went over it", before.sameAs(covered))
        assertTrue("Something is over the paper", seen(what.translate(free - over)).sameAs(covered))
        hand.up()
    }

    private fun SpokenScreen.seen(what: Rect): Bitmap {
        nodes()
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(picture))
        return what.run { Bitmap.createBitmap(picture, left.toInt(), top.toInt(), width.toInt(), height.toInt()) }
    }
}
