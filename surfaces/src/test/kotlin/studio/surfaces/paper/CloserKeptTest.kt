package studio.surfaces.paper

import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon

/** Two fingers bring a page closer. He goes back to the talk and comes again, and it is as close as he left it. */
@Suppress("MagicNumber") // Ways of two fingers in pixels.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CloserKeptTest {
    private lateinit var view: View

    @Test
    fun aNote() =
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            staysClose(notes.desk(), "Note from March")
        }

    @Test
    fun aTypedPage() = staysClose(PaperSample.desk(PaperSample.machines), "Letter. 1")

    @Test
    fun aPageBeforeTheLight() = staysClose(PaperSample.desk(PaperSample.lit), "Receipt")

    private fun staysClose(
        desk: PaperDesk,
        page: String,
    ) {
        val door = PaperDoor()
        spokenScreen({
            view = LocalView.current
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) { door.Room { desk.paperTool() } }
        }) {
            val window = nodes().first { it.description.startsWith(page) }.boundsInRoot
            val whole = picture()
            PaperHand(view).run {
                down(listOf(-20f, 20f).map { window.center + Offset(it, 0f) })
                move(listOf(-70f, 70f).map { window.center + Offset(it, 10f) })
                up()
            }
            advance(LONG)
            val close = picture()
            assertTrue("It was brought closer", whole.changes(close).count(window::contains) > 500)
            door.close()
            assertTrue("The table is gone", nodes().none { it.description.startsWith(page) })
            door.open = true
            advance(LONG)
            assertEquals("As close as before", 0, close.changes(picture()).count(window::contains))
        }
    }

    private companion object {
        const val LONG = 600L
    }
}
