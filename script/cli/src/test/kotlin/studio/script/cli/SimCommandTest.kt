package studio.script.cli

import org.junit.Test
import studio.script.cli.round.RobotsCall
import studio.sim.SimRequest
import studio.sim.SimSummary
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SimCommandTest {
    @Test
    fun simHasSixSummaryLinesAndRejectsInvalidOrDuplicateFlags() {
        val lines = mutableListOf<String>()
        val sim =
            SimCommand { request ->
                assertEquals(SimRequest("sample", RUNS, ONE_LONG, null), request)
                SimSummary(TWO, request.runs, ZERO, ZERO)
            }
        assertEquals(ZERO, sim.run(listOf("sample", "--runs", "50"), lines::add))
        assertEquals(SUMMARY_LINES, lines.size)
        for (bad in listOf("--runs 0", "--runs", "--episode -1", "--seed 1 --seed 2", "--foo 3")) {
            assertEquals(TWO, sim.run(listOf("sample") + bad.split(' '), lines::add))
        }
        val broken = SimCommand { SimSummary(ONE, ONE, ZERO, ONE) }
        assertEquals(ONE, broken.run(listOf("sample"), lines::add))
    }

    @Test
    fun wholeSeasonsGoToTheRobotsAndNeverWithOneEpisode() {
        val calls = mutableListOf<RobotsCall>()
        val robots: (RobotsCall, (String) -> Unit) -> Int = { call, _ -> CONTENT_ERROR.also { calls.add(call) } }
        val sim = SimCommand(robots) { error("one episode was played") }

        fun run(words: String) = sim.run(listOf("sample") + words.split(' '), ::error)
        assertEquals(CONTENT_ERROR, run("--through 6"))
        assertEquals(CONTENT_ERROR, run("--through 2 --runs 50 --seed 9 --closed s1.e1:4,s1.e2:7 --out there"))
        val all = RobotsCall(SimRequest("sample", ENOUGH, ONE_LONG, SIX))
        val some = RobotsCall(SimRequest("sample", RUNS, NINE, TWO), setOf("s1.e1:4", "s1.e2:7"), "there")
        assertEquals(listOf(all, some), calls)
        for (bad in listOf("--through 2 --episode 1", "--through 0", "--closed s1.e1:4", "--episode 1 --out there")) {
            assertEquals(USAGE, run(bad), bad)
        }
        assertEquals(TWO, calls.size)
    }

    @Test
    fun fiveSelectionsBackDumpSaveAndResumeReplayTheJournal() {
        val files = mutableMapOf<String, List<Int>>()
        val command = steps(files)
        val runner = WriterCommands(SimCommand { SimSummary(TWO, it.runs, ZERO, ZERO) }, command, FirstCommand { null })
        val commands = ArrayDeque(listOf("1", "1", "2", "1", "2", "dump", "back", "save local"))
        val bytes = ByteArrayOutputStream()
        PrintStream(bytes).use { output ->
            val root = Path.of(".")
            val sim = arrayOf("sim", "sample", "--runs", "50")
            assertEquals(ZERO, runner.run(sim, root, { null }, output))
            assertEquals(
                SUMMARY_LINES,
                bytes
                    .toString()
                    .trim()
                    .lines()
                    .size,
            )
            bytes.reset()
            val step = arrayOf("step", "sample", "1")
            assertEquals(ZERO, runner.run(step, root, commands::removeFirstOrNull, output))
            assertTrue("value 7" in bytes.toString().lines())
        }
        assertEquals(listOf(ONE, ONE, TWO, ONE), files["local"])
        val lines = mutableListOf<String>()
        assertEquals(ZERO, command.run(listOf("sample", "1", "--journal", "local"), { null }, lines::add))
        assertEquals("block 5", lines.first())
    }

    private fun steps(files: MutableMap<String, List<Int>>) =
        StepCommand<Int, Int>(
            replay = { _, _, journal -> journal.sum() },
            moves = { listOf(ONE, TWO) },
            display =
                StepDisplay(
                    describe = { "block $it" },
                    label = { "move $it" },
                    dump = { "value $it" },
                ),
            load = files::get,
            save = files::put,
        )
}

private const val ENOUGH = 10_000
private const val NINE = 9L
private const val ONE = 1
private const val ONE_LONG = 1L
private const val RUNS = 50
private const val SIX = 6
private const val SUMMARY_LINES = 6
private const val TWO = 2
private const val ZERO = 0
