package studio.app

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.playtest.Delay
import studio.app.playtest.PlaytestFile
import studio.app.playtest.PlaytestLog
import studio.app.playtest.Position
import studio.app.playtest.Prompt
import studio.app.playtest.Sample
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PlaytestLogTest {
    @get:Rule val directory = TemporaryFolder()

    @Test
    fun activeTimesEventsAndExportAgreeWithoutDialogue() =
        runTest {
            val file = PlaytestFile()
            val writer = launch { file.persist(directory.root) }
            var now = START
            val log = PlaytestLog({ now }, file::append)
            val first = Sample(Position(FIRST, RUN, FIRST), NONE, Delay.SILENCE)
            log.observe(first)
            now += WAIT
            val ask = first.copy(position = first.position.copy(row = NEXT), wait = null, prompt = Prompt(NONE))
            log.observe(ask)
            log.observe(ask)
            log.hurry()
            now += THINK
            log.leave()
            log.leave()
            now += AWAY
            log.hurry()
            log.resume()
            log.observe(ask.copy(commits = FIRST, prompt = Prompt(NONE, hints = FIRST)))
            log.observe(ask.copy(commits = NEXT, prompt = Prompt(NONE, hints = FIRST, misses = FIRST)))
            now += THINK
            log.observe(ask.copy(commits = FINAL, prompt = null))
            log.end()
            val out = ByteArrayOutputStream()
            assertTrue(file.export { out })
            assertEquals(EXPECTED, out.toString(Charsets.UTF_8.name()))
            assertEquals(EXPECTED, directory.root.resolve("playtest.csv").readText())
            assertFalse(file.export { throw IOException("No space") })
            writer.cancelAndJoin()
            assertFalse(file.export { out })
        }

    @Test
    fun pickerWaitsForQueuedWritesAndRefusesMissingOrFailedCapture() =
        runTest {
            val file = PlaytestFile()
            val writer = launch { file.persist(directory.root) }
            val path = directory.root.resolve("playtest.csv")
            assertFalse(file.ready())
            path.writeText(EXPECTED.substringBefore('\n') + "\n")
            assertFalse(file.ready())
            file.append("start,1,1,,0\n")
            assertTrue(file.ready())
            assertTrue(path.delete() && path.mkdir())
            file.append("hurry,1,2,0,0\n")
            assertFalse(file.ready())
            assertTrue(path.delete())
            path.writeText(EXPECTED)
            assertFalse(file.ready())
            assertFalse(file.export { error("Destination should not open") })
            writer.cancelAndJoin()
        }

    private companion object {
        const val FIRST = 1
        const val NEXT = 2
        const val NONE = 0
        const val FINAL = 3
        const val START = 100L
        const val RUN = 7L
        const val WAIT = 1200L
        const val THINK = 400L
        const val AWAY = 6000L
        const val EXPECTED =
            "event,episode,revealed,prompt,durationMs\n" +
                "start,1,1,,0\nSILENCE,1,1,,1200\nprompt,1,2,0,0\nhurry,1,2,0,0\n" +
                "leave,1,2,0,0\nreturn,1,2,0,6000\nhint,1,2,0,0\nmiss,1,2,0,400\nanswer,1,2,0,400\nend,1,2,,0\n"
    }
}
