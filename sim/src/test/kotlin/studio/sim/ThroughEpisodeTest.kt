package studio.sim

import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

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

    /** An envelope stands in the book of the case, and its line there is no line of this script. */
    @Test
    fun whatABookLaysIntoTheEveningHasNoLineOfItsOwn() {
        val side = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(FlagId("NOBODY_SETS_IT"), false))), 4)
        val say = Op.Say(player, Body.Text("Behind the door"))
        val script = episode(listOf(Op.Ask(0), side, say, say, Op.Lock("End", true)), listOf(OptionDef("On")))
        val refs = script.sources.refs.mapIndexed { pc, ref -> if (pc == 2) SourceRef("book/case.toml", 5) else ref }
        val laid = script.copy(sources = OpSourceMap(refs))
        assertEquals(listOf("s1.e1:40 is never entered"), unfinished(laid))
        val typo = "s1.e1:5 is said to be closed, and it is no line of an episode that was played"
        assertEquals(listOf(typo), unfinished(laid, setOf("s1.e1:5", "s1.e1:40")))
        assertEquals(listOf(null, 10, 40, 40, null), listOf(-1, 0, 2, 3, 5).map(laid::line))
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

    @Test
    fun tenThousandSeasonsThroughTheSecondEpisodeAndNothingOfTheThird() {
        val start = TimeSource.Monotonic.markNow()
        val through = assertNotNull(SimStudio(Fixtures.repoRoot()).seasons(SimRequest("p75", 10_000, 60, 2)))
        System.out.appendLine("10,000 seasons through episode 2 in ${start.elapsedNow().inWholeMilliseconds} ms")
        assertEquals(Triple("p75", 2, 10_000), Triple(through.title, through.through, through.seasons))
        assertEquals(
            listOf("s1.e1", "s1.e2").map { EpisodeThrough(it, 10_000, emptyList(), emptyList(), emptyList()) },
            through.episodes,
        )
        assertEquals(OpenPlaces(emptyList(), SimulationFailures()), through.open)
        assertNull(SimStudio(Fixtures.repoRoot()).seasons(SimRequest("p75", 1, 60, 0)))
    }

    @Test
    fun whatNobodyEntersAndWhatNobodyGivesStandsInTheRowOfItsEpisode() {
        val hidden = OptionDef("Show it", targets = listOf(Target.Pin(PinId("nowhere"))))
        val door = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(FlagId("NOBODY_SETS_IT"), false))), 3)
        val ops = listOf(Op.Ask(0), door, Op.Ask(1), Op.Lock("End", true))
        val told = episode(ops, listOf(OptionDef("Told once")))
        val tool = OptionDef("Open", targets = listOf(Target.Pick(0)))
        val doors = InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "?", null, listOf(tool, hidden))
        val source = told.copy(pack = EpisodePack(told.pack.header, ops, listOf(doors) + told.pack.interactions))
        val row = Playtest(title, listOf(source), emptyList()).run(40, 1).through(listOf(source)).single()
        assertEquals(40 to 40, row.entered to row.ended)
        assertEquals(listOf(30), row.unseen)
        assertEquals(listOf(OpenAnswer(10, 2)), row.unanswered, "nobody was asked the question on line 30")
    }

    @Test
    fun aSeasonThatStoodStillPlaysAgainFromItsSeedAlone() {
        val ways = List(5) { OptionDef("$it") }
        val wrong = OptionDef("No", result = ChoiceResult.WRONG)
        val source = episode(listOf(Op.Ask(0), Op.Ask(1), Op.Lock("End", true)), ways).withQuestion(wrong)
        val playtest = Playtest(title, listOf(source), emptyList())

        fun played(seed: Long) =
            RobotRound(title, listOf(source), playtest).play(SimRequest("mini", 200, seed, 1)).episodes.single()
        val row = played(60)
        assertEquals(200 to 0, row.entered to row.ended)
        assertEquals(setOf(20 to "there is nothing left to do"), row.stuck.map { it.line to it.why }.toSet())
        assertEquals(200, row.stuck.distinctBy { it.seed }.size)
        val failures = playtest.run(200, 60, threads = 5, PolicyMix.alone()).report.failures
        for ((season, failure) in row.stuck.zip(failures)) {
            assertEquals(failure.journals, playtest.replay(season.seed).map { it.journal })
        }
        assertEquals(5, failures.distinctBy { it.journals }.size, "they did not all go the same way")
        assertEquals(row, played(60), "the same seed, the same report")
        assertNotEquals(row, played(61))
    }

    /** One of five ways leads there. A robot that looks at what the others did would go another one when it plays alone. */
    @Test
    fun whoeverStoodStillStandsStillAgainWhenHePlaysAlone() {
        val ways = List(5) { OptionDef("$it", flags = listOf(FlagId("LOST")).filter { _ -> it == 0 }) }
        val lost = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(FlagId("LOST"), false))), 3)
        val wrong = OptionDef("No", result = ChoiceResult.WRONG)
        val source = episode(listOf(Op.Ask(0), lost, Op.Ask(1), Op.Lock("End", true)), ways).withQuestion(wrong)
        val playtest = Playtest(title, listOf(source), emptyList())
        val row = RobotRound(title, listOf(source), playtest).play(SimRequest("mini", 200, 60, 1)).episodes.single()
        assertTrue(row.stuck.size in 1..199, "${row.stuck.size}")
        val again = row.stuck.map { playtest.replay(it.seed).single().stop }
        assertEquals(listOf(Stop.SOFT_LOCK), again.distinct(), "${again.groupingBy { it }.eachCount()}")
    }

    @Test
    fun everythingThatIsNotFinishedStandsInOneReport() {
        val film = OptionDef("This", targets = listOf(Target.Hotspot(AssetId("call"), "lid")))
        val wrong = OptionDef("No", result = ChoiceResult.WRONG)
        val asked = episode(listOf(Op.Ask(0), Op.Ask(1), Op.Lock("End", true)), listOf(film)).withQuestion(wrong)
        val films = FilmTable(listOf(FilmDef(AssetId("call"), FilmSize(100, 25, 960, 540), stills)))
        val pictures = mapOf(FilmTable.TABLE.run { name to encode(films) })
        val source = asked.copy(pack = asked.pack.withTables(emptyMap(), pictures))
        val rule = EndingRule.ExactlyOneOf(1, setOf(FlagId("ENDED")))
        val round = RobotRound(title, listOf(source), Playtest(title, listOf(source), listOf(rule)))
        val through = round.play(SimRequest("mini", 40, 60, 1), setOf("s1.e2:10", "s1.e1:11"), torn = 2)
        assertEquals(
            listOf(
                "s1.e1:11 is said to be closed, and it is no line of an episode that was played",
                "s1.e1:30 is never entered",
            ),
            through.open.story.dropLast(1),
        )
        assertContains(through.open.story.last(), "s1.e1:10 asks about film call, and in 40 of 40 seasons")
        assertEquals(listOf("s1.e1: 40 of 40 seasons got stuck") + through.open.story, through.unfinished)
        assertEquals(
            SimulationFailures(rules = 42),
            through.open.broken,
            "no season ended as the rule says, and two torn",
        )
    }

    @Test
    fun whoeverStoodStillStandsInTheRowOfHisEpisodeAndNeverComesToTheNext() {
        val trap = FlagExpr(listOf(FlagExpr.Term(FlagId("TRAP"), false)))
        val ops = listOf(Op.Ask(0), Op.JumpUnless(trap, 3), Op.Ask(1), Op.Lock("End", true))
        val ways = listOf(OptionDef("In", flags = listOf(FlagId("TRAP"))), OptionDef("Round it"))
        val evening = episode(ops, ways).withQuestion(OptionDef("No", result = ChoiceResult.WRONG))
        val second = LocalPacks.mini[1].pack.header
        val both = listOf(evening, evening.copy(pack = EpisodePack(second, ops, evening.pack.interactions)))
        val through = RobotRound(title, both).play(SimRequest("mini", 40, 60, null))
        val (one, two) = through.episodes
        assertEquals(40, one.entered)
        assertEquals(one.ended, two.entered)
        assertTrue(one.stuck.size in 1..39 && two.stuck.size in 1 until two.entered, "$through")
        assertEquals(emptySet(), one.stuck.map { it.seed }.intersect(two.stuck.map { it.seed }.toSet()))
        assertEquals(
            listOf("s1.e1: ${one.stuck.size} of 40", "s1.e2: ${two.stuck.size} of ${one.ended}"),
            through.unfinished.map { it.substringBefore(" seasons got stuck") },
        )
    }

    private val stills = FilmStills(AssetId("call-poster"), FilmStrip(AssetId("call-strip"), 2, 2))

    /** The last question of the episode in place of the one that [episode] wrote for it. */
    private fun LoweredEpisode.withQuestion(vararg options: OptionDef): LoweredEpisode {
        val question = InteractionDef(Presentation.REPLY, null, Resolution.RETRY, "And now?", null, options.toList())
        return copy(pack = EpisodePack(pack.header, pack.ops, pack.interactions.dropLast(1) + question))
    }
}
