package studio.app.walk

import org.junit.Test
import studio.kernel.TitleId
import studio.script.model.ir.Presentation
import studio.script.model.pack.PackReader
import studio.testkit.Fixtures
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Every way to answer that a title of this repository asks for has a hand, or a crew that owes it. */
internal class HandsTest {
    // Whoever brings the hand takes the line out; the test asks for it.
    private val owed = mapOf("case" to "S15")

    @Test fun `every tool that a title names has a hand or a crew that owes it`() {
        val tools = tools()
        assertTrue(tools.containsAll(listOf("clock", "compare", "search", "cross", "unlock")))
        assertEquals(owed.keys, tools.filterNot(::hasHand).toSet())
    }

    @Test fun `every way to answer without a tool has a hand`() {
        val ways = Presentation.entries.filterNot { it == Presentation.TOOL }.map { it.name.lowercase() }
        assertEquals(emptyList(), (ways + Ways.SEND + Ways.PAGE).filterNot(::hasHand))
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
        return folders
            .map { it.resolve("title.pack") }
            .filter { it.isFile }
            .flatMap { file ->
                val id = checkNotNull(TitleId.of(file.parentFile.name).getOrNull())
                checkNotNull(PackReader.readTitle(file.readBytes(), id).getOrNull())
                    .manifest.vocab.tools.values
            }.toSet()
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
