package studio.engine.find

import studio.kernel.AssetId
import studio.script.model.story.Excerpt
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class PaperFindTest {
    private val lines =
        listOf(
            "The café opens at 6.30, the Café closes late.",
            "Signed for the north-gate by Anna",
            "Marsh. Nobody else signed.",
            "सुबह का समय",
        )
    private val paper = Finds.paper(lines)

    @Test
    fun aWordIsFoundInEveryWritingOfItAndMarkedWithoutItsSigns() {
        assertEquals(listOf("café", "Café"), marked("CAFE"))
        assertEquals(listOf("6.30"), marked("6:30"))
        assertEquals(listOf("north-gate"), marked("gate"))
        assertEquals(listOf("Signed", "signed"), marked("sign"))
        assertEquals(listOf("समय"), marked("समय"))
        assertEquals(emptyList(), marked("orth"))
    }

    @Test
    fun aNameThatRunsOverTheEndOfALineIsOnePlaceInTwoParts() {
        val place = assertNotNull(paper.find("anna marsh")).places.single()
        assertEquals(listOf(2, 3), place.spans.map { it.line })
        assertEquals(listOf("Anna", "Marsh"), place.spans.map(::text))
        assertTrue(assertNotNull(Finds.paper(lines, flows = false).find("anna marsh")).nowhere)
    }

    /** A reader who steps through them never stands on the same word twice. */
    @Test
    fun placesDoNotLieOverEachOther() {
        assertEquals(2, Finds.paper(listOf("no no no, no")).find("no no")?.count)
    }

    @Test
    fun noWordsAreNoSearchAndAWordThatStandsNowhereIsAnAnswer() {
        assertNull(paper.find("  … "))
        val none = assertNotNull(paper.find("insulin"))
        assertTrue(none.nowhere)
        assertEquals(0, none.count)
        assertNull(none.pages)
        assertTrue(assertNotNull(Finds.paper(emptyList()).find("a")).nowhere)
    }

    @Test
    fun theReaderGoesOnFromWhereHeStands() {
        val found = assertNotNull(paper.find("signed"))
        assertEquals(listOf(2, 3), found.places.map { it.line })
        assertEquals(listOf(0, 0, 1, 0), listOf(1, 2, 3, 4).map(found::from))
        assertEquals(0, assertNotNull(paper.find("insulin")).from(1))
    }

    @Test
    fun aPartOfAPaperSaysOnlyWhatIsKnown() {
        val part =
            Finds.paper(
                lines,
                excerpt = Excerpt(AssetId("book"), 340, mapOf("anna marsh" to 214, "insulin" to 0)),
            )
        val stated = assertNotNull(part.find("Anna Marsh"))
        assertEquals(listOf(1, 214, 340), listOf(stated.places.size, stated.count, stated.pages))
        assertTrue(assertNotNull(part.find("insulin")).nowhere)
        val unknown = assertNotNull(part.find("insul"))
        assertEquals(0, unknown.places.size)
        assertNull(unknown.count)
        assertFalse(unknown.nowhere)
    }

    @Test
    fun aVowelSignOrAnAccentAtTheEndBelongsToTheMark() {
        fun marked(
            text: String,
            words: String,
        ): String {
            val span =
                assertNotNull(Finds.paper(listOf(text)).find(words))
                    .places
                    .single()
                    .spans
                    .single()
            return text.substring(span.start, span.end)
        }
        assertEquals("घड़ी", marked("यह घड़ी है", "घड़ी"))
        assertEquals("cafe\u0301", marked("the cafe\u0301 opens", "cafe"))
    }

    @Test
    fun aVowelSignMakesAnotherWord() {
        val father = Finds.paper(listOf("उसके पिता घर पर हैं", "कमाल का दिन"))
        assertEquals(true, father.find("पति")?.nowhere, "a husband is not a father")
        assertEquals(true, father.find("कमला")?.nowhere, "the same signs in another place")
        for (typed in listOf("पिता", "पित", "पि", "हैँ")) assertEquals(1, father.find(typed)?.places?.size, typed)
        assertEquals(1, Finds.paper(listOf("काग़ज़")).find("कागज")?.count, "a dot below is often not typed")
        assertEquals(1, Finds.paper(listOf("क्\u200Dया")).find("क्या")?.count, "a joiner is not seen")
    }

    @Test
    fun aStatedNumberBelongsToOneWordOnly() {
        val stated = Finds.paper(listOf("घर"), excerpt = Excerpt(AssetId("book"), 90, mapOf("पिता" to 4, "पति" to 0)))
        assertEquals(listOf(4, 0, null), listOf("पिता", "पति", "पता").map { stated.find(it)?.count })
    }

    @Test
    fun aPlaceTheReaderSeesWinsOverAStatedZero() {
        val part = Finds.paper(listOf("The boat is in"), excerpt = Excerpt(AssetId("book"), 340, mapOf("boat" to 0)))
        assertFalse(assertNotNull(part.find("boat")).nowhere)
    }

    @Test
    fun twoThousandLinesAnswerWithinAFrame() {
        val long =
            Finds.paper(
                List(2_000) { "Row $it of the book, signed at 6.30 by the north gate, nothing to report" },
            )
        assertEquals(2_000, assertNotNull(long.find("north gate")).places.size)
        // The time of this thread alone: another build on the computer does not count (decision 45).
        val clock = ManagementFactory.getThreadMXBean()
        val times =
            List(200) {
                val start = clock.currentThreadCpuTime
                long.find(if (it % 2 == 0) "row 19" else "insulin")
                (clock.currentThreadCpuTime - start) / 1_000
            }.sorted()
        System.out.appendLine("P63.32 find in 2000 lines: median ${times[100]} us, slowest ${times.last()} us")
        assertTrue(times[100] < 4_000, "median ${times[100]} us")
    }

    private fun marked(text: String) = assertNotNull(paper.find(text)).places.flatMap { it.spans }.map(::text)

    private fun text(span: Finds.Span) = lines[span.line - 1].substring(span.start, span.end)
}
