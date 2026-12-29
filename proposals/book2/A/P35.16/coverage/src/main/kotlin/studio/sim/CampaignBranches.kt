package studio.sim

import studio.kernel.FlagExpr
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.BranchBlocks
import studio.script.compiler.resolve.FlagRegistry
import studio.script.model.MeterDef
import studio.sim.SeasonCampaign.Pack

/** The compiler supplies ordered (pack identity, parsed episode) pairs independently of campaign input. */
internal fun verifiedPacks(
    compiled: List<Pair<String, EpisodeAst>>,
    meters: List<MeterDef>,
    campaign: List<Pack>,
): List<Pack> {
    require(compiled.size == 6 && campaign.size == 6)
    val episodes = compiled.map { it.second }
    require(episodes.withIndex().all { (i, episode) -> episode.number == i + 1 })
    require(compiled.map { it.first }.toSet().size == 6)
    val flags = FlagRegistry.build(episodes, meters)
    require(flags.problems.isEmpty()) { "invalid season flags" }

    val plan = compiled.mapIndexed { i, (id, episode) ->
        val input = campaign[i]
        require(id.isNotBlank() && id == input.id) { "wrong pack in episode ${i + 1}" }
        val result = BranchBlocks.build(episode, flags)
        require(result.problems.isEmpty()) { "invalid branches in episode ${i + 1}" }
        val items = episode.items
        val blocks = result.blocks
        require(items.count { it is Item.BranchOpen } == blocks.size)
        require(items.count { it is Item.BranchClose } == blocks.size)
        val conditions = buildMap {
            for (block in blocks) {
                val line = items[block.firstItem - 1].ref.line
                val condition = block.expr.toString()
                require(FlagExpr.parse(condition).getOrNull() == block.expr) { "invalid condition at line $line" }
                require(line > 0 && put(line.toString(), condition) == null) { "invalid branch line $line" }
            }
        }
        require(conditions == input.conditions.toMap()) { "branch inventory mismatch in episode ${i + 1}" }
        Pack(id, conditions)
    }
    require(plan.any { it.conditions.isNotEmpty() })
    return java.util.List.copyOf(plan)
}
