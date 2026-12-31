package studio.script.cli

import java.nio.file.FileSystems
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
        assertEquals(listOf("e1.bind.toml"), folder.root.list()?.toList())
    }

    @Test fun theValidatedFileDistinguishesTabsAndSeparatorsWithoutCreatingKeys() {
        val quote = "a\tb\u0085c\u2028d\u2029e\r\nkey = 1"
        val site = BindDraft.Site(9, BindDraft.Kind.OPTION, quote = quote,
            visible = listOf(BindDraft.Visible(3, quote)))
        val source = BindSuggest.Input(folder.root.toPath(), listOf(site), emptyMap())
        val expected = "# line 9 | option | sure | target line 3 from quote " +
            "a\\u0009b\\u0085c\\u2028d\\u2029e\\u000d\\u000akey = 1\n"
        val cmd = BindSuggest({ _, _ -> source }) { _, draft -> draft == expected }
        assertEquals(0, cmd.run(args))
        assertEquals(expected, folder.root.resolve("e1.bind.toml").readText())
    }

    @Test fun refusesAFileCreatedDuringValidation() {
        val target = folder.root.resolve("e1.bind.toml")
        val cmd = BindSuggest({ _, _ -> input() }) { _, _ ->
            target.writeText("sentinel")
            true
        }
        assertEquals(1, cmd.run(args))
        assertEquals("sentinel", target.readText())
        assertEquals(listOf("e1.bind.toml"), folder.root.list()?.toList())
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

    @Test fun lateUtf8FailureLeavesNoPartialFileAndAllowsRetry() {
        // Force buffered output before the encoder reaches the malformed final character.
        val bad = BindDraft.Site(9, BindDraft.Kind.PICTURE, note = "x".repeat(32_768) + '\uD800')
        val broken = BindSuggest.Input(folder.root.toPath(), listOf(bad), emptyMap())
        val cmd = BindSuggest({ _, _ -> broken }) { _, draft -> draft.length > 32_768 }
        assertEquals(1, cmd.run(args))
        assertEquals(emptyList<String>(), folder.root.list()?.toList())
        assertEquals(0, BindSuggest({ _, _ -> input() }) { _, _ -> true }.run(args))
        assertEquals(listOf("e1.bind.toml"), folder.root.list()?.toList())
    }

    @Test fun unsupportedLinksRefusePublicationAndRemoveOnlyStaging() {
        val zip = folder.root.toPath().resolve("test.zip")
        FileSystems.newFileSystem(zip, mapOf("create" to "true")).use { fs ->
            val directory = Files.createDirectory(fs.getPath("/episode"))
            val sentinel = Files.writeString(directory.resolve(".bind-other.tmp"), "untouched")
            val source = BindSuggest.Input(directory, input().sites, emptyMap())
            assertEquals(1, BindSuggest({ _, _ -> source }) { _, _ -> true }.run(args))
            assertEquals(listOf(sentinel), Files.list(directory).use { it.toList() })
            assertEquals("untouched", Files.readString(sentinel))
        }
    }
}
