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
        return LoweredEpisode(
            EpisodePack(
                first.pack.header,
                ops,
                ops.filterIsInstance<Op.Ask>().map {
                    question
                },
            ),
            OpSourceMap(refs),
        )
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

    /** Where nobody comes nobody is asked, so the passage is named and not every option in it. */
    @Test
    fun aQuestionBehindAClosedPassageIsNamedOnce() {
        val side = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(FlagId("NOBODY_SETS_IT"), false))), 3)
        val ops = listOf(Op.Ask(0), side, Op.Ask(1), Op.Lock("End", true))
        assertEquals(
            listOf("s1.e1:30 is never entered"),
            unfinished(episode(ops, listOf(OptionDef("Left"), OptionDef("Right")))),
        )
    }

    /** One season gives one of two answers. The other is named by its line and as the writer counts, from one. */
    @Test
    fun anOptionIsNamedByItsPlace() {
        val one = episode(listOf(Op.Ask(0), Op.Lock("End", true)), listOf(OptionDef("Left"), OptionDef("Right")))
        val said =
            (1L..20L).map { seed ->
                Playtest(title, listOf(one), emptyList()).run(1, seed).unfinished(listOf(one)).single()
            }
        assertEquals(setOf(1, 2).map { "s1.e1:10, option $it is never given" }.toSet(), said.toSet())
    }

    @Test
    fun aSeasonThatStopsAndAnOptionThatNobodyCanGiveAreNamed() {
        val stuck = unfinished(episode(listOf(Op.Ask(0), Op.Lock("End", true)), emptyList()))
        assertContains(stuck, "s1.e1: 40 of 40 seasons got stuck")
        assertContains(stuck, "s1.e1:20 is never entered")
        val circle = listOf(Op.Ask(0), Op.Jump(1), Op.Lock("End", true))
        val faulted = unfinished(episode(circle, listOf(OptionDef("Left"), OptionDef("Right"))))
        assertContains(faulted, "s1.e1: 40 of 40 seasons got stuck", "a story that runs in a circle ends for nobody")
        val twice = LoweredEpisode(first.pack, first.sources)
        val played = Playtest(title, listOf(twice), emptyList()).run(1, 1).unfinished(listOf(twice))
        assertContains(played.joinToString("\n"), "is never given")
    }
}
