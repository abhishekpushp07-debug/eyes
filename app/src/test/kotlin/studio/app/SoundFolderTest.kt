package studio.app

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** A sealed title that was played leaves no opened sound behind. */
internal class SoundFolderTest {
    private val cache = Files.createTempDirectory("sounds-").toFile()
    private val left get() =
        cache
            .walk()
            .filter(File::isFile)
            .map { it.name }
            .toList()

    private fun SoundFolder.sound(name: String) = File(files, name).apply { parentFile?.mkdirs() }.writeText("wind")

    @Test
    fun theSoundsGoWithTheEvening() =
        runTest {
            val io = StandardTestDispatcher(testScheduler)
            val first = SoundFolder(cache)
            val evening = launch { first.during(io) { first.sound("first") } }
            testScheduler.runCurrent()
            val second = SoundFolder(cache)
            val next = launch { second.during(io) { second.sound("second") } }
            testScheduler.runCurrent()
            assertEquals(setOf("first", "second"), left.toSet(), "the evening before may still be fading out")
            evening.cancelAndJoin()
            assertEquals(listOf("second"), left)
            next.cancelAndJoin()
            assertEquals(emptyList(), left)
        }

    @Test
    fun whatAnEarlierStartLeftBehindGoesToo() =
        runTest {
            File(cache, "title-audio/an-evening-that-fell").apply { mkdirs() }.resolve("old").writeText("wind")
            File(cache, "title-audio/a-sound-of-the-old-app").writeText("wind")
            val folder = SoundFolder(cache)
            val evening = launch { folder.during(StandardTestDispatcher(testScheduler)) { folder.sound("new") } }
            testScheduler.runCurrent()
            assertEquals(listOf("new"), left)
            evening.cancelAndJoin()
        }

    @Test
    fun aSoundThatCannotBeOpenedLeavesTheOthersNoLonger() =
        runTest {
            val folder = SoundFolder(cache)
            assertFailsWith<IllegalStateException> {
                folder.during(StandardTestDispatcher(testScheduler)) {
                    folder.sound("half")
                    error("the disk is full")
                }
            }
            assertTrue(left.isEmpty())
        }
}
