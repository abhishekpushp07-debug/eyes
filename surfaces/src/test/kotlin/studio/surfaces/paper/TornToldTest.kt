package studio.surfaces.paper

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon

/** Where the light is between two halves, for whoever cannot see it. */
@Suppress("MagicNumber") // Synthetic pieces.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TornToldTest {
    /**
     * The button that lays the piece against the tear goes away with the touch, and with it the place where the reader stood.
     * How the piece lies now is said by itself, as the lamp and the envelope say what they show.
     */
    @Test
    fun howThePieceLiesIsToldWithoutBeingAskedFor() {
        val ends =
            mapOf(
                "Half from the bin" to "Light shows between them",
                "Half from the coat" to "The edges meet all along",
            )
        for ((name, end) in ends) {
            paperPage(PaperSample.torn, still = true, { }) {
                nodes().last { it.clickable && name in it.description }.activate()
                assertTrue("${live()}", live().none { "Light" in it || "edges" in it })
                pick("Lay it against the tear")
                advance(LONG)
                assertEquals("${live()}", 1, live().count { it.startsWith(end) })
                assertTrue("It lies under nothing: ${readAloud()}", readAloud().any { it.startsWith(end) })
            }
        }
    }

    /** Light that comes from how a piece lies tells nothing about the piece. So the words tell how it lies, whichever it is. */
    @Test
    fun ofAPieceThatLiesCrookedOrAsideOnlyThatIsTold() {
        val poses =
            mapOf(
                TornPose(0f, 0f, TILTED) to "It lies crooked at the tear",
                TornPose(0f, 0f, -TILTED) to "It lies crooked at the tear",
                TornPose(MOVED, 0f, 0f) to "It lies moved along the tear",
                TornPose(-MOVED, 0f, 0f) to "It lies moved along the tear",
            )
        for ((pose, told) in poses) {
            for (piece in listOf("far", "near")) assertEquals(listOf("$piece: $told"), lain(piece, pose))
        }
        assertTrue(lain("far", TornPose.CLOSED).single().startsWith("far: Light shows between them"))
        assertEquals(listOf("near: The edges meet all along"), lain("near", TornPose.CLOSED))
    }

    private fun lain(
        piece: String,
        pose: TornPose,
    ): List<String> {
        val told = mutableListOf<String>()
        val mine = checkNotNull(PaperSample.torn.held.torn)
        spokenScreen({
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                PaperSample.desk(PaperSample.torn).tornSurface(mine, TornOpening(piece, pose))
            }
        }) { told += live().filter(String::isNotEmpty).map { "$piece: $it" } }
        return told
    }

    private fun SpokenScreen.live(): List<String> =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
            .map { it.label + it.description }

    private companion object {
        const val LONG = 400L
        const val TILTED = 35f
        const val MOVED = 0.2f
    }
}
