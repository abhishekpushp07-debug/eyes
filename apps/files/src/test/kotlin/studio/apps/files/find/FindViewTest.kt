package studio.apps.files.find

import studio.engine.find.Finds
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.story.Excerpt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class FindViewTest {
    private val lines = listOf("The gate was shut.", "Nobody came.", "The gate again, the gate.")
    private val part = Excerpt(AssetId("book"), 340, mapOf("gate" to 214, "boat" to 0, "ferry" to 7))
    private val words = Words.of("en")

    @Test
    fun aWholePaperCountsForItself() {
        assertEquals(listOf("1 of 3", null), said("gate"))
        assertEquals(listOf("“Boat” appears nowhere", null), said("Boat"))
    }

    @Test
    fun aPartNeverSaysMoreThanIsKnown() {
        assertEquals(listOf("1 of 3", "All 340 pages: 214"), said("gate", part))
        assertEquals(listOf("“boat” appears nowhere in all 340 pages", null), said("boat", part))
        assertEquals(listOf("Not on these pages", "All 340 pages: 7"), said("ferry", part))
        assertEquals(listOf("Not on these pages", "Only some of 340 pages are here"), said("train", part))
        assertEquals(listOf("1 of 1", "Only some of 340 pages are here"), said("nobody", part))
    }

    @Test
    fun theArrowsGoRoundAndATouchFindsTheNearestPlace() {
        val view = view("gate")
        assertEquals(listOf(1, 2, 0), generateSequence(view.step(1)) { it.step(1) }.take(3).map { it.at }.toList())
        assertEquals(2, view.step(-1).at)
        assertEquals(0, view("boat").step(1).at)
        assertEquals(listOf(0, 0, 1), listOf(0f, .4f, 1f).map { view.nearest(it, lines.size) })
        assertNull(view("boat").nearest(0f, lines.size))
    }

    private fun said(
        text: String,
        excerpt: Excerpt? = null,
    ): List<String?> = view(text, excerpt).let { listOf(words.standing(it), words.beyond(it)) }

    private fun view(
        text: String,
        excerpt: Excerpt? = null,
    ) = FindView(text, assertNotNull(Finds.paper(lines, excerpt = excerpt).find(text)), 0)
}
