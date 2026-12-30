package studio.script.cli.round

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.panel.PanelBook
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
import studio.sim.CarriedOver
import studio.sim.Decision
import studio.sim.EpisodeThrough
import studio.sim.Fate
import studio.sim.OpenAnswer
import studio.sim.OpenPlaces
import studio.sim.Pause
import studio.sim.PutDown
import studio.sim.Reader
import studio.sim.RoundSeasons
import studio.sim.SimRequest
import studio.sim.SimStudio
import studio.sim.SimulationFailures
import studio.sim.StuckSeason
import studio.sim.ThroughEpisode
import studio.sim.WentApart
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Seasons, seeds and lines of a made-up report.
internal class ThroughReportTest {
    @get:Rule val temporary = TemporaryFolder()

    /** A repository of its own, so that a test may change and compile the title in it. */
    private val root: Path by lazy { temporary.newFolder("root").toPath() }
    private val folder: Path by lazy { temporary.newFolder("round").toPath() }
    private val report: Path get() = folder.resolve(RobotsReport.FILE)

    /** The practice title with a file for everything it shows in its first episode. */
    private val practice by lazy {
        PracticeRound(root.resolve("titles/mini")).apply {
            for (name in listOf("return-gate", "return-slip")) picture("box-back", name, "img/e1", standIn = false)
        }
    }

    private fun studioc(vararg words: String): Pair<Int, List<String>> {
        val bytes = ByteArrayOutputStream()
        val code = runCli(arrayOf(*words), root, PrintStream(bytes, true, Charsets.UTF_8))
        return code to bytes.toString(Charsets.UTF_8).trim().lines()
    }

    private fun compile() = assertEquals(SUCCESS, studioc("compile", "${practice.title.fileName}").first)

    private fun play(vararg options: String) = studioc("sim", "mini", *options, "--out", "$folder")

    private fun round(through: Int) {
        val today = PanelDay(LocalDate.now().toEpochDay().toInt())
        val people = RoundPeople(1, listOf(PanelLanguage.ENGLISH), 1, 1)
        val round = Round(1, null, RoundStory("mini", 1, through, emptyList()), RoundDays(today, today), people)
        folder.resolve(Round.FILE).writeText(round.text())
        val book = PanelBook().invite("Quartz", "", PanelLanguage.ENGLISH, today) { ByteArray(it) }
        folder.resolve("panel-book.json").writeText(assertNotNull(book).text())
    }

    private fun check() = studioc("round", "check", "$folder", "${practice.title}")

    /** What the check of the round says about the robots, and nothing when this point is clear. */
    private fun robots(): List<String> = check().second.filter { it.startsWith("robots") }

    @Test
    fun aWholeTitleIsPlayedAndThenTheRoundIsClearUntilOneWordIsChanged() {
        compile()
        round(through = 1)
        val before = robots().single()
        assertTrue(before.startsWith("robots · the studio · not run: there is no through.json here. "), before)
        val told = before.substringAfter("`studioc ").substringBefore("`").replace("<round folder>", "$folder")
        val (code, page) = studioc(*told.split(' ').toTypedArray())
        val expected =
            listOf(
                "mini through s1.e1: 10000 seasons, seed 1",
                "s1.e1: 10000 in, 10000 out",
                "Choices: 3, not remembered later in this round: 3",
                "s1.e1:8 is remembered only after this round, first at s1.e2:8",
                "s1.e1:18 is never asked for again",
                "s1.e1:58 is remembered only after this round, first at s1.e2:8",
                "Nothing stands in the way",
            )
        assertEquals(SUCCESS to expected, code to page - page[2])
        val down = "10000 played again, and the phone put down 1[0-9]{4} times: wait .*question .*proof .*page.*"
        assertTrue(Regex(down).matches(page[2]), page[2])
        val (clear, said) = check()
        assertEquals(SUCCESS, clear, "$said")
        assertTrue(said.last().startsWith("Nothing stands in the way"), "$said")

        round(through = 2)
        assertTrue("another build: the robots stopped after episode 1. `" in robots().single(), "$said")
        round(through = 1)
        practice.change("seasons/s1/e1.story", "23:50 Nell: ", "23:50 Nell: Well, ")
        assertTrue("the title was changed after the robots had played it. `" in robots().single())
        val nobody = "The script was changed since it was compiled. Compile it and let them play again"
        val old = report.readText()
        assertEquals(CONTENT_ERROR to listOf(nobody), play("--through", "1"))
        assertEquals(old, report.readText(), "there is no report of what nobody compiled")
        compile()
        assertEquals(CONTENT_ERROR, play("--through", "1", "--runs", "50").first)
        assertEquals(listOf("robots · the studio · only 50 seasons were played, and a round wants 10000"), robots())
    }

    /** The clock wants a thing in the hand that only one road gives, and two flags of one question never come together. */
    @Test
    fun aTitleWithAStuckSeasonAndAClosedPassageIsRefusedWithWhoClearsIt() {
        val script = "seasons/s1/e2.story"
        val clicks = "+ P04 | Eight clicks | A machine is feeding pages into the slot.\n"
        practice.change(script, clicks, "% IF KEPT | He has the slip\n$clicks% END\n")
        practice.change(script, "* You are typing…\n", "% IF KEPT+LEFT | Both\n00:07 Nell: Oh.\n% END\n* You are typing…\n")
        practice.title.resolve("seasons/s1/e2.bind.toml").writeText(
            """
            [[choice]]
            at = "CROSS"
            present = "tool"
            tool = "clock"
            [[choice.option]]
            at = "Eight clicks"
            targets = ["pin(P04)"]
            [[choice.option]]
            at = "A bell"
            targets = ["pin(P02)"]
            """.trimIndent(),
        )
        compile()
        round(through = 2)
        val (code, page) = play("--through", "2", "--runs", "200", "--closed", "s1.e1:9999")
        assertEquals(CONTENT_ERROR, code)
        assertTrue("Closed on purpose: s1.e1:9999" in page, "$page")
        assertEquals("In the way: 4", page.last())
        val said = robots().map { it.removePrefix("robots · ") }
        assertEquals("the studio · only 200 seasons were played, and a round wants 10000", said[0])
        val stuck = "the studio · s1\\.e2: [0-9]+ of 200 seasons got stuck\\. The first on line 23 with seed -?[0-9]+: there is nothing left to do"
        assertTrue(Regex(stuck).matches(said[1]), said[1])
        assertEquals(
            listOf(
                "the writer · s1.e1:9999 is said to be closed, and it is no line of an episode that was played",
                "the writer · s1.e2:37 is never entered",
            ),
            said.drop(2),
        )
        assertEquals(said, page.dropLast(1).takeLast(4), "the page and the check say the same")
        assertFalse(said.any { "Oh." in it }, "no line of the story stands in it")
        play("--through", "2", "--runs", "200", "--closed", "s1.e2:37")
        assertEquals(2, robots().size, "a place that was shut on purpose does not count")
    }

    @Test
    fun onlyWholeQuestionsAreAnswered() {
        compile()
        for (wrong in listOf(
            listOf("--through", "2", "--episode", "1"),
            listOf("--through", "0"),
            listOf("--through", "two"),
            listOf("--through"),
            listOf("--through", "2", "--through", "1"),
            listOf("--closed", "s1.e1:30"),
            listOf("--out", "$folder"),
        )) {
            assertEquals(USAGE, studioc("sim", "mini", *wrong.toTypedArray()).first, "$wrong")
        }
        assertEquals(CONTENT_ERROR to listOf(NOTHING), play("--through", "3"))
        assertEquals(CONTENT_ERROR to listOf(NOTHING), studioc("sim", "nobody", "--through", "1"))
        val nowhere = "There is no folder for the report"
        assertEquals(CONTENT_ERROR to listOf(nowhere), studioc("sim", "mini", "--through", "2", "--out", "$folder/none"))
        assertEquals(CONTENT_ERROR, studioc("sim", "mini", "--through", "2", "--runs", "3").first)
        assertTrue(Files.isRegularFile(root.resolve("build/reports/sim/mini/through.json")), "it has a place of its own")
    }

    @Test
    fun whatIsNotCompiledOrIsCompiledMeanwhileIsNotCalledPlayed() {
        compile()
        val studio = SimStudio(root)
        val robots =
            RobotSeasons(root, studio) { request, closed ->
                studio.round(request, closed).also {
                    practice.change("seasons/s1/e1.story", "23:50 Nell: ", "23:50 Nell: Well, ")
                    compile()
                }
            }
        val said = mutableListOf<String>()
        val call = RobotsCall(SimRequest("mini", 3, 1, 1), out = "$folder")
        assertEquals(CONTENT_ERROR, robots.run(call, said::add))
        assertEquals(listOf("The title was compiled again while they played. Let them play it"), said)
        assertFalse(Files.exists(report))
        practice.change("seasons/s1/e2.story", "* You are typing…\n", "* You are typing…\n00:07 Nell: Wait.\n")
        assertEquals(CONTENT_ERROR to listOf(NOTHING), play("--through", "1"), "a later episode was not compiled")
    }

    private val choices =
        listOf(
            Decision(1, 7, Fate.READ, listOf(Reader(2, 5), Reader(30)), today = false),
            Decision(1, 9, Fate.AFTER, listOf(Reader(31)), today = true),
            Decision(2, 4, Fate.OVERWRITTEN, emptyList(), today = false),
            Decision(2, 6, Fate.NEVER, emptyList(), today = true),
        )

    private fun made(): ThroughReport {
        val stuck = listOf(StuckSeason(5, 12, "there is nothing left to do"), StuckSeason(6, null, "the engine gave up"))
        val rows =
            List(30) { EpisodeThrough("s2.e${it + 1}", 10_000, stuck.take(it % 3), listOf(9), listOf(OpenAnswer(4, 2))) }
        val open = OpenPlaces(List(50) { "s2.e1:$it is never entered" }, SimulationFailures(invariants = 1, rules = 3))
        val apart = listOf(WentApart(7, "s2.e2", 31), WentApart(8, "s2.e2", 40), WentApart(8, "s2.e9", null))
        val names = List(31) { "s2.e${it + 1}" }
        val small = choices + List(9) { Decision(3, it, Fate.NEVER, emptyList(), today = false) }
        val played =
            RoundSeasons(
                ThroughEpisode("mini", 10_000, 60, rows, open),
                PutDown(10_000, mapOf(Pause.QUESTION to 9, Pause.CLOCK to 2), apart),
                CarriedOver(names, 30, small, emptyList()),
            )
        return ThroughReport(played, "abc", List(60) { "s2.e1:${it + 100}" }.toSet())
    }

    @Test
    fun everythingFoundIsToldWithWhoClearsItOnFortyLinesAtMost() {
        val report = made()
        val page = report.page()
        assertEquals(40, page.size)
        assertEquals("s2.e1: 10000 in, 10000 out, lines nobody came to: 1, answers nobody gave: 1", page[1])
        assertEquals("and 19 more, all of them in through.json", page[12])
        assertEquals("10000 played again, and the phone put down 11 times: question 9, clock 2", page[14])
        assertEquals(
            listOf(
                "Choices: 13, not remembered later in this round: 12",
                "s2.e1:9 is remembered only after this round, first at s2.e31",
                "s2.e2:4 is written over before anybody asks for it",
                "s2.e2:6 matters only on the same evening",
                "s2.e3:0 is never asked for again",
            ),
            page.subList(15, 20),
        )
        assertEquals("and 6 more, all of them in through.json", page[22])
        assertEquals("In the way: 74", page.last())
        assertEquals(
            listOf(
                "s2.e2: 1 of 10000 seasons got stuck. The first on line 12 with seed 5: there is nothing left to do",
                "s2.e2: 2 of 10000 seasons went on differently after the phone was put down. The first on line 31 with seed 7",
                "s2.e9: 1 of 10000 seasons went on differently after the phone was put down. The first with seed 8",
                "rules of the title broken: 3",
                "rules of the engine broken: 1",
                "s2.e1:0 is never entered",
            ),
            listOf(0, 20, 21, 22, 23, 24).map { report.findings[it].says },
        )
        assertEquals(List(24) { Clears.US } + List(50) { Clears.WRITER }, report.findings.map { it.clears })
    }

    @Test
    fun theFileHoldsTheWholeOfItAndIsReadAsTheRobotsReport() {
        val report = made()
        val file = Json.parseToJsonElement(report.json()).jsonObject
        val read = RobotsReport.read(report.json())
        assertEquals(RobotsReport("mini", 30, "abc", report.findings), read, "the number of the episode in its season")

        fun same(
            expected: String,
            found: JsonElement,
        ) = assertEquals(Json.parseToJsonElement(expected), found)
        same(
            """{"episode":"s2.e3","in":10000,"out":9998,"stuck":[{"seed":5,"line":12,"why":"there is nothing left to do"},
                {"seed":6,"line":null,"why":"the engine gave up"}],"unseen":[9],"unanswered":["4/2"]}""",
            file.getValue("episodes").jsonArray[2],
        )
        same(
            """{"seasons":10000,"question":9,"clock":2,"apart":[{"seed":7,"episode":"s2.e2","line":31},
                {"seed":8,"episode":"s2.e2","line":40},{"seed":8,"episode":"s2.e9","line":null}]}""",
            file.getValue("putDown"),
        )
        same("""{"at":"s2.e1:7","fate":"read","today":false,"readers":["s2.e2:5","s2.e30"]}""", file.getValue("choices").jsonArray[0])
        assertEquals(listOf(60, 13), listOf("closed", "choices").map { file.getValue(it).jsonArray.size })
    }

    private companion object {
        const val NOTHING = "Nothing to play: no such title or episode, or it was changed and not compiled since"
    }
}
