package verification

import java.io.File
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
