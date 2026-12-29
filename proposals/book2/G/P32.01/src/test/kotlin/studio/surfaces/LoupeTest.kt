package studio.surfaces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.tool.LoupeState

internal class LoupeTest {
    private val viewport = Size(320f, 480f)
    private val image = Rect(-40f, 20f, 360f, 420f)
    private val loupe = LoupeState(viewport, image, 2f, 40f, 8f)

    @Test fun dragLandsOnSourceCrossWithPanAndZoom() {
        loupe.press(Offset(50f, 100f))
        assertTrue(loupe.visible)
        loupe.drag(Offset(140f, 300f))
        assertEquals(Offset(140f, 252f), loupe.center)
        assertEquals(Offset(90f, 140f), loupe.focus)
        assertEquals(4f, loupe.lensScale)
        assertEquals(Offset(90f, 140f), loupe.lift())
        assertFalse(loupe.visible)
        assertEquals(Offset.Unspecified, loupe.lift())
    }

    @Test fun selectedPointUsesSourceFractionsEvenWhenPannedOffScreen() {
        loupe.press(Offset(60f, 220f))
        assertEquals(Offset(0.25f, 0.5f), loupe.normalized(loupe.lift()))
        assertEquals(Offset.Unspecified, loupe.normalized(loupe.lift()))
        assertEquals(Offset.Unspecified, loupe.normalized(Offset(201f, 40f)))
    }

    @Test fun tapAndHoldAgreeWithoutShowingLensOnTap() {
        val point = Offset(80f, 200f)
        val target = loupe.tap(point)
        assertFalse(loupe.visible)
        assertEquals(Offset(60f, 90f), target)
        loupe.press(point)
        assertEquals(Offset.Unspecified, loupe.tap(point))
        assertEquals(target, loupe.lift())
    }

    @Test fun topEdgeFlipsTheLensOnlyAndCornersStayOnScreen() {
        loupe.press(Offset(0f, 20f))
        assertEquals(Offset(40f, 68f), loupe.center)
        assertEquals(Offset(20f, 0f), loupe.focus)
        loupe.drag(Offset(320f, 88f))
        assertEquals(Offset(280f, 40f), loupe.center)
        assertEquals(Offset(180f, 34f), loupe.lift())
    }

    @Test fun sixtyDragsAtEachScaleKeepTheCrossVisibleAndAligned() {
        for (scale in listOf(1f, 2f)) {
            val state = LoupeState(viewport, Rect(Offset.Zero, viewport), scale, 30f, 4f)
            state.press(Offset.Zero)
            repeat(60) {
                val point = Offset(it * 5f, it * 8f)
                state.drag(point)
                assertEquals(point / scale, state.focus)
                assertEquals(2f * scale, state.lensScale)
                assertTrue(state.center.y in 30f..450f)
                assertTrue(state.center.x in 30f..290f)
                assertTrue((state.center - point).getDistance() >= 34f)
            }
            assertEquals(Offset(295f, 472f) / scale, state.lift())
        }
    }

    @Test fun smallViewportShrinksLensToKeepGapOnBothSidesOfFlip() {
        val size = Size(60f, 40f)
        val tiny = LoupeState(size, Rect(Offset.Zero, size), 1f, 40f, 2f)
        assertEquals(9f, tiny.radius)
        tiny.press(Offset(4f, 19f))
        assertEquals(Offset(9f, 30f), tiny.center)
        tiny.drag(Offset(4f, 20f))
        assertEquals(Offset(9f, 9f), tiny.center)
    }

    @Test fun marginPressIsIgnoredAndDraggingOutsideClampsToVisibleImage() {
        loupe.press(Offset(0f, 1f))
        assertFalse(loupe.visible)
        loupe.drag(Offset(20f, 30f))
        assertFalse(loupe.visible)
        assertEquals(Offset.Unspecified, loupe.tap(Offset(321f, 40f)))
        loupe.press(Offset(20f, 30f))
        loupe.drag(Offset(-20f, 450f))
        assertEquals(Offset(20f, 200f), loupe.lift())
    }

    @Test fun cancellationOrBadCoordinatesCannotPlaceAPhantomRing() {
        loupe.press(Offset.Unspecified)
        assertFalse(loupe.visible)
        loupe.press(Offset(60f, 120f))
        loupe.drag(Offset(Float.POSITIVE_INFINITY, 120f))
        loupe.drag(Offset.Unspecified)
        assertEquals(Offset(50f, 50f), loupe.focus)
        loupe.cancel()
        assertFalse(loupe.visible)
        assertEquals(Offset.Unspecified, loupe.lift())
    }

    @Test fun invalidOrWhollyOffscreenImageDoesNotStartAGesture() {
        for (scale in listOf(-1f, 0f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { LoupeState(viewport, image, scale, 10f, 3f) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            LoupeState(viewport, Rect(330f, 10f, 400f, 40f), 1f, 10f, 3f)
        }
        assertThrows(IllegalArgumentException::class.java) { LoupeState(viewport, image, 1f, 10f, 240f) }
    }
}
