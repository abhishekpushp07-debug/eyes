package studio.script.cli

import org.junit.Test
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CompiledCommandsTest {
    @Test
    fun actualMiniRunsAndFiveChoicesAreReplayable() {
        val root = Fixtures.repoRoot()
        val sink = ByteArrayOutputStream()
        val cmds = writerCommands(root)
        val path = Files.createTempFile("steps-", ".journal")
        try {
            PrintStream(sink).use { out ->
                assertEquals(SUCCESS, runCli(arrayOf("sim", "mini", "--runs", "50"), root, out))
                assertEquals(
                    LINES,
                    sink
                        .toString()
                        .trim()
                        .lines()
                        .size,
                )
                val input = ArrayDeque(List(MOVES) { "1" } + "save $path")
                sink.reset()
                assertEquals(SUCCESS, cmds.run(arrayOf("step", "mini", "1"), root, input::removeFirstOrNull, out))
                assertEquals(MOVES, Files.readAllLines(path).size)
                val before = sink.toString()
                sink.reset()
                val resume = arrayOf("step", "mini", "1", "--journal", path.toString())
                assertEquals(SUCCESS, cmds.run(resume, root, { null }, out))
                val replayed = sink.toString()
                assertTrue(replayed.isNotBlank() && before.endsWith(replayed))
                assertTrue("Needs" in replayed)
            }
        } finally {
            Files.deleteIfExists(path)
        }
    }

    private companion object {
        const val LINES = 6
        const val MOVES = 5
    }
}
