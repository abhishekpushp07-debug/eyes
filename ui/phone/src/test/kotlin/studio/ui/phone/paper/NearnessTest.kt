package studio.ui.phone.paper

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import studio.ui.phone.media.ZoomState
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A sheet that was brought closer, on a phone that is turned, put away, and given to a newer app. */
@Suppress("MagicNumber") // Rooms in pixels, and parts of a sheet.
internal class NearnessTest {
    private val upright = IntSize(360, 500)
    private val lying = IntSize(740, 240)

    @Suppress("UNCHECKED_CAST") // The app keeps it for a bundle and does not say as what.
    private val saver = Nearness.Saver as Saver<Nearness, Any>

    @Test
    fun whatLiesInTheMiddleStaysThereWhenThePhoneIsTurned() {
        val near = Nearness()
        val before = near.on(upright, RATIO).also { it.close() }
        val after = near.on(lying, RATIO)
        assertEquals(before.geometry.scale, after.geometry.scale)
        assertEquals(before.middle().y, after.middle().y, 0.001f)
    }

    /** The keyboard, or another app beside this one, may leave no room for a moment. */
    @Test
    fun aRoomThatIsGoneForAMomentTakesNothingAway() {
        val near = Nearness()
        val before = near.on(upright, RATIO).also { it.close() }
        assertEquals(
            0f,
            near
                .on(IntSize(360, 0), RATIO)
                .geometry.fitted.y,
        )
        val after = near.on(upright, RATIO)
        assertEquals(before.geometry.scale to before.geometry.offset, after.geometry.scale to after.geometry.offset)
    }

    @Test
    fun itComesBackAsItWasLeft() {
        val near = Nearness()
        val before = near.on(upright, RATIO).also { it.close() }
        val kept = assertNotNull(with(saver) { SaverScope { true }.save(near) })
        val after = assertNotNull(saver.restore(kept)).on(upright, RATIO)
        assertEquals(before.geometry.scale, after.geometry.scale)
        assertEquals(before.middle().y, after.middle().y, 0.001f)
    }

    /** Law 8: he would come back into the same crash at every start. */
    @Test
    fun whatMakesNoSenseLeavesTheSheetWhole() {
        for (kept in listOf("a word", listOf(2f), listOf(2f, Float.NaN, 0f), listOf(2f, "x", 0f), emptyList<Any>())) {
            assertNull(saver.restore(kept), "$kept")
        }
        val tiny = assertNotNull(saver.restore(listOf(0f, 9f, 9f))).on(upright, RATIO)
        assertEquals(1f, tiny.geometry.scale)
    }

    private fun ZoomState.close() = onGesture(Offset(180f, 250f), Offset(0f, 120f), 2.5f)

    /** The part of the sheet that lies in the middle of the room, counted from the middle of the sheet. */
    private fun ZoomState.middle() = with(geometry) { Offset(offset.x / fitted.x / scale, offset.y / fitted.y / scale) }

    private companion object {
        const val RATIO = 0.7f
    }
}
