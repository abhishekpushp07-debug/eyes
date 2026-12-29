import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CheckGenericityTaskTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun practiceTitlesForbidNoWordsToAnybody() {
        for (folder in listOf("harbour", "_fixtures/p52")) {
            for (file in listOf("title.toml", "cast.toml")) {
                temporary.root.resolve("titles/$folder/$file").apply { parentFile.mkdirs() }.writeText("")
            }
        }
        val project = ProjectBuilder.builder().withProjectDir(temporary.root).build()
        StudioGenericityPlugin().apply(project)
        val manifests = (project.tasks.getByName("checkGenericity") as CheckGenericityTask).manifests.files
        assertEquals(setOf("harbour"), manifests.map { it.parentFile.name }.toSet())
    }

    @Test
    fun combinesSeedWithWriterFacingFieldsOnly() {
        val seed = temporary.newFile("seed.txt").apply { writeText("anchor # retained\n") }
        val allow = temporary.newFile("allow.txt").apply { writeText("Photos # generic app name\n") }
        val title = temporary.newFile("title.toml").apply {
            writeText(
                """
                id = "harbour"
                name = "The #1 \u0044ock" # "comment"
                apps = [{ label = 'Foghorn', kind = "external" }, { label = "Photos" }]
                [[seasons]]
                name = "Skipped"
                [vocab]
                prompts = [
                  "Search here", # "skip me"
                  'Look there',
                ]
                [vocab.tools]
                "CLUE" = "inspect"
                [[apps]]
                label = "Marina"
                """.trimIndent(),
            )
        }
        val cast = temporary.newFile("cast.toml").apply {
            writeText(
                """
                contacts = [
                    { name = "Dr. Petra Jones" }, { name = "Lou Smith" },
                    { name = "Élodie Laurent" }, { name = "A-B" },
                ]
                [[threads]]
                name = "Ignored"
                """.trimIndent(),
            )
        }
        val expected = setOf(
            "anchor", "harbour", "the #1 dock", "foghorn", "search here", "look there",
            "clue", "inspect", "marina", "petra", "élodie",
        )
        assertEquals(expected, forbiddenTitleWords(seed, allow, setOf(title, cast)))
        assertEquals(setOf("anchor"), forbiddenTitleWords(seed, allow, emptySet()))
    }

    @Test
    fun rejectsUnexplainedExceptions() {
        val allow = temporary.newFile("allow.txt").apply { writeText("invalid # \n") }
        assertThrows(IllegalArgumentException::class.java) {
            forbiddenTitleWords(temporary.newFile("seed.txt"), allow, emptySet())
        }
    }

    @Test
    fun retainsWordBoundariesAndQuotesRegexCharacters() {
        val pattern = forbiddenPattern(setOf("anchor", "a.b"))
        assertTrue(pattern.containsMatchIn("val s = \"Anchor\""))
        assertTrue(pattern.containsMatchIn("A.B"))
        assertFalse(pattern.containsMatchIn("anchored my_anchor éanchor axb"))
    }
}
