package verification

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Exercise the patched file actions without a Gradle or Android runtime. */
class RehearsalStageTest {
    @Test fun removeDeletedStripBeforeFailingRehearsal() =
        checkStage("ui/hub", "src/debug/kotlin/studio/ui/hub/dev", "RehearsalStrip", ::stageRehearsalStrip)

    @Test fun removeDeletedLinkBeforeFailingRehearsal() =
        checkStage("app", "src/dev/kotlin/studio/app/dev", "JumpLink", ::stageJumpLink)

    @Test fun keepUnexpectedDirectoryAtStripDestination() =
        checkDirectory("RehearsalStrip", ::stageRehearsalStrip)

    @Test fun keepUnexpectedDirectoryAtLinkDestination() =
        checkDirectory("JumpLink", ::stageJumpLink)

    @Test fun keepStripWhenOutputPointsBackToDebug() =
        checkRedirect("RehearsalStrip", ::stageRehearsalStrip)

    @Test fun keepLinkWhenOutputPointsBackToDev() =
        checkRedirect("JumpLink", ::stageJumpLink)

    @Test fun rejectRedirectedStripInput() =
        checkSource("RehearsalStrip", ::stageRehearsalStrip, false)

    @Test fun rejectRedirectedLinkInput() =
        checkSource("JumpLink", ::stageJumpLink, false)

    @Test fun rejectRedirectedStripParent() =
        checkSource("RehearsalStrip", ::stageRehearsalStrip, true)

    @Test fun rejectRedirectedLinkParent() =
        checkSource("JumpLink", ::stageJumpLink, true)

    private fun checkSource(name: String, stage: (File, File) -> Unit, parent: Boolean) {
        val root = File(System.getProperty("rehearsal.work"), "source/$name/$parent")
        val input = root.resolve("src/dev/$name.kt")
        val output = root.resolve("build/generated/rehearsal/$name")
        val staged = output.resolve(input.name)
        val other = root.resolve("other/$name.kt")
        check(input.parentFile.mkdirs() && other.parentFile.mkdirs())
        input.writeText("class $name")
        other.writeText("class Unrelated")
        stage(input, output)
        assertTrue(input.delete())
        val redirect = if (parent) input.parentFile.also { check(it.delete()) } else input
        val target = if (parent) other.parentFile else other
        Files.createSymbolicLink(redirect.toPath(), target.toPath())
        repeat(2) {
            assertFailsWith<IllegalStateException> { stage(input, output) }
            assertFalse(staged.exists())
            assertTrue(Files.isSymbolicLink(redirect.toPath()))
            assertEquals("class Unrelated", other.readText())
        }
        Files.delete(redirect.toPath())
        if (parent) check(input.parentFile.mkdir())
        input.writeText("class $name")
        stage(input, output)
        assertEquals(input.readText(), staged.readText())
    }

    private fun checkDirectory(name: String, stage: (File, File) -> Unit) {
        val root = File(System.getProperty("rehearsal.work"), "directory/$name")
        val input = root.resolve("src/$name.kt")
        val output = root.resolve("build/generated/rehearsal/$name")
        val staged = output.resolve(input.name)
        check(input.parentFile.mkdirs() && staged.mkdirs())
        input.writeText("class $name")
        assertFailsWith<IllegalStateException> { stage(input, output) }
        assertTrue(staged.isDirectory)
        assertEquals("class $name", input.readText())
        assertTrue(staged.delete())
        stage(input, output)
        assertEquals(input.readText(), staged.readText())
    }

    private fun checkRedirect(name: String, stage: (File, File) -> Unit) {
        val root = File(System.getProperty("rehearsal.work"), "redirect/$name")
        val input = root.resolve("src/$name.kt")
        val output = root.resolve("build/generated/rehearsal/$name")
        check(input.parentFile.mkdirs() && output.parentFile.mkdirs())
        input.writeText("class $name")
        Files.createSymbolicLink(output.toPath(), input.parentFile.toPath())
        assertFailsWith<IllegalStateException> { stage(input, output) }
        assertTrue(input.isFile, "Lost original source $name.kt")
        assertEquals("class $name", input.readText())
        assertTrue(Files.isSymbolicLink(output.toPath()))
        Files.delete(output.toPath())
        stage(input, output)
        assertEquals(input.readText(), output.resolve(input.name).readText())
    }

    private fun checkStage(module: String, path: String, name: String, stage: (File, File) -> Unit) {
        val root = File(System.getProperty("rehearsal.work"), "incremental/$module")
        val input = root.resolve("$path/$name.kt")
        val sibling = input.resolveSibling("Other.kt")
        val output = root.resolve("build/generated/rehearsal/$name")
        val staged = output.resolve(input.name)
        val neighbor = output.resolveSibling("Other/Keep.kt")
        check(input.parentFile.mkdirs() && neighbor.parentFile.mkdirs())
        sibling.writeText("class Other")
        neighbor.writeText("class Keep")
        input.writeText("class $name")
        stage(input, output)
        assertEquals(input.readText(), staged.readText())
        assertEquals(listOf(staged), output.listFiles()?.toList())
        stage(input, output)
        assertEquals(input.readText(), staged.readText())
        for (extra in listOf(output.resolve("Other.kt"), output.resolve("nested/Other.kt"))) {
            extra.parentFile.mkdirs()
            extra.writeText("class Extra")
            repeat(2) {
                assertFailsWith<IllegalStateException> { stage(input, output) }
                assertFalse(staged.exists())
                assertEquals("class Extra", extra.readText())
                assertEquals("class $name", input.readText())
            }
            assertTrue(extra.delete())
            if (extra.parentFile != output) assertTrue(extra.parentFile.delete())
            stage(input, output)
            assertEquals(listOf(staged), output.listFiles()?.toList())
            assertEquals(input.readText(), staged.readText())
        }
        assertTrue(input.delete())
        repeat(2) {
            val failure = assertFailsWith<IllegalStateException> { stage(input, output) }
            assertTrue(input.name in failure.message.orEmpty())
            assertFalse(staged.exists(), "Stale file after deletion: $staged")
        }
        input.writeText("class $name(val changed: Boolean)")
        stage(input, output)
        assertEquals(input.readText(), staged.readText())
        assertEquals(listOf(staged), output.listFiles()?.toList())
        assertEquals("class Other", sibling.readText())
        assertEquals("class Keep", neighbor.readText())
    }
}
