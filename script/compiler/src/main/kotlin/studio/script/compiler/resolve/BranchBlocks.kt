package studio.script.compiler.resolve

import studio.kernel.FlagExpr
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item

/** Inclusive indices in the episode item list, excluding the two delimiters. */
public data class BranchBlock(
    val expr: FlagExpr,
    val firstItem: Int,
    val lastItem: Int,
)

public data class BranchBlocks(
    val blocks: List<BranchBlock>,
    val problems: List<Problem>,
) {
    public companion object {
        /** EpisodeParser has already rejected nested and unpaired delimiters. */
        public fun build(
            episode: EpisodeAst,
            flags: FlagRegistry,
        ): BranchBlocks {
            val blocks = mutableListOf<BranchBlock>()
            val problems = mutableListOf<Problem>()
            val markers = mutableListOf<Int>()
            var open: IndexedValue<Item.BranchOpen>? = null
            for ((index, item) in episode.items.withIndex()) {
                if (item is Item.BranchOpen) {
                    open = IndexedValue(index, item)
                    markers.add(item.ref.line)
                    problems.addAll(futureFlags(item, episode.number, flags))
                }
                if (item is Item.BranchClose && open != null) {
                    blocks.add(BranchBlock(open.value.expr, open.index.inc(), index.dec()))
                    markers.add(item.ref.line)
                    open = null
                }
            }
            for (choice in episode.items.filterIsInstance<Item.Choice>()) {
                problems.addAll(splitChoices(choice, markers))
            }
            return BranchBlocks(blocks.toList(), problems.toList())
        }
    }
}

private fun futureFlags(
    item: Item.BranchOpen,
    episode: Int,
    registry: FlagRegistry,
): List<Problem> =
    buildList {
        for (flag in item.expr.flags) {
            val first = registry.flags[flag]?.firstOrNull() ?: continue
            if (first.episode == episode && first.ref.line >= item.ref.line) {
                add(
                    Problem(
                        ProblemCode.SEMANTIC_BRANCH_FUTURE_FLAG,
                        Severity.ERROR,
                        "Move this branch after the first assignment of $flag on line ${first.ref.line}.",
                        item.ref,
                    ),
                )
            }
        }
    }

private fun splitChoices(
    choice: Item.Choice,
    markers: List<Int>,
): List<Problem> =
    buildList {
        // Matching insertion points put the prompt and option between the same consecutive delimiters.
        val region = markers.binarySearch(choice.ref.line)
        for (option in choice.options) {
            if (markers.binarySearch(option.ref.line) != region) {
                add(
                    Problem(
                        ProblemCode.SEMANTIC_BRANCH_SPLIT_CHOICE,
                        Severity.ERROR,
                        "Keep the option and its prompt on the same side of the branch boundary.",
                        option.ref,
                    ),
                )
            }
        }
    }
