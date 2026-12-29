package studio.script.cli.round

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.panel.PanelDay
import studio.panel.PanelLanguage
import studio.panel.round.Round
import studio.panel.round.RoundDays
import studio.panel.round.RoundPeople
import studio.panel.round.RoundStory
import studio.script.cli.CONTENT_ERROR
import studio.script.cli.SUCCESS
import studio.script.cli.USAGE
import studio.script.cli.runCli
import studio.sim.EpisodeThrough
import studio.sim.OpenAnswer
import studio.sim.OpenPlaces
import studio.sim.SimulationFailures
import studio.sim.StuckSeason
import studio.sim.ThroughEpisode
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Seasons, seeds and lines of a made-up report.
internal class ThroughReportTest {
    @get:Rule val temporary = TemporaryFolder()

    private val repository = Fixtures.repoRoot()
    private val out: Path by lazy { temporary.newFolder("round").toPath() }

    private fun sim(
        vararg options: String,
        root: Path = repository,
    ): Pair<Int, List<String>> {
        val sink = ByteArrayOutputStream()
        val code = PrintStream(sink).use { runCli(arrayOf("sim", "mini", *options), root, it) }
        return code to sink.toString().trim().lines()
    }

    @Test
    fun thePageOfTheFixtureAndTheFileThatTheRoundCheckBelieves() {
        val (code, page) = sim("--through", "1", "--seed", "7", "--out", "$out")
        val expected =
            listOf(
                "mini through s1.e1: 10000 seasons, seed 7",
                "s1.e1: 10000 in, 10000 out",
                "Nothing stands in the way",
            )
        assertEquals(SUCCESS to expected, code to page)
        val file = out.resolve(RobotsReport.FILE).readText()
        assertEquals(listOf("robots"), robots(file, through = 1).map { it.part.says })
        assertEquals(RoundAnswer.Ran(RoundPart.ROBOTS, emptyList()), robots(file, through = 1).single())
        val other = robots(file, through = 2).single() as RoundAnswer.NotRun
        assertTrue(other.why.startsWith("through.json is of another build"), other.why)
    }

    private fun robots(
        file: String,
        through: Int,
    ): List<RoundAnswer> {
        val today = PanelDay(1)
        val story = RoundStory("mini", 1, through, emptyList())
        val round = Round(1, null, story, RoundDays(today, today), RoundPeople(1, listOf(PanelLanguage.ENGLISH), 1, 1))
        val title = RoundTitle.of(repository.resolve("titles/_fixtures/mini"), story)
        return RoundCheck(round, RoundThings(file), today).answers { title }.filter { it.part == RoundPart.ROBOTS }
    }

    @Test
    fun aFewSeasonsProveNothingAndAClosedPlaceIsNamedAndDoesNotCount() {
        val (code, page) = sim("--through", "2", "--runs", "50", "--closed", "s1.e1:9999")
        assertEquals(CONTENT_ERROR, code)
        assertEquals("s1.e1 to s1.e2: 50 in, 50 out", page[1])
        assertEquals("Closed on purpose: s1.e1:9999", page[2])
        assertEquals("the studio · only 50 seasons were played, and a round wants 10000", page[3])
        assertEquals(
            "the writer · s1.e1:9999 is said to be closed, and it is no line of an episode that was played",
            page[4],
        )
        assertEquals("In the way: 2", page.last())
        assertTrue(Files.isRegularFile(repository.resolve("build/reports/sim/mini/through.json")))
    }

    @Test
    fun aCorrectionThatNobodyCompiledWasNotPlayed() {
        val root = temporary.newFolder("root").toPath()
        val script = "titles/_fixtures/mini"
        repository.resolve(script).toFile().copyRecursively(root.resolve(script).toFile())
        repository.resolve("build/titles/mini").toFile().copyRecursively(root.resolve("build/titles/mini").toFile())
        assertEquals(SUCCESS, sim("--through", "2", root = root).first)
        val line = root.resolve("$script/seasons/s1/e2.story")
        val changed = line.readText().replaceFirst("Nell: ", "Nell: Well, ")
        line.writeText(changed)
        val said = "The script was changed since it was compiled. Compile it and let them play again"
        assertEquals(CONTENT_ERROR to listOf(said), sim("--through", "2", "--out", "$out", root = root))
        assertFalse(Files.exists(out.resolve(RobotsReport.FILE)), "there is no report of it")
    }

    @Test
    fun onlyWholeQuestionsAreAnswered() {
        for (wrong in listOf(
            listOf("--through", "2", "--episode", "1"),
            listOf("--through", "0"),
            listOf("--through", "two"),
            listOf("--through"),
            listOf("--through", "2", "--through", "1"),
            listOf("--closed", "s1.e1:30"),
            listOf("--out", "$out"),
        )) {
            assertEquals(USAGE, sim(*wrong.toTypedArray()).first, "$wrong")
        }
        val nothing = "Nothing to play: no such title or episode, or it was changed and not compiled since"
        assertEquals(CONTENT_ERROR to listOf(nothing), sim("--through", "3"))
        val nowhere = "There is no folder for the report"
        assertEquals(CONTENT_ERROR to listOf(nowhere), sim("--through", "2", "--out", "$out/none"))
    }

    @Test
    fun everythingFoundIsToldWithWhoClearsItOnFortyLinesAtMost() {
        val stuck = listOf(StuckSeason(5, 12, "there is nothing left to do"), StuckSeason(6, null, "the engine gave up"))
        val rows = List(30) { EpisodeThrough("s2.e${it + 1}", 10_000, stuck.take(it % 3), listOf(9), listOf(OpenAnswer(4, 2))) }
        val open = OpenPlaces(List(50) { "s2.e1:$it is never entered" }, SimulationFailures(invariants = 1, rules = 3))
        val closed = List(60) { "s2.e1:${it + 100}" }.toSet()
        val report = ThroughReport(ThroughEpisode("mini", 10_000, 60, rows, open), "abc", closed)
        val page = report.page()
        assertEquals(40, page.size)
        assertEquals("s2.e1: 10000 in, 10000 out, lines nobody came to: 1, answers nobody gave: 1", page[1])
        assertEquals("and 17 more, all of them in through.json", page[14])
        assertEquals("In the way: 72", page.last())
        assertEquals(
            listOf(
                "s2.e2: 1 of 10000 seasons got stuck. The first on line 12 with seed 5: there is nothing left to do",
                "rules of the title broken: 3",
                "rules of the engine broken: 1",
                "s2.e1:0 is never entered",
            ),
            listOf(0, 20, 21, 22).map { report.findings[it].says },
        )
        assertEquals(List(22) { Clears.US } + List(50) { Clears.WRITER }, report.findings.map { it.clears })

        val file = Json.parseToJsonElement(report.json()).jsonObject
        val read = RobotsReport.read(report.json())
        assertEquals(RobotsReport("mini", 30, "abc", report.findings), read, "the number of the episode in its season")
        val third = file.getValue("episodes").jsonArray[2]
        val expected =
            """{"episode":"s2.e3","in":10000,"out":9998,"stuck":[{"seed":5,"line":12,"why":"there is nothing left to do"},
                {"seed":6,"line":null,"why":"the engine gave up"}],"unseen":[9],"unanswered":["4/2"]}"""
        assertEquals(Json.parseToJsonElement(expected), third)
        assertEquals(60, file.getValue("closed").jsonArray.size)
    }
}
