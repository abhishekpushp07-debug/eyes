package studio.script.cli.round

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
import studio.sim.SimRequest
import studio.sim.SimStudio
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

/** The real command and the real check of a round, on a practice title of their own. */
@Suppress("MagicNumber") // Seasons, seeds and episodes, counted.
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
        assertEquals(SUCCESS to expected, code to page.filterNot { it.startsWith("Played again") })
        assertTrue(down.matches(page[2]), page[2])
        val (clear, said) = check()
        assertEquals(SUCCESS, clear, "$said")
        assertTrue(said.last().startsWith("Nothing stands in the way"), "$said")

        round(through = 2)
        assertTrue("another build: the robots stopped after episode 1. `" in robots().single(), "$said")
        round(through = 1)
        val rules = practice.title.resolve("rules.toml")
        rules.writeText("# Since then he expects more of a season.\n")
        assertTrue("the title was changed after the robots had played it. `" in robots().single(), "nobody tried it")
        Files.delete(rules)
        assertEquals(emptyList(), robots())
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
        breakTheSecondEvening()
        compile()
        round(through = 2)
        val (code, page) = play("--through", "2", "--runs", "200", "--closed", "s1.e1:9999")
        assertEquals(CONTENT_ERROR, code)
        assertTrue("Closed on purpose: s1.e1:9999" in page, "$page")
        assertEquals("In the way: 4", page.last())
        val said = robots().map { it.removePrefix("robots · ") }
        assertEquals("the studio · only 200 seasons were played, and a round wants 10000", said[0])
        assertTrue(stuck.matches(said[1]), said[1])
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

    private fun breakTheSecondEvening() {
        val script = "seasons/s1/e2.story"
        val clicks = "+ P04 | Eight clicks | A machine is feeding pages into the slot.\n"
        practice.change(script, clicks, "% IF KEPT | He has the slip\n$clicks% END\n")
        practice.change(
            script,
            "* You are typing…\n",
            "% IF KEPT+LEFT | Both\n00:07 Nell: Oh.\n% END\n* You are typing…\n",
        )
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
    }

    private val down = Regex("Played again, with the phone put down 1[0-9]{4} times: wait .*question .*proof .*page.*")
    private val stuck =
        Regex(
            "the studio · s1\\.e2: [0-9]+ of 200 seasons got stuck\\. " +
                "The first on line 23 with seed (-?[0-9]+): there is nothing left to do\\. " +
                "`studioc sim mini --through 2 --again \\1` plays it again",
        )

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
        assertEquals(
            CONTENT_ERROR to listOf(nowhere),
            studioc("sim", "mini", "--through", "2", "--out", "$folder/none"),
        )
        assertEquals(CONTENT_ERROR, studioc("sim", "mini", "--through", "2", "--runs", "3").first)
        assertTrue(
            Files.isRegularFile(root.resolve("build/reports/sim/mini/through.json")),
            "it has a place of its own",
        )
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

    private companion object {
        const val NOTHING = "Nothing to play: no such title or episode, or it was changed and not compiled since"
    }
}
