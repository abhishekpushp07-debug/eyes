package studio.sim

import org.junit.Test
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import java.util.BitSet
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class DeadContentTest {
    @Test
    fun exclusiveOptionsProveOneBlockDeadButAnUnseenSingleFlagIsRare() {
        val episode = fixture(Resolution.COMMIT)
        val visits = BitSet().apply { set(ZERO, episode.pack.ops.size) }
        visits.clear(DEAD)
        visits.clear(RARE)
        val result = DeadContent.scan(listOf(episode), listOf(visits), listOf(RUNS)).single()
        assertEquals(ONE, DeadContent.count(listOf(episode)))
        assertEquals(listOf(LineSpan(FILE, DEAD_LINE..DEAD_LINE)), result.dead)
        assertEquals(listOf(LineSpan(FILE, RARE_LINE..RARE_LINE)), result.rare)
        assertTrue(result.summary().any { "reached in 0 of $RUNS runs" in it })
        assertTrue(result.summary().any { "Weighted" in it })
    }

    @Test
    fun retryFlagsCanCoexistAndAVisitWinsOverAStaticInference() {
        assertEquals(ZERO, DeadContent.count(listOf(fixture(Resolution.RETRY))))
        val episode = fixture(Resolution.COMMIT)
        val all = BitSet().apply { set(ZERO, episode.pack.ops.size) }
        val result = DeadContent.scan(listOf(episode), listOf(all), listOf(RUNS)).single()
        assertEquals(ZERO, result.deadCount)
        assertEquals(ZERO, result.rareCount)
    }

    @Test
    fun competingOptionsStayExclusiveOnProofAttemptsButAnEarlierOptionalCanSupplyAFlag() {
        val proof = fixture(Resolution.RETRY, Presentation.PROOF)
        assertEquals(ONE, DeadContent.count(listOf(proof)))
        val original = proof.pack
        val optional = InteractionDef(Presentation.ACTION, null, Resolution.OPTIONAL, "", null, listOf(first()))
        val pause = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "", null, listOf(OptionDef("go")))
        val earlier = listOf(Op.Ask(ZERO), Op.Ask(ONE), Op.Lock("", true))
        val pack = EpisodePack(original.header, earlier, listOf(optional, pause))
        val episode = LoweredEpisode(pack, OpSourceMap(proof.sources.refs.take(earlier.size)))
        val next = original.header.copy(episode = original.header.episode.inc())
        val later = proof.copy(pack = EpisodePack(next, original.ops, original.interactions))
        assertEquals(ZERO, DeadContent.count(listOf(episode, later)))
        val reset = next.copy(season = SeasonId("another"))
        val fresh = proof.copy(pack = EpisodePack(reset, original.ops, original.interactions))
        assertEquals(ONE, DeadContent.count(listOf(episode, fresh)))
    }

    @Test
    fun aSharedLineWithOnePossibleInstructionIsRareUntilEitherInstructionRuns() {
        val episode = fixture(Resolution.COMMIT)
        val refs = episode.sources.refs.toMutableList()
        refs[DEAD] = refs[RARE]
        val shared = episode.copy(sources = OpSourceMap(refs))
        val visits = BitSet().apply { set(ZERO, refs.size) }
        visits.clear(DEAD)
        visits.clear(RARE)

        fun scan() = DeadContent.scan(listOf(shared), listOf(visits), listOf(RUNS)).single()
        assertEquals(ZERO, scan().deadCount)
        assertEquals(ONE, scan().rareCount)
        visits.set(RARE)
        assertEquals(ZERO, scan().rareCount)
    }

    @Test
    fun everyUnseenReferenceLineHasOneClassification() {
        val title = LocalSimulation.reference.title
        val campaign = Playtest(title, LocalPacks.season, emptyList()).run(RUNS, SEED)
        assertEquals(LocalPacks.season.size, campaign.content.size)
        for ((index, item) in campaign.content.withIndex()) {
            val episode = campaign.episodes[index]
            val missing = episode.coverage.unreachable.sumOf { it.lines.count() }
            assertEquals(RUNS, item.runs)
            assertEquals(missing, item.deadCount + item.rareCount)
            System.out.appendLine(
                "Episode ${index.inc()} · $RUNS runs · dead ${item.deadCount} · rare ${item.rareCount}",
            )
        }
    }

    private fun first() = OptionDef("A", result = ChoiceResult.WRONG, flags = listOf(FlagId("A")))

    private fun fixture(
        resolution: Resolution,
        presentation: Presentation = Presentation.REPLY,
    ): LoweredEpisode {
        val base = LocalPacks.mini.first().pack
        val second = OptionDef("B", flags = listOf(FlagId("B")))
        val question = InteractionDef(presentation, null, resolution, "", null, listOf(first(), second))
        val both = checkNotNull(FlagExpr.parse("A+B").getOrNull())
        val single = checkNotNull(FlagExpr.parse("B").getOrNull())
        val ops =
            listOf(
                Op.Ask(ZERO),
                Op.JumpUnless(both, DEAD.inc()),
                Op.Hold(ONE),
                Op.JumpUnless(single, RARE.inc()),
                Op.Hold(ONE),
                Op.Lock("", true),
            )
        val refs = ops.indices.map { SourceRef(FILE, it.inc()) }
        return LoweredEpisode(EpisodePack(base.header, ops, listOf(question)), OpSourceMap(refs))
    }

    private companion object {
        const val FILE = "fixture.story"
        const val ZERO = 0
        const val ONE = 1
        const val DEAD = 2
        const val DEAD_LINE = 3
        const val RARE = 4
        const val RARE_LINE = 5
        const val RUNS = 50
        const val SEED = 1L
    }
}
