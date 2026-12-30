package studio.script.compiler

import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertEquals

/** The feed shows a picture between 4:3 and 2:1 and cuts the rest away. What the writer marked there would be missed. */
@Suppress("MagicNumber")
internal class FeedCropTest {
    /** What the writer is told of a picture of this [aspect] with one marked place. */
    private fun told(
        aspect: String,
        coords: String,
        shape: String = "rect",
        script: String = "$PAGE\n$PHOTO",
        rows: String = "",
    ): List<String> {
        val thread = if (PAGE in script) "page" else "bruno"
        val region = "[[art.regions]]\nid = \"clock\"\nshape = \"$shape\"\ncoords = [$coords]\n"
        val art = "[[art]]\nat = 'message($thread, \"[photo]\")'\nassets = [\"door\"]\naspect = \"$aspect\"\n$region"
        val title = FeedTitle(Evening(script, art + rows))
        assertEquals(emptyList(), title.faults, "Nothing stops the build")
        return title.season.problems
            .filter { it.severity == Severity.WARNING && "'clock'" in it.message }
            .map { "${it.ref?.file?.substringAfterLast('/')}:${it.ref?.line} ${it.message}" }
    }

    @Test
    fun aMarkedPlaceInTheMiddleIsSeenInTheFeed() {
        assertEquals(emptyList(), told("3:4", "0.1, 0.3, 0.8, 0.4"))
        assertEquals(emptyList(), told("3:1", "0.2, 0, 0.6, 1"))
        assertEquals(emptyList(), told("4:3", "0, 0, 1, 1"), "The whole picture stands in the feed")
        assertEquals(emptyList(), told("2:1", "0, 0, 1, 1"))
    }

    @Test
    fun aMarkedPlaceThatTheFeedCutsIsToldToTheWriter() {
        val says =
            "e1.bind.toml:1 The feed shows only the middle of this picture, and 'clock' is not whole in it. " +
                "Move it to the middle, or give the picture a shape that stands there whole. " +
                "If the player shall open the post for it, write '# MEANT: why' above the post"
        assertEquals(listOf(says), told("3:4", "0.1, 0.2, 0.8, 0.4"), "Its upper edge is gone")
        assertEquals(listOf(says), told("3:4", "0.1, 0.4, 0.8, 0.4"), "Its lower edge is gone")
        assertEquals(listOf(says), told("3:1", "0, 0.4, 0.1, 0.1"))
        assertEquals(listOf(says), told("3:1", "0.9, 0.4, 0.1, 0.1"))
        assertEquals(listOf(says), told("1:1", "0.5, 0.2, 0.1", shape = "circle"))
        assertEquals(1, told("3:4", "0.1, 0.2, 0.8, 0.4", rows = post("post")).size)
    }

    @Test
    fun theWholePictureIsAllowedWhereTheWriterMeansIt() {
        val meant = "$PAGE\n# MEANT: he has to open the post\n$PHOTO"
        assertEquals(emptyList(), told("3:4", "0.1, 0, 0.8, 0.1", script = meant))
    }

    /** A story stands upright and higher than a post, and there is no larger one behind it. */
    @Test
    fun aStoryCutsOnlyWhatIsVeryWide() {
        val story = post("story") + "minutes = 90\n"
        assertEquals(emptyList(), told("3:4", "0.1, 0, 0.8, 0.1", rows = story))
        val says =
            "e1.bind.toml:1 A story shows only the middle of this picture, and 'clock' is not whole in it. " +
                "Move it to the middle, or give the picture a shape that stands there whole"
        assertEquals(listOf(says), told("2:1", "0, 0.4, 0.1, 0.1", rows = story))
    }

    @Test
    fun aPictureInAChatIsNeverCut() {
        assertEquals(emptyList(), told("3:1", "0, 0.4, 0.1, 0.1", script = "@ Bruno\n$PHOTO"))
    }

    private fun post(block: String) = "[[$block]]\nid = \"gate\"\nat = 'message(page, \"[photo]\")'\n"

    private companion object {
        const val PAGE = "@ Noticeboard · Ines"
        const val PHOTO = "22:05 Bruno: [photo]"
    }
}
