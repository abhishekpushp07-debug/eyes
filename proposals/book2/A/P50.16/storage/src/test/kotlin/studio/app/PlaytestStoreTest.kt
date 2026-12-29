package studio.app

import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.playtest.PlaytestStore
import studio.ui.hub.beta.BetaFeedback
import studio.ui.hub.beta.BetaFeedback.Event

class PlaytestStoreTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root get() = temporary.root
    private val saved get() = root.resolve("playtest.bin")
    private val pending get() = root.resolve("playtest.pending")
    private fun open() = checkNotNull(PlaytestStore.open(true, root))

    private fun encoded(text: String, version: Int = 1): ByteArray {
        val utf8 = text.encodeToByteArray()
        val crc = CRC32().apply { update(utf8) }
        return ByteBuffer.allocate(8 + utf8.size).putInt(version).putInt(crc.value.toInt()).put(utf8).array()
    }

    @Test fun betaOnlyAndNoImplicitDirectoryCreation() {
        assertNull(PlaytestStore.open(false, root))
        assertFalse(PlaytestStore.erase(false, root))
        assertNull(PlaytestStore.open(true, root.resolve("absent")))
        assertEquals(0, root.listFiles()?.size)
        open().use {
            assertTrue(it.snapshot()?.isEmpty() == true)
            assertNull(it.export(root))
            assertFalse(saved.exists())
        }
    }

    @Test fun processExitWithoutCloseRestoresExactlyOneFullDayBeforeExplicitExport() {
        val child = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path, "-Xmx64m", "-XX:-UsePerfData",
            "-cp", System.getProperty("java.class.path"), DayWriter::class.java.name, root.absolutePath
        ).inheritIO().start()
        try {
            assertTrue(child.waitFor(30, TimeUnit.SECONDS))
            assertEquals(0, child.exitValue())
        } finally {
            child.destroyForcibly()
        }
        val expected = "log\n1 2\n2 30 1\n2 0 0\n3 0\n4 1\n5 2 35\n6 3\n"
        assertTrue(encoded(expected).contentEquals(saved.readBytes()))
        assertEquals(setOf("playtest.lock", "playtest.bin"), root.list()?.toSet())
        val destination = temporary.newFolder("exports")
        open().use {
            val old = checkNotNull(it.snapshot())
            assertEquals(7, old.size)
            assertTrue(it.hinted(4))
            assertEquals(7, old.size)
            assertEquals(0, destination.listFiles()?.size)
            val file = checkNotNull(it.export(destination))
            assertEquals(listOf(file), destination.listFiles()?.toList())
            assertEquals(expected + "3 4\n", file.readText())
        }
        open().use { assertEquals(8, it.snapshot()?.size) }
    }

    @Test fun anActiveWriterBlocksResetAndReopenAndClosedHandlesNeverResurrect() {
        val first = open()
        assertTrue(first.coached(0))
        assertNull(PlaytestStore.open(true, root))
        assertFalse(PlaytestStore.erase(true, root))
        first.close()
        open().use {
            first.close()
            assertNull(first.export(root))
            assertFalse(first.hinted(3))
            assertNull(first.snapshot())
            assertNull(PlaytestStore.open(true, root))
            assertEquals(listOf(Event.Coach(0)), it.snapshot())
        }
        assertFalse(PlaytestStore.erase(false, root))
        assertTrue(saved.exists())
        assertTrue(PlaytestStore.erase(true, root))
        assertTrue(PlaytestStore.erase(true, root))
        open().use { assertEquals(0, it.snapshot()?.size) }
    }

    @Test fun invalidEventPreventsExportAcrossReopenUntilExplicitErase() {
        open().use {
            assertTrue(it.hinted(1))
            assertFalse(it.waited(2, 1, false))
            assertNull(it.snapshot())
            assertNull(it.export(root))
        }
        assertNull(PlaytestStore.open(true, root))
        assertTrue(PlaytestStore.erase(true, root))
        open().use { assertTrue(it.coached(0)) }
    }

    @Test fun incompleteOrEvenValidUncommittedFileNeverWins() {
        pending.writeText("torn")
        open().use { assertTrue(it.opened(0, Long.MAX_VALUE)) }
        pending.writeBytes(encoded("log\n4 1\n"))
        open().use {
            assertEquals(listOf(Event.Arrival(Long.MAX_VALUE)), it.snapshot())
            assertFalse(pending.exists())
        }
    }

    @Test fun failedWriteRetiresHandleWithoutChangingPreviousCommit() {
        open().use {
            assertTrue(it.hinted(1))
            assertTrue(pending.mkdir())
            assertFalse(it.hinted(2))
            assertFalse(it.hinted(3))
            assertNull(it.snapshot())
            assertNull(it.export(root))
        }
        assertNull(PlaytestStore.open(true, root))
        assertTrue(pending.delete())
        open().use { assertEquals(listOf(Event.Hint(1)), it.snapshot()) }
    }

    @Test fun truncatedAlteredFutureAndOversizedFilesAreHeldForExplicitReset() {
        val good = encoded("log\n3 1\n")
        val corrupt = good.clone().apply { this[lastIndex - 1] = '2'.code.toByte() }
        val future = encoded("log\n3 2\n", version = 2)
        for (bad in listOf(good.copyOf(8), good.dropLast(1).toByteArray(), corrupt, future, ByteArray(200_000))) {
            saved.writeBytes(bad)
            assertNull(PlaytestStore.open(true, root))
            assertTrue(saved.readBytes().contentEquals(bad))
            assertTrue(PlaytestStore.erase(true, root))
        }
    }

    @Test fun invalidRowsFailEvenWithMatchingChecksum() {
        val invalid = listOf(
            "3 -1", "0 0", "1 9223372036854775808", "6 2147483648", "5 0", "2 0 2",
            "2 0", "5 -1 0", "4 01", "3 1 1", "3 1\r", "6 1\n", "opaque"
        )
        for (row in invalid) {
            saved.writeBytes(encoded("log\n3 1\n$row\n"))
            assertNull(row, PlaytestStore.open(true, root))
        }
    }

    @Test fun maximumDayAndOverflowAreCheckedAcrossStorage() {
        val max = BetaFeedback.MAX_ITEMS
        val row = "5 2147483647 9223372036854775807\n"
        saved.writeBytes(encoded("log\n" + row.repeat(max)))
        open().use {
            assertEquals(max, it.snapshot()?.size)
            assertFalse(it.hinted(0))
        }
        assertNull(PlaytestStore.open(true, root))
        saved.writeBytes(encoded("log\n" + row.repeat(max + 1)))
        assertNull(PlaytestStore.open(true, root))
    }

    @Test fun foreignLinksAreNeverFollowedOrCleared() {
        val other = temporary.newFile("other")
        val bytes = encoded("log\n4 1\n")
        other.writeBytes(bytes)
        Files.createSymbolicLink(saved.toPath(), other.toPath())
        assertNull(PlaytestStore.open(true, root))
        assertFalse(PlaytestStore.erase(true, root))
        assertTrue(Files.isSymbolicLink(saved.toPath()))
        assertTrue(other.readBytes().contentEquals(bytes))
    }
}

/** Exit without an application shutdown callback. Only the filesystem survives the JVM. */
object DayWriter {
    @JvmStatic fun main(args: Array<String>) {
        val log = checkNotNull(PlaytestStore.open(true, File(args.single())))
        check(log.opened(10, 12))
        check(log.waited(12, 42, true))
        check(log.waited(42, 42, false))
        check(log.hinted(0))
        check(log.timedOut(1))
        check(log.resumed(2, 42, 77))
        check(log.coached(3))
    }
}
