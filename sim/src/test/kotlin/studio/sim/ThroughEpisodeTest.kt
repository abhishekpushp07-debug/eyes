package studio.sim

import studio.engine.world.World
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Seasons, seeds and lines of the made-up episode.
internal class ThroughEpisodeTest {
    private val title = LocalSimulation.mini.title
    private val first = LocalPacks.mini.first()
    private val player = World.start(title, first.pack).player

    /** Every instruction on its own line, ten apart. */
    private fun episode(
        ops: List<Op>,
        options: List<OptionDef>,
    ): LoweredEpisode {
        val question = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Which way?", null, options)
        val refs = ops.indices.map { SourceRef("e1.txt", it.inc() * 10) }
        return LoweredEpisode(EpisodePack(first.pack.header, ops, listOf(question)), OpSourceMap(refs))
    }

    private fun unfinished(
        episode: LoweredEpisode,
        closed: Set<String> = emptySet(),
    ): List<String> = Playtest(title, listOf(episode), emptyList()).run(40, 1).unfinished(listOf(episode), closed)

    @Test
    fun aFinishedTitleHasNothingToSayAndAnEpisodeInItCanBeTheEnd() {
        val studio = SimStudio(Fixtures.repoRoot())
        assertEquals(emptyList(), studio.through(SimRequest("mini", 200, 1, null)))
        assertEquals(emptyList(), studio.through(SimRequest("mini", 200, 1, 1)))
        assertEquals(null, studio.through(SimRequest("mini", 1, 1, 99)))
        for (typo in listOf("s1.e9:120", "s1.e1:x", "E1:30", "nonsense", "s1.e1:9999")) {
            val said = studio.through(SimRequest("mini", 200, 1, null), setOf(typo))
            assertEquals(listOf("$typo is said to be closed, and it is no line of an episode that was played"), said)
        }
    }

    @Test
    fun aPassageNobodyEntersIsNamedUnlessItWasClosedOnPurpose() {
        val side = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(FlagId("NOBODY_SETS_IT"), false))), 3)
        val ops = listOf(Op.Ask(0), side, Op.Say(player, Body.Text("Behind the door")), Op.Lock("End", true))
        val hidden = episode(ops, listOf(OptionDef("Left"), OptionDef("Right")))
        assertEquals(listOf("s1.e1:30 is never entered"), unfinished(hidden))
        assertEquals(emptyList(), unfinished(hidden, setOf("s1.e1:30")))
        assertEquals(
            listOf("s1.e1:20 is said to be closed, and somebody came there"),
            unfinished(hidden, setOf("s1.e1:30", "s1.e1:20")),
        )
    }

    @Test
    fun aSeasonThatStopsAndAnOptionThatNobodyCanGiveAreNamed() {
        val stuck = unfinished(episode(listOf(Op.Ask(0), Op.Lock("End", true)), emptyList()))
        assertContains(stuck, "s1.e1: 40 of 40 seasons got stuck")
        assertContains(stuck, "s1.e1:20 is never entered")
        val twice = LoweredEpisode(first.pack, first.sources)
        val played = Playtest(title, listOf(twice), emptyList()).run(1, 1).unfinished(listOf(twice))
        assertContains(played.joinToString("\n"), "is never given")
    }
}
