package studio.surfaces.paper

import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.Target
import studio.script.model.story.PaperBox
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A page before the light in two hands. */
@Suppress("MagicNumber") // Places on a small screen. One point is one pixel here.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LayerHandsTest : MarkedPage() {
    private val red = Mark("red", Color.Red, PaperBox(0.35, 0.38, 0.15, 0.05))
    private val blue = Mark("blue", Color.Blue, PaperBox(0.5, 0.5, 0.15, 0.05))
    private val whole = Mark("whole", Color.Red, PaperBox(0.0, 0.0, 1.0, 1.0))

    @Test
    fun twoFingersBringThePageCloserAndNothingElse() {
        room = TALL
        val high = Mark("high", Color.Red, PaperBox(0.4, 0.2, 0.15, 0.05))
        play(high) {
            val far = seen(high)
            val before = picture()
            pinch(far.center)
            val near = seen(high)
            assertTrue(near.width > far.width * 2, "$far, $near")
            assertTrue((near.center - far.center).getDistance() < 6, "It stays between the fingers: $far, $near")
            val top = nodes().single { it.label == PROMPT }.boundsInRoot.bottom
            val lamp = nodes().single { SemanticsActions.SetProgress in it.config }.boundsInRoot.top
            val changed = before.changes(picture())
            assertTrue(changed.any { it.y < page.top - 20 }, "The page takes the room above it")
            assertEquals(emptyList(), changed.filter { it.y < top || it.y > lamp })
        }
    }

    /** Hands reach for what they have found, so one finger or both come down on it. */
    @Test
    fun aFingerOnAPlaceDoesNotStopThePinch() {
        for ((aside, near) in listOf(-NEAR to NEAR, 0f to 10f, NEAR to NEAR)) {
            play(red) {
                val far = seen(red)
                pinch(far.center + Offset(aside, 0f), from = near)
                assertTrue(seen(red).width > far.width * 2, "$aside: $far, ${seen(red)}")
                assertNull(chosen(), "Two fingers choose nothing")
            }
        }
    }

    /** Also on a small phone with large letters, and when the phone is turned with the page in the hand. */
    @Test
    fun aFingerFindsAPlaceWhereItIsSeen() {
        for (font in listOf(1f, 1.5f)) {
            room = SMALL
            play(red, blue, font = font) {
                finds("whole page")
                pinch(page.center)
                finds("closer")
                val before = seen(red)
                drag(Offset(30f, 40f))
                val way = seen(red).center - before.center
                assertTrue((way - Offset(30f, 40f)).getDistance() < SLOP, "One finger moves it: $way")
                finds("moved")
                room = LYING
                finds("turned")
            }
        }
    }

    @Test
    fun theChosenPlaceStaysChosenUntilItIsUsed() =
        play(red, blue) {
            tap(seen(red).center)
            val steps =
                listOf<Pair<String, () -> Unit>>(
                    "closer" to { pinch(page.center) },
                    "moved" to { drag(Offset(-40f, 30f)) },
                    "turned" to { room = LYING },
                    "back" to { pinch(page.center, FAR, NEAR) },
                )
            for ((name, step) in steps) {
                step()
                assertEquals("red", chosen(), name)
            }
            pick("Use this place")
            assertEquals(listOf<Target>(Target.Hotspot(PaperSample.lit.held.file, "red")), sent)
        }

    @Test
    fun ofTwoPlacesOverOneAnotherTheSmallerIsMeant() {
        val sheet = Mark("sheet", null, PaperBox(0.05, 0.05, 0.9, 0.9))
        for (marks in listOf(listOf(sheet, red), listOf(red, sheet))) {
            play(*marks.toTypedArray()) {
                for (step in listOf("whole page", "closer")) {
                    tap(seen(red).center)
                    assertEquals("red", chosen(), "$step, ${marks.map { it.id }}")
                    tap(seen(red).run { bottomRight + Offset(FINGER * 2f, FINGER * 2f) })
                    assertEquals("sheet", chosen(), "$step, ${marks.map { it.id }}")
                    pinch(page.center)
                }
            }
        }
    }

    @Test
    fun aPlaceIsAsLargeAsItIsSeenAndNeverTooSmallForAFinger() {
        val dot = Mark("dot", null, PaperBox(0.5, 0.45, 0.01, 0.01))
        val corner = Mark("corner", null, PaperBox(0.0, 0.0, 0.01, 0.01))
        play(red, dot, corner) {
            val finger = Size(48f, 48f)
            assertEquals(finger, place(corner).size)
            assertEquals(page.topLeft, place(corner).topLeft, "It does not reach over the edge")
            for (step in listOf("whole page", "closer", "as close as it gets")) {
                assertEquals(finger, place(dot).size, step)
                val (touched, seen) = place(red) to seen(red)
                assertTrue(abs(touched.width - maxOf(seen.width, 48f)) < 3, "$step: $touched, $seen")
                assertTrue(abs(touched.height - maxOf(seen.height, 48f)) < 3, "$step: $touched, $seen")
                pinch(seen.center)
            }
        }
    }

    @Test
    fun thePageIsNeverLostAndComesBack() =
        play(whole) {
            val window = seen(whole)
            pinch(window.center)
            for (way in listOf(Offset(0f, 300f), Offset(300f, 0f), Offset(0f, -300f), Offset(-300f, 0f))) {
                repeat(3) { drag(way, window.center - way / 2f) }
                val page = seen(whole)
                val covered = page.contains(window.topLeft + EDGE) && page.contains(window.bottomRight - EDGE)
                assertTrue(covered, "$way: $page, $window")
            }
            assertNull(chosen(), "Pushing the page is no choice")
            repeat(2) { pinch(window.center, FAR, NEAR) }
            assertEquals(window, seen(whole))
        }

    /** Whoever hears the page finds every place and what it says, also one that is pushed out of the window. */
    @Test
    fun theReaderHasTheSameWordsAndActionsOnALargerPage() =
        play(red, blue) {
            fun said() = nodes().map { it.description to it.label }
            val before = said()
            repeat(2) { pinch(page.topLeft + Offset(40f, 40f)) }
            assertTrue(place(blue).isEmpty, "Out of the window")
            assertEquals(before, said())
            nodes().single { it.clickable && it.description == blue.says }.activate()
            assertEquals("blue", chosen())
        }

    /** The rubbed-out line, brought closer. What its picture shows is told in words beside it. */
    @Test
    fun theRubbedOutLineIsBroughtCloser() {
        fun closer() =
            SheetPose().apply {
                lie(Size(336f, 420f), 0.8f)
                move(Offset(150f, 250f), Offset(6f, -30f), 1.8f)
            }
        val desk = PaperSample.desk(PaperSample.lit)
        spokenScreen({ english { desk.layerSurface(100, "line", closer()) } }) {
            val line = nodes().single { it.clickable && it.description == "Rubbed out: Take it back on Tuesday" }
            assertEquals(true, line.config.getOrNull(SemanticsProperties.Selected))
            assertTrue(nodes().any { it.label == "Take it back on Tuesday" })
        }
        Shot.capture("paper-layers-closer", ShotConfig.PhoneSmall) {
            StudioTheme(dark = false, reduceMotion = true) {
                english { desk.layerSurface(100, "line", closer()) }
            }
        }
    }

    private fun SpokenScreen.finds(step: String) {
        for (mark in listOf(red, blue)) {
            tap(seen(mark).center)
            assertEquals(mark.id, chosen(), step)
        }
    }
}
