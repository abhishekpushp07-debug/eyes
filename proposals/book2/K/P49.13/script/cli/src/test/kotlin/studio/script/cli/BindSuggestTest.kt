package studio.script.cli

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.compiler.assist.BindDraft

class BindSuggestTest {
    @get:Rule val folder = TemporaryFolder()

    private val args = listOf("sample", "1")
    private fun input() = BindSuggest.Input(
        folder.root.toPath(), listOf(BindDraft.Site(9, BindDraft.Kind.OPTION)), emptyMap(),
    )

    @Test fun writesOnlyTheValidatedDraft() {
        val cmd = BindSuggest({ _, _ -> input() }) { _, draft ->
            draft == "# line 9 | option | guess | ? target\n"
        }
        assertEquals(0, cmd.run(args))
        assertEquals("# line 9 | option | guess | ? target\n", folder.root.resolve("e1.bind.toml").readText())
    }

    @Test fun refusesAFileCreatedDuringValidation() {
        val target = folder.root.resolve("e1.bind.toml")
        val cmd = BindSuggest({ _, _ -> input() }) { _, _ ->
            target.writeText("sentinel")
            true
        }
        assertEquals(1, cmd.run(args))
        assertEquals("sentinel", target.readText())
    }

    @Test fun existingEmptyFileRemainsEmpty() {
        val target = folder.newFile("e1.bind.toml")
        val cmd = BindSuggest({ _, _ -> input() }) { _, _ -> true }
        assertEquals(1, cmd.run(args))
        assertEquals(0L, Files.size(target.toPath()))
    }

    @Test fun failedValidationAndBadRequestsCreateNothing() {
        val cmd = BindSuggest({ _, _ -> input() }) { _, _ -> false }
        assertEquals(1, cmd.run(args))
        assertEquals(2, cmd.run(listOf("sample", "-1")))
        assertFalse(folder.root.resolve("e1.bind.toml").exists())
    }
}
