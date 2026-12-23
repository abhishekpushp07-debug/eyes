package studio.script.compiler

import studio.script.compiler.ast.Item
import studio.script.compiler.lower.Lowering
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class LedgerPagesTest {
    @Test
    fun buildsFiveRepeatablePagesWithAllAnswers() {
        val source = AstFixture.load().source
        val season = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val pages =
            season.episodes.flatMap { episode ->
                val first = assertNotNull(Lowering.lower(source, season, episode).getOrNull()).pack.pages
                val second = assertNotNull(Lowering.lower(source, season, episode).getOrNull()).pack.pages
                assertEquals(first, second)
                if (episode.number == NO_PAGE) assertTrue(first.isEmpty())
                val original = assertNotNull(episode.ast).items.filterIsInstance<Item.LedgerLine>()
                val rebuilt = first.flatMap { it.lines }.map { parts -> parts.joinToString("", transform = ::write) }
                assertEquals(original.map { it.text }, rebuilt)
                first
            }
        assertEquals(PAGES, pages.size)
        assertEquals(LINES, pages.sumOf { it.lines.size })
        for (page in pages) {
            assertTrue(page.bank.containsAll(page.answers()))
            assertTrue("nahi pata" in page.bank)
            assertEquals(page.bank.distinct(), page.bank)
        }
        assertTrue(pages.any { page -> page.bank.any { it !in page.answers() && it != "nahi pata" } })
    }

    private fun PageDef.answers() = lines.flatten().filterIsInstance<PagePart.Blank>().map { it.answer }

    private fun write(part: PagePart): String =
        when (part) {
            is PagePart.Text -> part.text
            is PagePart.Blank -> "[" + part.answer + "]"
        }

    private companion object {
        const val NO_PAGE = 2
        const val PAGES = 5
        const val LINES = 14
    }
}
