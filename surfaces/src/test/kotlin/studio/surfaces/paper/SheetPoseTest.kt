package studio.surfaces.paper

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Test
import studio.script.model.story.PaperBox
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A sheet in a window that changes under it. */
@Suppress("MagicNumber") // Windows in pixels and places on the sheet.
internal class SheetPoseTest {
    @Test
    fun aSheetThatHasNoWindowYetLiesAtItsCorner() {
        for (window in listOf(Size.Zero, Size(336f, 420f))) {
            val pose = SheetPose().apply { lie(window, 0.8f) }
            assertEquals(Offset.Zero to 1f, pose.at to pose.scale)
        }
    }

    /** In a split screen a window can lose all its room for a moment. */
    @Test
    fun aWindowThatVanishesDoesNotTakeTheSheetAlong() {
        val pose = SheetPose().apply { lie(TALL, 0.8f) }
        pose.move(Offset(200f, 100f), Offset.Zero, 3f)
        pose.lie(Size.Zero, 0.8f)
        pose.lie(TALL, 0.8f)
        val whole = pose.box(PaperBox(0.0, 0.0, 1.0, 1.0))
        assertTrue(
            whole.left <= 0 && whole.right >= TALL.width && whole.top <= 0 && whole.bottom >= TALL.height,
            "$whole",
        )
    }

    @Test
    fun whatLiesInTheMiddleStaysThereWhenThePhoneIsTurned() {
        for ((window, turned) in listOf(TALL to WIDE, WIDE to TALL)) {
            val pose = SheetPose().apply { lie(window, 0.8f) }
            pose.move(Offset.Zero, Offset.Zero, 4f)
            val looked = PaperBox(0.6, 0.55, 0.02, 0.02)
            pose.move(Offset.Zero, window.middle() - pose.box(looked).center, 1f)
            assertTrue((pose.box(looked).center - window.middle()).getDistance() < 1f)
            pose.lie(turned, 0.8f)
            val away = (pose.box(looked).center - turned.middle()).getDistance()
            assertTrue(away < 1f, "$window to $turned: $away")
        }
    }

    /** He goes back to the talk and comes again, on the same phone or on one that he has turned meanwhile. */
    @Test
    fun aSheetThatWasBroughtCloserIsStillClose() {
        val pose = SheetPose().apply { lie(TALL, 0.8f) }
        pose.move(Offset.Zero, Offset.Zero, 4f)
        val looked = PaperBox(0.6, 0.55, 0.02, 0.02)
        pose.move(Offset.Zero, TALL.middle() - pose.box(looked).center, 1f)
        for (window in listOf(TALL, WIDE)) {
            val back = checkNotNull(read(checkNotNull(with(SheetPose.Saver) { SaverScope { true }.save(pose) })))
            back.lie(window, 0.8f)
            assertEquals(4f, back.scale)
            assertTrue((back.box(looked).center - window.middle()).getDistance() < 1f, "$window")
        }
    }

    /** What another build of the app wrote is no pose, or one that keeps the sheet in its window. */
    @Test
    fun aPoseThatMakesNoSenseIsNone() {
        for (bad in listOf(listOf(2f), listOf(1f, 0f, 0f, Float.NaN, 0f), listOf(1f, 0f, "x", 0f, 0f), "x")) {
            assertNull(read(bad), "$bad")
        }
        val far = checkNotNull(read(listOf(900f, 1e9f, -1e9f, -5f, 100f))).apply { lie(TALL, 0.8f) }
        val whole = far.box(PaperBox(0.0, 0.0, 1.0, 1.0))
        assertTrue(whole.left <= 0 && whole.right >= TALL.width - 1 && whole.width <= 5 * TALL.width, "$whole")
    }

    @Suppress("UNCHECKED_CAST") // The registry hands back whatever it was given.
    private fun read(kept: Any): SheetPose? = (SheetPose.Saver as Saver<SheetPose, Any>).restore(kept)

    /** Room taken from below, by a bar that comes late, does not push the first line of a page out of its window. */
    @Test
    fun aLowerWindowStillShowsTheFirstLine() {
        val pose = SheetPose().apply { lie(Size(336f, 250f), 1.2f) }
        pose.lie(Size(336f, 190f), 1.2f)
        assertEquals(Offset.Zero, pose.at)
    }

    private fun Size.middle() = Offset(width / 2, height / 2)

    private companion object {
        val TALL = Size(336f, 420f)
        val WIDE = Size(600f, 150f)
    }
}
