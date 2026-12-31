package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.world.World
import studio.kernel.EpisodeId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a round reads in the report of the robots. Each of these was broken in the code, and no other test noticed it. */
@Suppress("MagicNumber") // Lines and seasons of made-up evenings.
internal class ThroughSeasonsTest {
    @get:Rule
    val folder: TemporaryFolder = TemporaryFolder()

    private val title = LocalSimulation.mini.title
    private val evenings = LocalPacks.mini
    private val player = World.start(title, evenings.first().pack).player
    private val nobody = FlagExpr(listOf(FlagExpr.Term(FlagId("NOBODY_SETS_IT"), false)))
    private val say = Op.Say(player, Body.Text("Behind the door"))
    private val end = Op.Lock("End", true)
    private val both = listOf(OptionDef("Left"), OptionDef("Right"))

    /** Open it with the first thing. The second one is in nobody's hand. */
    private val never =
        listOf(
            OptionDef("Open", targets = listOf(Target.Pick(0))),
            OptionDef("Show it", targets = listOf(Target.Pin(PinId("nowhere")))),
        )

    private fun evening(
        ops: List<Op>,
        options: List<OptionDef> = both,
        number: Int = 1,
        lines: List<Int> = ops.indices.map { it.inc() * 10 },
        files: (Int) -> String = { "e$number.txt" },
    ): LoweredEpisode {
        val asks =
            when (options) {
                never -> InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "?", null, options)
                else -> InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "?", null, options)
            }
        return LoweredEpisode(
            EpisodePack(evenings[number.dec()].pack.header, ops, ops.filterIsInstance<Op.Ask>().map { asks }),
            OpSourceMap(lines.mapIndexed { pc, line -> SourceRef(files(pc), line) }),
        )
    }

    private fun play(
        vararg evenings: LoweredEpisode,
        closed: Set<String> = emptySet(),
    ) = RobotRound(title, evenings.toList()).play(SimRequest("mini", 40, 1, null), closed)

    /** A whole conversation that nobody opens is more than its first line. */
    @Test
    fun aPassageOfSeveralLinesIsNamedLineByLine() {
        val ops = listOf(Op.Ask(0), Op.JumpUnless(nobody, 5), say, say, say, end)
        val through = play(evening(ops, lines = listOf(4, 5, 6, 7, 9, 10)), closed = setOf("s1.e1:6"))
        assertEquals(listOf(6, 7, 9), through.episodes.single().unseen)
        assertEquals(listOf("s1.e1:7 is never entered", "s1.e1:9 is never entered"), through.unfinished)
    }

    /** The same line of two evenings, and each evening with a fault of its own. */
    @Test
    fun whatIsWrongInOneEveningStandsInItsRowAndIsClosedOnlyThere() {
        val shut = listOf(Op.Ask(0), Op.JumpUnless(nobody, 3), say, end)
        val open = listOf(say, say, Op.Ask(0), end)
        val one = play(evening(shut), evening(open, never, 2)).episodes
        assertEquals(listOf(listOf(30), emptyList()), one.map { it.unseen })
        assertEquals(
            listOf(emptyList(), listOf(OpenAnswer(30, 2))),
            one.map {
                it.unanswered
            },
            "asked where nobody came before",
        )
        val two = play(evening(shut), evening(shut, number = 2), closed = setOf("s1.e1:30"))
        assertEquals(listOf("s1.e2:30 is never entered"), two.unfinished)
    }

    /** Whoever has to mend it looks for another thing each time. */
    @Test
    fun aSeasonThatStoodStillSaysWhy() {
        val locked = listOf(evening(listOf(Op.Ask(0), end), emptyList()))
        val result = Playtest(title, locked, emptyList()).run(1, 1)

        fun why(stop: Stop): String {
            val failures = result.report.failures.map { it.copy(stop = stop) }
            val report = result.report.copy(failures = failures)
            return result
                .copy(report = report)
                .through(locked)
                .single()
                .stuck
                .single()
                .why
        }
        val said = listOf(Stop.SOFT_LOCK, Stop.BUDGET, Stop.FAULTED).map(::why)
        assertEquals(listOf("there is nothing left to do", "it never comes to an end", "the engine gave up"), said)
    }

    /** The list of closed places is one for the whole title. What comes in another season is not a mistake in it. */
    @Test
    fun aClosedPlaceOfALaterSeasonWaitsForItsTurn() {
        val first = title.manifest.seasons.single()
        val again = EpisodeRef(EpisodeId("s2-1"), 1, "s2e1.txt")
        val seasons = listOf(first, SeasonDef(SeasonId("s2"), "Two", listOf(again)))
        val old = title.manifest
        val longer =
            title.copy(
                manifest = TitleManifest(old.id, old.name, old.version, old.engineApi, seasons = seasons),
            )
        val closed = setOf("s2.e1:30", "s2.e2:30", "s1.e1:30")
        val round =
            RobotRound(longer, listOf(evening(listOf(Op.Ask(0), say, end)), evening(listOf(say, end), number = 2)))
        assertEquals(
            listOf(
                "s2.e2:30 is said to be closed, and it is no line of an episode that was played",
                "s1.e1:30 is said to be closed, and somebody came there",
            ),
            round.play(SimRequest("mini", 40, 1, null), closed).unfinished,
        )
        val shut = evening(listOf(Op.Ask(0), Op.JumpUnless(nobody, 3), say, end))
        val header = shut.pack.header.copy(season = SeasonId("s2"))
        val second = shut.copy(pack = EpisodePack(header, shut.pack.ops, shut.pack.interactions))
        val both = RobotRound(longer, listOf(evening(listOf(Op.Ask(0), say, end)), second))
        val said = both.play(SimRequest("mini", 40, 1, null)).unfinished
        assertEquals(listOf("s2.e1:30 is never entered"), said, "each season by its own name")
    }

    /** The report names one seed for all seasons, and each stuck season one of its own. Whoever types them sees the same. */
    @Test
    fun whoeverStoodStillIsExactlyWhoStandsStillAlone() {
        val ways = List(5) { OptionDef("$it", flags = listOf(FlagId("LOST")).filter { _ -> it == 0 }) }
        val lost = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(FlagId("LOST"), false))), 3)
        val source = evening(listOf(Op.Ask(0), lost, Op.Ask(1), end), ways)
        val wrong = OptionDef("No", result = ChoiceResult.WRONG)
        val trap = InteractionDef(Presentation.REPLY, null, Resolution.RETRY, "?", null, listOf(wrong))
        val pack = EpisodePack(source.pack.header, source.pack.ops, listOf(source.pack.interactions.first(), trap))
        val evenings = listOf(source.copy(pack = pack))
        val playtest = Playtest(title, evenings, emptyList())
        val through = RobotRound(title, evenings, playtest).play(SimRequest("mini", 1_000, 60, null))
        assertEquals(60L to 1_000, through.seed to through.seasons)
        val seeds = List(1_000) { Rng(through.seed).fork("$it").state }
        val alone = seeds.filter { playtest.replay(it).single().stop == Stop.SOFT_LOCK }
        assertEquals(
            alone,
            through.episodes
                .single()
                .stuck
                .map { it.seed },
        )
        val both = evenings + evening(listOf(say, end), number = 2)
        val again = Playtest(title, both, emptyList()).again(alone.first(), both, null, folder.newFile().toPath())
        assertEquals(listOf("s1.e1"), again.evenings, "he never came to the second")
        assertEquals(alone.first() to 30, again.stuck?.seed to again.stuck?.line)
    }

    /** On several phones it may matter which one he takes up first. A title in which one order comes to no end says so. */
    @Test
    fun aTitleOnSeveralPhonesThatDependsOnTheirOrderIsCounted() {
        val file = copied("three").resolve("build/titles/three/s1/e02.pack")
        val pack = assertNotNull(PackCodec.V1.decode(Files.readAllBytes(file)).getOrNull())
        val request = SimRequest("three", 3, 1, null)
        assertEquals(SimulationFailures(), assertNotNull(SimStudio(folder.root.toPath()).seasons(request)).open.broken)
        val none =
            pack.interactions.map {
                val options =
                    it.options.map { one ->
                        OptionDef(one.label, one.say, ChoiceResult.WRONG, targets = one.targets)
                    }
                InteractionDef(it.present, it.tool, Resolution.RETRY, it.prompt, it.anchor, options, it.closesAt)
            }
        val changed =
            with(pack) { EpisodePack(header, ops, none, pages, pins, places, assets, direction, infoPages, tables) }
        Files.write(file, PackCodec.V1.encode(changed))
        val studio = SimStudio(folder.root.toPath())
        assertEquals(1, assertNotNull(studio.seasons(request)).open.broken.rules)
        assertEquals(
            1,
            assertNotNull(studio.round(request))
                .seasons.open.broken.rules,
        )
    }

    @Test
    fun aRuleOfTheEngineThatBrokeIsCounted() {
        val broken = play(evening(listOf(say))).open.broken
        assertTrue(broken.invariants > 0, "$broken")
    }

    /** What a book lays into the evening may ask as well. Its line there is no line of the script. */
    @Test
    fun anAnswerInABookIsNamedByTheLineItIsOpenedFor() {
        val ops = listOf(say, Op.Ask(0), say, end)
        val laid =
            evening(ops, never, lines = listOf(10, 5, 30, 40)) {
                if (it ==
                    1
                ) {
                    "book/suspects.toml"
                } else {
                    "e1.txt"
                }
            }
        assertEquals(listOf("s1.e1:30, option 2 is never given"), play(laid).unfinished)
    }

    @Test
    fun aScriptThatWasChangedAndNotCompiledIsNotPlayedShorter() {
        val studio = SimStudio(copied())
        val request = SimRequest("mini", 3, 1, 2)
        assertEquals(2, assertNotNull(studio.seasons(request)).through)
        val script = folder.root.toPath().resolve("titles/_fixtures/mini/seasons/s1/e2.story")
        val text = Files.readString(script)
        Files.writeString(script, text.replace("* You are typing…\n", "* You are typing…\n00:07 Nell: Wait.\n"))
        assertNull(studio.seasons(request))
        assertNotNull(studio.seasons(request.copy(episode = 1)), "the first evening is as it was")
    }

    /** Both kinds of rules a title can have, each broken alone. */
    @Test
    fun theRulesOfTheTitleAreCountedInItsSeasons() {
        val rules = copied().resolve("titles/_fixtures/mini/rules.toml")
        for (text in listOf(ENDINGS, SEASON)) {
            Files.writeString(rules, text)
            val seasons = assertNotNull(SimStudio(folder.root.toPath()).seasons(SimRequest("mini", 40, 1, null)))
            assertTrue(seasons.open.broken.rules > 0, text)
            assertEquals(emptyList(), seasons.unfinished)
        }
    }

    private fun copied(title: String = "mini"): Path {
        val root = folder.root.toPath()
        for (relative in listOf("titles/_fixtures/$title", "build/titles/$title")) {
            val source = Fixtures.repoRoot().resolve(relative)
            assertTrue(source.toFile().copyRecursively(root.resolve(relative).toFile()))
        }
        return root
    }

    private companion object {
        const val ENDINGS =
            "[[simulation.rules]]\ntype = \"exactly-one-of\"\nepisode = 1\nflags = [\"KEPT\", \"NOBODY\"]\n"
        const val SEASON = "[[simulation.season]]\ntype = \"pin-by\"\nepisode = 2\npin = \"P99\"\n"
    }
}
