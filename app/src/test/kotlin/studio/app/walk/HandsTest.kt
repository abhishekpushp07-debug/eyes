package studio.app.walk

import org.junit.Test
import studio.kernel.TitleId
import studio.script.model.ir.Presentation
import studio.script.model.pack.PackReader
import studio.testkit.Fixtures
import java.io.File
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Every way to answer that a title of this repository asks for has a hand, or a crew that owes it. */
internal class HandsTest {
    // Whoever brings the hand takes the line out; the test asks for it.
    private val owed = mapOf("bench" to "S08", "case" to "S15", "place" to "S13")

    @Test fun `every tool that a title names has a hand or a crew that owes it`() {
        val tools = tools()
        assertTrue(tools.containsAll(listOf("clock", "compare", "search", "cross", "unlock")))
        assertEquals(owed.keys, tools.filterNot(::hasHand).toSet())
    }

    @Test fun `every way to answer without a tool has a hand`() {
        val ways = Presentation.entries.map { it.way } + listOf(Ways.SEND, Ways.PAGE, Ways.WAIT, Ways.CLAIM)
        assertEquals(emptyList(), ways.filterNot(::hasHand))
    }

    @Test fun `a tool without a hand is named and two hands for one tool are one too many`() {
        val lost = assertFailsWith<Lost> { Hands.standard.of("sextant") }
        assertContains(lost.message.orEmpty(), "sextant")
        val twice = assertFailsWith<IllegalArgumentException> { Hands(listOf(Idle("card"), Idle("card"))) }
        assertContains(twice.message.orEmpty(), "card")
    }

    private fun hasHand(way: String) = runCatching { Hands.standard.of(way) }.isSuccess

    private fun tools(): Set<String> {
        val folders =
            Fixtures
                .repoRoot()
                .resolve("build/titles")
                .toFile()
                .listFiles()
                .orEmpty()
        return folders.filter { it.resolve("title.pack").isFile }.flatMap(::tools).toSet()
    }

    private fun tools(folder: File): Collection<String> {
        val id = checkNotNull(TitleId.of(folder.name).getOrNull())
        val pack = PackReader.readTitle(folder.resolve("title.pack").readBytes(), id)
        return checkNotNull(pack.getOrNull())
            .manifest.vocab.tools.values
    }

    private class Idle(
        way: String,
    ) : Hand {
        override val answers = setOf(way)

        override fun play(
            glass: Glass,
            asked: Asked,
        ) = Unit
    }
}
