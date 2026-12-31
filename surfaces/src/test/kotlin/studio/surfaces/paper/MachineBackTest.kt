package studio.surfaces.paper

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon

/** Two typed pages on a small phone: what a finger finds below their edge, and what is still pointed out after Back. */
@Suppress("MagicNumber") // Ways of a finger in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MachineBackTest {
    private val door = PaperDoor()
    private lateinit var view: View

    /** He looked at one habit, went away and came back. It is still marked on both pages, with nothing kept. */
    @Test
    fun theHabitHeLookedAtIsStillPointedOutAfterBack() =
        play {
            val bare = drawn()
            nodes().single { it.clickable && it.description.startsWith("Left margin. On the first") }.activate()
            advance(LONG)
            val before = drawn()
            assertTrue("Nothing is pointed out", bare.changes(before).count(pages()::contains) > 100)
            door.close()
            nodes()
            door.open = true
            advance(LONG)
            assertEquals(0, before.changes(drawn()).size)
        }

    /** A page has less room than a sheet is long. Its last lines are as much a proof as the first ones. */
    @Test
    fun aFingerPushesAPageUpToItsLastLine() =
        play {
            val before = drawn()
            val place = page("Letter")
            PaperHand(view).run {
                down(listOf(place.center))
                move(listOf(place.center - Offset(0f, 400f)))
                up()
            }
            advance(LONG)
            val moved = before.changes(drawn())
            assertTrue("${moved.size} points", moved.count(place::contains) > 1_000)
            assertTrue("Only this page moves", moved.all(place.inflate(1f)::contains))
        }

    private fun play(game: SpokenScreen.() -> Unit) =
        spokenScreen({
            view = LocalView.current
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                Box(Modifier.wrapContentSize(Alignment.TopStart).size(360.dp, 568.dp)) {
                    door.Room { PaperSample.desk(PaperSample.machines).paperTool() }
                }
            }
        }, game)

    /** What can be seen of both pages. */
    private fun SpokenScreen.pages(): Rect {
        val (first, second) = listOf("Letter", "Statement").map { page(it) }
        return Rect(first.left, first.top, second.right, maxOf(first.bottom, second.bottom))
    }

    private fun SpokenScreen.page(title: String): Rect =
        nodes().single { it.description.startsWith("$title. 1") }.boundsInRoot

    private companion object {
        const val LONG = 600L
    }
}
