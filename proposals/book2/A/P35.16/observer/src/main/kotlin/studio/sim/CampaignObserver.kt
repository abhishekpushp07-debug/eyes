package studio.sim

import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.MeterDef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.sim.SeasonCampaign.Pack
import java.util.BitSet

/** Index the verified compiler output once. Consume only individual completed VmRun traces. */
internal class CampaignObserver(
    compiled: List<Pair<String, EpisodeAst>>,
    meters: List<MeterDef>,
    campaign: List<Pack>,
    lowered: List<LoweredEpisode>,
) {
    val packs = verifiedPacks(compiled, meters, campaign)
    private val bound = lowered.map { it.pack }
    private val sites: List<List<Site>>

    init {
        require(bound.size == packs.size)
        val first = bound.first().header
        sites = lowered.mapIndexed { index, episode ->
            val header = episode.pack.header
            val tree = compiled[index].second
            require(header.title == first.title && header.season == first.season)
            require(header.episode == tree.number && header.date == tree.date)
            require(header.contentHash == packs[index].id) { "wrong compilation for episode ${tree.number}" }
            indexSites(tree, episode)
        }
    }

    fun hits(pack: EpisodePack, executed: BitSet): Set<String> = buildSet {
        val index = pack.header.episode - 1
        require(bound.getOrNull(index) === pack && executed.length() <= pack.ops.size)
        for ((pc, after, line) in sites[index]) {
            val first = executed.nextSetBit(pc + 1)
            val entered = first in (pc + 1) until after
            if (entered) {
                require(executed[pc] && first == pc + 1) { "orphan branch body at line $line" }
                add(line)
            } else if (executed[pc]) {
                require(first == after) { "incomplete branch trace at line $line" }
            }
        }
    }

    private data class Site(val pc: Int, val after: Int, val line: String)

    /** Lowering emits zero or more consecutive operations per item and none for a closing marker. */
    private fun indexSites(tree: EpisodeAst, episode: LoweredEpisode): List<Site> = buildList {
        val ops = episode.pack.ops
        val refs = episode.sources.refs
        require(refs.size == ops.size)
        var pc = 0
        for (item in tree.items) {
            when (item) {
                is Item.BranchOpen -> {
                    val jump = ops.getOrNull(pc) as? Op.JumpUnless
                    require(jump != null && jump.expr == item.expr && refs[pc] == item.ref)
                    require(jump.to in (pc + 1)..ops.lastIndex)
                    add(Site(pc, jump.to, item.ref.line.toString()))
                    pc++
                }
                is Item.BranchClose -> require(last().after == pc) { "jump misses closing boundary" }
                else -> while (refs.getOrNull(pc) == item.ref) {
                    require(ops[pc] !is Op.JumpUnless) { "unexpected conditional" }
                    pc++
                }
            }
        }
        require(pc == ops.size) { "unmatched compiler output" }
    }
}
