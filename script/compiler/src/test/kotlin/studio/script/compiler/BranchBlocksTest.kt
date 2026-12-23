package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.BranchBlocks
import studio.script.compiler.resolve.FlagRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class BranchBlocksTest {
    @Test
    fun allSeasonExpressionsFollowTheirFirstAssignment() {
        val input = AstFixture.load()
        val registry = FlagRegistry.build(input.episodes, input.source.manifest.meters)
        val branches =
            input.episodes.flatMap { episode ->
                val table = BranchBlocks.build(episode, registry)
                assertTrue(table.problems.isEmpty(), table.problems.toString())
                for (block in table.blocks) {
                    val start = assertIs<Item.BranchOpen>(episode.items[block.firstItem.dec()])
                    assertEquals(start.expr, block.expr)
                    assertIs<Item.BranchClose>(episode.items[block.lastItem.inc()])
                }
                table.blocks
            }
        assertEquals(BLOCKS, branches.size)
        assertEquals(EXPRESSIONS, branches.map { it.expr }.distinct().size)
    }

    @Test
    fun flagFirstSetTenLinesLaterIsAFutureReference() {
        val script = HEADER + "% IF LATER | Case\n% END\n" + "\n".repeat(PADDING) + "? Set\n- [ok] Later => {LATER}"
        val episode = assertNotNull(AstFixture.parse(script).getOrNull())
        val registry = FlagRegistry.build(listOf(episode), emptyList())
        assertTrue(registry.problems.isEmpty())
        val issue = BranchBlocks.build(episode, registry).problems.single()
        assertEquals(ProblemCode.SEMANTIC_BRANCH_FUTURE_FLAG, issue.code)
        val assignment =
            registry.flags.values
                .single()
                .single()
        assertEquals(GAP, assignment.ref.line - assertNotNull(issue.ref).line)
    }

    @Test
    fun anOptionCannotBeMovedAcrossABlockBoundary() {
        val script = HEADER + "% IF WIN | Case\n? Choose\n- [ok] Yes\n% END"
        val episode = assertNotNull(AstFixture.parse(script).getOrNull())
        val end = episode.items.last().ref
        val items =
            episode.items.map { item ->
                if (item is Item.Choice) item.copy(options = item.options.map { it.copy(ref = end) }) else item
            }
        val registry = FlagRegistry.build(listOf(episode), emptyList())
        val issue = BranchBlocks.build(episode.copy(items = items), registry).problems.single()
        assertEquals(ProblemCode.SEMANTIC_BRANCH_SPLIT_CHOICE, issue.code)
        assertEquals(end, issue.ref)
    }

    private companion object {
        const val BLOCKS = 89
        const val EXPRESSIONS = 60
        const val GAP = 10
        const val PADDING = 7
        const val HEADER = "= EP 1 | One | 1 Jan 2028 | Test\n"
    }
}
