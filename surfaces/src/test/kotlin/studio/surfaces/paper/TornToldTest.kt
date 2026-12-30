package studio.surfaces.paper

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label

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

    private fun SpokenScreen.live(): List<String> =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
            .map { it.label + it.description }

    private companion object {
        const val LONG = 400L
    }
}
