package studio.surfaces.paper

import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.paper.Cut

/** Two notes under a hand that pushes them, brings them closer and only then touches a letter. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HandGripTest {
    private val desk = HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").desk()
    private val table = HandTable(desk.question)
    private lateinit var view: View

    /** What lies between two fingers stays there while the page grows, and a push takes it along. There it is touched. */
    @Test
    fun onAPageMadeLargerTheLetterUnderTheFingerIsCutOut() =
        play {
            val (spot, at) = alone()
            hand {
                down(listOf(at - Offset(20f, 0f), at + Offset(20f, 0f)))
                move(listOf(at - Offset(70f, 0f), at + Offset(70f, 0f)))
                up()
            }
            advance(LONG)
            val way = Offset(0f, -40f)
            hand {
                down(listOf(at))
                move(listOf(at + way))
                up()
            }
            advance(LONG)
            assertNull("A push is no touch", table.strip.open)
            tap(at + way)
            assertEquals(Cut(spot.trait, false), table.strip.open)
            assertEquals(listOf(spot.box), table.holes(false))
        }

    /** The hand that moves a page lies on its letters. None of them comes along. */
    @Test
    fun aHandThatMovesAPageCutsNothingOut() =
        play {
            val (_, at) = alone()
            hand {
                down(listOf(at))
                move(listOf(at + Offset(0f, -50f)))
            }
            advance(LONG)
            assertNull("While the finger is still there", table.strip.open)
            hand { up() }
            advance(LONG)
            assertNull(table.strip.open)
        }

    /** A letter that finds no partner on the strip is back in its page, and the page is whole. */
    @Test
    fun aLetterThatGoesBackLeavesNoHole() =
        play(still = false) {
            val (_, at) = alone(trait = "tail")
            tap(at)
            advance(LONG)
            val before = drawn()
            tap(alone(LATER, "dot").second)
            // The slip that says why it does not stay lies over the foot of the page.
            val slip = nodes().single { "First the same one" in it.label }.boundsInRoot
            assertTrue("It leaves its page", before.changes(drawn()).any { it in window(LATER) && it !in slip })
            advance(LONG)
            assertEquals(0, before.changes(drawn()).count { it !in slip })
        }

    /** Whoever listens has to choose a letter before he has it. Its name alone does not tell how it is written here. */
    @Test
    fun aLetterSaysHowItIsWrittenBeforeItIsCutOut() =
        play {
            for ((name, second) in listOf(EARLIER to false, LATER to true)) {
                val offered = nodes().single { it.description == name }.config[SemanticsActions.CustomActions]
                val looks = table.loose(second).map { it.look.trimEnd('.') }
                assertEquals(looks.size, offered.size)
                for ((action, look) in offered.zip(looks)) assertTrue(action.label, look in action.label)
            }
        }

    private fun play(
        still: Boolean = true,
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen({
        view = LocalView.current
        StudioTheme(dark = false, reduceMotion = still) {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) { desk.handSurface(table) }
        }
    }, game)

    private val fingers by lazy { PaperHand(view) }

    private fun hand(does: PaperHand.() -> Unit) = fingers.does()

    private fun SpokenScreen.tap(point: Offset) {
        hand {
            down(listOf(point))
            up()
        }
        advance(48)
    }

    /** A letter well inside its window that a finger can mean alone, and its middle on the screen. */
    private fun SpokenScreen.alone(
        note: String = EARLIER,
        trait: String? = null,
    ): Pair<Spot, Offset> {
        val window = window(note)
        val page = HandNotes.picture(if (note == EARLIER) "note-a" else "note-c")
        val pose = SheetPose().apply { lie(window.size, page.width.toFloat() / page.height) }
        val spots = table.spots(note == LATER)
        val inside = window.deflate(EDGE)
        return spots.filter { trait == null || it.trait == trait }.firstNotNullOf { spot ->
            val at = pose.box(spot.box).center
            (spot to at + window.topLeft).takeIf { (_, seen) ->
                inside.contains(seen) && pose.nearest(at, spots, FINGER.toFloat(), null) === spot
            }
        }
    }

    private fun SpokenScreen.window(note: String): Rect = nodes().first { it.description == note }.boundsInRoot

    private companion object {
        const val EARLIER = "Note from March"
        const val LATER = "Note from May"
        const val LONG = 1_000L
        const val EDGE = 50f
    }
}
