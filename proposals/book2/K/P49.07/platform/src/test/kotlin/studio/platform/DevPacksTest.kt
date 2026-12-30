package studio.platform

import java.io.File
import java.io.IOException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.platform.dev.DevPacks
import studio.platform.dev.DevPacks.Snapshot

class DevPacksTest {
    @get:Rule val tmp = TemporaryFolder()
    private val root get() = tmp.root
    private val dir get() = File(root, "phone/files/titles/demo")
    private val marker get() = File(dir, "generation")
    private val episode = "s1/e01.pack"
    private val files = linkedMapOf(
        "index.json" to byteArrayOf(7), "title.pack" to byteArrayOf(2), episode to byteArrayOf(3),
    )
    private var pin: Snapshot? = null
    private val reports = mutableListOf<Pair<Long, String>>()
    private val reads = mutableListOf<String>()
    private val checks = mutableListOf<String>()

    private fun runPush(vararg args: String, succeeds: Boolean = true): List<String> {
        val script = System.getProperty("push.script")
        val p = ProcessBuilder("bash", script, *args).directory(root).redirectErrorStream(true).start()
        val lines = p.inputStream.bufferedReader().use { it.readLines() }
        assertEquals(lines.joinToString("\n"), succeeds, p.waitFor() == 0)
        return lines
    }

    private fun push(n: Long, succeeds: Boolean = true): List<String> {
        File(root, "phone").mkdir()
        for ((name, bytes) in files) {
            val target = File(root, "incoming/$name")
            target.parentFile.mkdirs()
            target.writeBytes(bytes)
        }
        pin = Snapshot(n, files)
        val packs = files.keys.filter { it != "index.json" }.toTypedArray()
        return runPush("--fake", "demo", n.toString(), *packs, succeeds = succeeds)
    }

    private fun observer(
        select: () -> Snapshot? = { pin },
        onRead: (String) -> Unit = {},
        reader: (Snapshot, String) -> Boolean = { _, _ -> true },
    ) = DevPacks(select, { path ->
        reads += path
        onRead(path)
        File(dir, path).takeIf { it.isFile }?.readBytes()
    }, { snap, path ->
        checks += path
        reader(snap, path)
    }, { n, path -> reports += n to path })

    @Test fun stagesAllRenamesIndexThenMarksAndAnnouncesOnce() {
        val observer = observer()
        val plan = runPush("--dry-run", "demo", "1", "title.pack", episode)
        assertTrue(root.listFiles()!!.isEmpty())
        val base = "phone/files/titles/demo"
        val names = listOf("title.pack", episode, "index.json")
        assertEquals(names.map { "stage $base/$it.tmp" } +
            names.map { "rename $base/$it.tmp $base/$it" } + "mark $base/generation 1", plan)
        assertEquals(plan, push(1))
        for (event in names + "generation.tmp") assertNull(observer.changed(event))
        assertTrue(reads.isEmpty())
        assertSame(pin, observer.changed("generation"))
        assertNull(observer.changed("generation"))
        assertEquals(files.keys.toList(), checks)
        files[episode] = byteArrayOf(4)
        files["index.json"] = byteArrayOf(8)
        val next = push(2)
        assertEquals(5, next.size)
        assertTrue(next.none { "title.pack" in it })
        assertSame(pin, observer.changed("generation"))
        assertEquals(6, checks.size)
        assertEquals(listOf("mark $base/generation 3"), push(3))
        assertSame(pin, observer.changed("generation"))
    }

    @Test fun rejectedPackIsReportedOnceAndPriorSnapshotStaysReadable() {
        val observer = observer(reader = { snap, path -> snap.file(path).first() != 0.toByte() })
        push(1)
        val good = checkNotNull(observer.changed("generation"))
        files.getValue(episode)[0] = 0
        push(2)
        repeat(2) { assertNull(observer.changed("generation")) }
        assertEquals(listOf(2L to episode), reports)
        good.file(episode)[0] = 99
        assertArrayEquals(byteArrayOf(3), good.file(episode))
        files[episode] = byteArrayOf(9)
        push(3)
        assertSame(pin, observer.changed("generation"))
    }

    @Test fun failedRenameNeverExposesMixedGenerationEvenToAFreshObserver() {
        push(1)
        val previous = pin
        files["title.pack"] = byteArrayOf(8)
        val extra = "s1/e02.pack"
        files[extra] = byteArrayOf(11)
        val obstruction = File(dir, extra)
        assertTrue(obstruction.mkdir())
        // Preflight refuses the obstructed destination before the first rename.
        assertTrue(push(2, succeeds = false).single().startsWith("expected "))
        val title = File(dir, "title.pack")
        assertArrayEquals(byteArrayOf(2), title.readBytes())
        assertEquals("1", marker.readText())
        // Model the first rename of an interrupted retry. The shell suite interrupts the real transfer.
        assertTrue(obstruction.delete())
        assertTrue(File(root, "incoming/title.pack").renameTo(title))
        assertArrayEquals(byteArrayOf(8), title.readBytes())
        assertEquals("1", marker.readText())
        val observer = observer()
        assertNull(observer.changed("generation"))
        pin = previous
        assertNull(observer.changed("generation"))
        assertEquals(listOf(1L to "title.pack"), reports)
        assertTrue(checks.isEmpty())
        files["title.pack"] = byteArrayOf(2)
        push(3)
        assertSame(pin, observer.changed("generation"))
        assertArrayEquals(byteArrayOf(2), File(dir, "title.pack").readBytes())
    }

    @Test fun missingMalformedAndRollbackMarkersNeverExposePacks() {
        push(8)
        val observer = observer()
        assertTrue(marker.delete())
        assertNull(observer.changed("generation"))
        for (bad in listOf("", "0", "08", "+8", "-8", "8\n", "7", "9223372036854775808")) {
            marker.writeText(bad)
            assertNull(observer.changed("generation"))
        }
        assertTrue(reads.all { it == "generation" })
        marker.writeText("8\n")
        runPush("--fake", "demo", "9", "title.pack", episode, succeeds = false)
        assertEquals("8\n", marker.readText())
        marker.writeText("8")
        assertSame(pin, observer.changed("generation"))
        push(7, succeeds = false)
        assertEquals("8", marker.readText())
        marker.writeText("7")
        assertNull(observer.changed("generation"))
    }

    @Test fun readerSeesOnePinnedSnapshotAndSupersessionSuppressesDelivery() {
        push(1)
        val observer = observer(reader = { _, path ->
            if (path == episode) marker.writeText("2")
            true
        })
        assertNull(observer.changed("generation"))
        assertEquals(2, reads.count { it == "generation" })
        assertTrue(reports.isEmpty())
    }

    @Test fun identicalReinstallDuringFolderReadStopsBeforeTheNextReadAndChecks() {
        push(1)
        val first = pin
        val observer = observer(onRead = { path ->
            if (path == "index.json" && pin === first) pin = Snapshot(1, files)
        })
        assertNull(observer.changed("generation"))
        assertEquals(listOf("generation", "index.json"), reads)
        assertTrue(checks.isEmpty())
        assertTrue(reports.isEmpty())
        assertSame(pin, observer.changed("generation"))
        assertNull(observer.changed("generation"))
    }

    @Test fun editDuringValidationStopsFurtherReaderCallsAndLeavesGenerationPending() {
        push(1)
        val first = pin
        val observer = observer(reader = { _, _ ->
            if (pin === first) pin = null
            true
        })
        assertNull(observer.changed("generation"))
        assertEquals(listOf("index.json"), checks)
        assertEquals(1, reads.count { it == "generation" })
        assertTrue(reports.isEmpty())
        pin = Snapshot(1, files)
        assertSame(pin, observer.changed("generation"))
    }

    @Test fun readFailureIsReportedWithoutAdvancingTheGeneration() {
        push(1)
        var broken = true
        val observer = observer(onRead = { if (it == episode && broken) throw IOException() })
        assertNull(observer.changed("generation"))
        assertEquals(listOf(1L to episode), reports)
        broken = false
        assertSame(pin, observer.changed("generation"))
    }

    @Test fun lostSelectionDoesNotBlameAFileOrRetryInsideTheNotification() {
        push(8)
        // Initial pin, opening marker, each read, each validation and final marker.
        for (failure in 1..(3 + 2 * files.size)) {
            var calls = 0
            val observer = observer(select = {
                if (++calls == failure) throw IOException("selection unavailable")
                pin
            })
            assertNull(observer.changed("generation"))
            assertEquals(failure, calls)
            assertTrue(reports.isEmpty())
            assertSame(pin, observer.changed("generation"))
            assertNull(observer.changed("generation"))
        }
    }

    @Test fun eitherMarkerReadMayFailWithoutSpendingTheGeneration() {
        push(8)
        for (failure in 1..2) {
            reports.clear()
            var markers = 0
            val observer = observer(onRead = {
                if (it == "generation" && ++markers == failure) throw IOException("marker unavailable")
            })
            assertNull(observer.changed("generation"))
            assertEquals(failure, markers)
            assertEquals(listOf(8L to "generation"), reports)
            assertSame(pin, observer.changed("generation"))
            assertNull(observer.changed("generation"))
            assertEquals(failure + 2, markers)
        }
    }

    @Test fun rejectsUnsafeNamesDuplicatePacksAndOutOfRangeGenerations() {
        for (path in listOf("../x.pack", "s1/e00.pack", "s1/e01.pack\n", "title.pack", "index.json", "assets/1")) {
            runPush("--dry-run", "demo", "1", "title.pack", path, succeeds = false)
        }
        for (number in listOf("0", "01", "+1", "9223372036854775808")) {
            runPush("--dry-run", "demo", number, "title.pack", succeeds = false)
        }
        runPush("--dry-run", "../demo", "1", "title.pack", succeeds = false)
        runPush("--dry-run", "demo", Long.MAX_VALUE.toString(), "title.pack")
        assertTrue(root.listFiles()!!.isEmpty())
    }

    @Test fun observerSourceIsConfinedToDebug() {
        val src = File(System.getProperty("platform.src"))
        val declaration = Regex("""(?m)^\s*(?:internal\s+)?class\s+DevPacks\b""")
        val owners = src.walkTopDown().filter { it.extension == "kt" && declaration.containsMatchIn(it.readText()) }
        val expected = "debug/kotlin/studio/platform/dev/DevPacks.kt"
        assertEquals(listOf(expected), owners.map { it.relativeTo(src).path }.toList())
    }
}
