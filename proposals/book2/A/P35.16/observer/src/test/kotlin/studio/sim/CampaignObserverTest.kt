package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.kernel.FlagExpr
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.sim.SeasonCampaign.Pack
import java.util.BitSet

class CampaignObserverTest {
    private fun ref(line: Int) = SourceRef("fixture", line)
    private val expr = checkNotNull(FlagExpr.parse("A").getOrNull())
    private val choice = Item.Choice("", listOf(
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "", "", listOf("A"), ref(2)),
    ), ref(1))
    private val items = listOf(
        choice,
        Item.BranchOpen(expr, "", ref(4)), Item.Event("", ref(5)), Item.BranchClose(ref(6)),
        Item.BranchOpen(expr, "", ref(7)), Item.Event("", ref(8)), Item.BranchClose(ref(9)),
        Item.BranchOpen(expr, "", ref(10)), Item.Note("", false, ref(11)), Item.BranchClose(ref(12)),
        Item.Event("", ref(13)),
    )
    private val trees = (1..6).map { "p$it" to EpisodeAst(it, "", StoryDate(2025, 1, it), "", items) }
    private val packs = trees.map { Pack(it.first, mapOf("4" to "A", "7" to "A", "10" to "A")) }
    internal val ops = listOf(
        Op.Ask(0), Op.JumpUnless(expr, 4), Op.Hold(1), Op.Hold(1),
        Op.JumpUnless(expr, 6), Op.Hold(1), Op.JumpUnless(expr, 7), Op.Hold(1),
    )
    private val refs = listOf(1, 4, 5, 5, 7, 8, 10, 13).map(::ref)
    private val lowered = trees.map { (id, ast) ->
        val header = PackHeader(TitleId("t"), SeasonId("s"), ast.number, "", ast.date, "", contentHash = id)
        LoweredEpisode(EpisodePack(header, ops), OpSourceMap(refs))
    }
    internal val pack = lowered.first().pack
    internal fun observer(
        first: EpisodePack = pack,
        sources: List<SourceRef> = refs,
    ) = CampaignObserver(
        trees, emptyList(), packs, listOf(LoweredEpisode(first, OpSourceMap(sources))) + lowered.drop(1),
    )

    private fun trace(vararg pcs: Int) = BitSet().apply { pcs.forEach { set(it) } }
    private fun rejects(block: () -> Unit) = assertThrows(IllegalArgumentException::class.java, block)

    @Test fun countsOnlyBodyEntryAndSeparatesIdenticalConditionsByLine() {
        val observer = observer()
        assertEquals(packs, observer.packs)
        assertEquals(setOf("4"), observer.hits(pack, trace(0, 1, 2, 3, 4, 6, 7)))
        assertEquals(setOf("7"), observer.hits(pack, trace(0, 1, 4, 5, 6, 7)))
        assertEquals(emptySet<String>(), observer.hits(pack, trace(0, 1, 4, 6, 7)))
        assertEquals(setOf("4", "7"), observer.hits(pack, trace(0, 1, 2, 3, 4, 5, 6, 7)))
    }

    @Test fun rejectsOmissionSharedByTreeAndCampaign() {
        val trimmed = trees.first().second.copy(items = items.take(4) + items.drop(7))
        val input = Pack("p1", packs.first().conditions - "7")
        rejects {
            val changed = listOf("p1" to trimmed) + trees.drop(1)
            CampaignObserver(changed, emptyList(), listOf(input) + packs.drop(1), lowered)
        }
    }

    @Test fun rejectsShortMapsAndWrongFileColumnOrBodyOrigin() {
        rejects { observer(sources = refs.dropLast(1)) }
        for ((pc, wrong) in listOf(1 to SourceRef("other", 4), 4 to ref(7).copy(column = 2), 2 to ref(8))) {
            rejects { observer(sources = refs.toMutableList().apply { set(pc, wrong) }) }
        }
    }

    @Test fun rejectsWrongTargetsAndConditions() {
        for (target in listOf(-1, 1, 2, 3, 5, 8)) {
            val changed = ops.toMutableList().apply { set(1, Op.JumpUnless(expr, target)) }
            rejects { observer(EpisodePack(pack.header, changed)) }
        }
        val opposite = checkNotNull(FlagExpr.parse("-A").getOrNull())
        rejects { observer(EpisodePack(pack.header, ops.toMutableList().apply { set(1, Op.JumpUnless(opposite, 4)) })) }
        rejects { observer(EpisodePack(pack.header, ops.toMutableList().apply { set(1, Op.Hold(1)) })) }
    }

    @Test fun rejectsMismatchedPackAndTrace() {
        rejects { observer(EpisodePack(pack.header.copy(contentHash = "p2"), ops)) }
        rejects { observer(EpisodePack(pack.header.copy(episode = 2), ops)) }
        rejects { observer(lowered.last().pack) }
        val observer = observer()
        rejects { observer.hits(EpisodePack(pack.header, ops), trace(0, 1, 4, 6, 7)) }
        for (bad in listOf(trace(0, 1), trace(0, 2, 3), trace(1, 3, 4), trace(1, 4, 6, 7, 8))) {
            rejects { observer.hits(pack, bad) }
        }
    }
}
