package studio.surfaces.paper

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.script.model.story.PaperSize
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon

/** Size is what the player compares. The papers of one tray are drawn in one scale. */
@Suppress("MagicNumber") // Sizes of real paper.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperTrayTest {
    @Test
    fun aSmallerEnvelopeLooksSmaller() {
        val (small, long) = tray(PaperSample.folded)
        assertEquals("$small $long", 162f / 220, small.paper() / long.paper(), ROUNDED)
    }

    @Test
    fun aPieceWithAShorterTearLooksSmaller() {
        val torn = PaperSample.torn
        val (small, long) = tray(torn.with(torn.others.first().of(PaperSize(148, 105)), torn.others.last()))
        assertEquals("$small $long", 148f / 210, small.paper() / long.paper(), ROUNDED)
    }

    /** True to scale, the paper is a few points wide. The finger still gets its room. */
    @Test
    fun theSmallestPaperHasRoomForAFinger() {
        val folded = PaperSample.folded
        val sizes = tray(folded.with(folded.others.first().of(PaperSize(30, 20)), folded.others.last()))
        assertTrue("$sizes", sizes.all { it.width >= FINGER && it.height >= FINGER })
    }

    /** The tray's buttons from left to right. */
    private fun tray(question: Papers.Question): List<IntSize> {
        val sizes = mutableListOf<IntSize>()
        spokenScreen(
            {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    PaperSample.desk(question).paperTool()
                }
            },
        ) {
            val names = question.others.map { it.source.file.details.name }
            sizes += nodes().filter { it.clickable && it.description in names }.map { it.size }
        }
        return sizes.also { assertEquals(2, it.size) }
    }

    private fun IntSize.paper(): Float = (width - 2 * AROUND).toFloat()

    private fun Papers.Question.with(vararg others: Papers.Sheet) = Papers.Question(form, held, others.toList())

    private fun Papers.Sheet.of(size: PaperSize) = Papers.Sheet(file, source, size, torn = torn, envelope = envelope)

    private companion object {
        /** The tray's own edge around a paper, in points. */
        const val AROUND = 8
        const val FINGER = 48
        const val ROUNDED = 0.02f
    }
}
