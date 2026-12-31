package studio.script.cli.round

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.cli.CONTENT_ERROR
import studio.script.cli.SUCCESS
import studio.script.cli.USAGE
import studio.script.cli.writerCommands
import studio.sim.SeasonAgain
import studio.sim.SimRequest
import studio.sim.StuckSeason
import studio.sim.WentApart
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What whoever mends a title does with a finding of the robots: he types what stands there, and sees that one season. */
@Suppress("MagicNumber") // Lines of the page and parts of it.
internal class SeasonAgainTest {
    @get:Rule val temporary = TemporaryFolder()

    private val root: Path by lazy { temporary.newFolder("root").toPath() }
    private val reports: Path get() = root.resolve("build/reports/sim/mini")
    private val practice by lazy { PracticeRound(root.resolve("titles/mini")) }

    private fun studioc(vararg words: String): Pair<Int, List<String>> {
        val bytes = ByteArrayOutputStream()
        val output = PrintStream(bytes, true, Charsets.UTF_8)
        val code = writerCommands(root).run(arrayOf(*words), root, { null }, output)
        return code to bytes.toString(Charsets.UTF_8).trim().lines()
    }

    private fun typed(command: String) = studioc(*command.removePrefix("studioc ").split(' ').toTypedArray())

    /** The clock of the second evening wants a thing in the hand that only one road gives. */
    private fun stuck() {
        val script = "seasons/s1/e2.story"
        val clicks = "+ P04 | Eight clicks | A machine is feeding pages into the slot.\n"
        practice.change(script, clicks, "% IF KEPT | He has the slip\n$clicks% END\n")
        practice.change(
            "seasons/s1/e2.bind.toml",
            Files.readString(practice.title.resolve("seasons/s1/e2.bind.toml")),
            "[[choice]]\nat = \"CROSS\"\npresent = \"tool\"\ntool = \"clock\"\n" +
                "[[choice.option]]\nat = \"Eight clicks\"\ntargets = [\"pin(P04)\"]\n" +
                "[[choice.option]]\nat = \"A bell\"\ntargets = [\"pin(P02)\"]\n",
        )
    }

    private fun compile() = assertEquals(SUCCESS, studioc("compile", "mini").first)

    @Test
    fun theSeasonThatStoodStillIsPlayedAgainAsItIsWrittenThere() {
        stuck()
        compile()
        val (_, page) = studioc("sim", "mini", "--through", "2", "--runs", "200")
        val report = reports.resolve(RobotsReport.FILE).readText()
        val finding = page.single { "seasons got stuck" in it }
        val (code, said) = typed(finding.substringAfter("`").substringBefore("`"))
        assertEquals(CONTENT_ERROR, code, "$said")
        val seed = Regex("with seed (-?[0-9]+)").find(finding)?.groupValues?.last()
        assertEquals("mini, the season of seed $seed", said[0])
        assertEquals("s1.e1 came to its end", said[1])
        assertEquals("s1.e2 stood still on line 23: there is nothing left to do", said[2])
        assertEquals(report, reports.resolve(RobotsReport.FILE).readText(), "what the many did stays")
        val (shown, place) = typed(said.last().substringAfter("`").substringBefore("`"))
        assertEquals(SUCCESS, shown)
        assertContains(place.last(), "NeedsChoice")
    }

    @Test
    fun aSeasonThatEndsSaysSoAndNamesNoFault() {
        practice
        compile()
        val (code, said) = studioc("sim", "mini", "--through", "1", "--again", "-7")
        assertEquals(SUCCESS, code, "$said")
        assertEquals(listOf("mini, the season of seed -7", "s1.e1 came to its end"), said.take(2))
        assertFalse(Files.exists(reports.resolve(RobotsReport.FILE)), "one season is no report")
    }

    @Test
    fun oneSeasonIsAskedForAloneAndOnlyOfWhatIsCompiled() {
        practice
        for (wrong in listOf(
            "--again 7",
            "--through 1 --again x",
            "--through 1 --again 7 --seed 1",
            "--through 1 --again 7 --runs 9",
        )) {
            assertEquals(USAGE, typed("studioc sim mini $wrong").first, wrong)
        }
        assertEquals(
            CONTENT_ERROR to 1,
            typed("studioc sim mini --through 1 --again 7").let {
                it.first to
                    it.second.size
            },
        )
        compile()
        practice.change("seasons/s1/e1.story", "23:50 Nell: ", "23:50 Nell: Well, ")
        val (code, said) = typed("studioc sim mini --through 1 --again 7")
        assertEquals(CONTENT_ERROR, code)
        assertEquals(listOf("The script was changed since it was compiled. Compile it and let them play again"), said)
    }

    /** The other seed of the report: it came to its end, and not to the same one after the phone was put down. */
    @Test
    fun whereItWentAnotherWayStandsThereToo() {
        val call = SimRequest("mini", 1, 7, 2)
        val apart = SeasonAgain(listOf("s1.e1", "s1.e2"), null, WentApart(7, "s1.e1", 31))
        assertEquals(
            listOf(
                "mini, the season of seed 7",
                "s1.e1 came to its end",
                "s1.e2 came to its end",
                "s1.e1 went on differently on line 31 after the phone was put down",
                "`studioc step mini 2 --journal there` shows it",
            ),
            apart.page(call, "there"),
        )
        val stuck = SeasonAgain(listOf("s1.e1"), StuckSeason(7, null, "the engine gave up"), null)
        assertEquals("s1.e1 stood still: the engine gave up", stuck.page(call, "there")[1])
        val shown = "`studioc step mini 1 --journal there` shows it"
        assertEquals(shown, stuck.page(call, "there").last(), "where he stands, not where the round ends")
    }

    /**
     * The robots never say that only a later evening opens a place, because no such place comes to them: the compiler
     * refuses the passage, the answer and the tool that wait for something of a later evening, and names the line.
     */
    @Test
    fun whatOnlyALaterEveningOpensIsRefusedBeforeARobotPlays() {
        val receipt = "- [pin P01 ~] Receipt => A number alone is not enough.\n"
        val early = "% IF OPEN | Too early\n23:58 ME: Oh.\n% END\n"
        val cases =
            listOf(
                Triple("e1.story", "% IF KEPT |", "$early% IF KEPT |") to "e1.story:62: error SEMANTIC_FLAG_NEVER_SET",
                Triple("e1.story", receipt, "$receipt- [pin P04 ~] Clicks => No.\n") to
                    "e1.story:61: error SEMANTIC_PIN_UNDEFINED",
                Triple("e1.bind.toml", "\"time(23:58,23:58)\"", "\"pin(P04)\"") to "e1.bind.toml:5: error BIND_INVALID",
            )
        for ((change, said) in cases) {
            val (file, old, new) = change
            practice.change("seasons/s1/$file", old, new)
            val (code, page) = studioc("compile", "mini")
            assertEquals(CONTENT_ERROR, code, said)
            assertTrue(page.any { said in it }, "$page")
            practice.change("seasons/s1/$file", new, old)
        }
        compile()
    }
}
