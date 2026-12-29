import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val WORD_FILE = "script/model/src/main/kotlin/studio/script/model/words/P52Words.kt"
private const val OTHER_FILE = "script/model/src/main/kotlin/studio/script/model/Words.kt"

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
    fun grammarIsRefusedInEveryOtherKotlinFile() {
        for (path in listOf(OTHER_FILE, WORD_FILE.replace("main", "test"), "ui/$WORD_FILE")) {
            assertEquals(listOf("$path:1: forbidden title word 'Oder'"), problems(path, "Oder"))
        }
    }

    @Test
    fun grammarPassesInAWordFile() = assertEquals(emptyList<String>(), problems(WORD_FILE, "Oder und"))

    @Test
    fun namesToolsAndOtherSaidWordsAreRefusedInAWordFile() {
        for (word in listOf("harbour", "Petra", "Foghorn", "inspect", "sprach", "anchor")) {
            assertEquals(listOf("$WORD_FILE:1: forbidden title word '$word'"), problems(WORD_FILE, "oder $word"))
        }
    }

    @Test
    fun grammarThatIsAlsoANameIsRefusedInAWordFile() {
        val refused = listOf("$WORD_FILE:1: forbidden title word 'oder'")
        assertEquals(refused, problems(WORD_FILE, "oder", cast = "Oder Jones"))
        assertEquals(refused, problems(WORD_FILE, "oder", tool = "Oder"))
    }

    @Test
    fun retainsWordBoundariesAndQuotesRegexCharacters() {
        val pattern = forbiddenPattern(setOf("anchor", "a.b"))
        assertTrue(pattern.containsMatchIn("val s = \"Anchor\""))
        assertTrue(pattern.containsMatchIn("A.B"))
        assertFalse(pattern.containsMatchIn("anchored my_anchor éanchor axb"))
    }

    // One title with the said words "oder", "und" and "sprach". The first two are listed as grammar.
    private fun problems(path: String, text: String, cast: String = "Petra", tool: String = "CLUE"): List<String> {
        fun file(name: String, content: String) =
            temporary.root.resolve(name).apply { parentFile.mkdirs() }.apply { writeText(content) }
        file("config/genericity/seed.txt", "anchor\n")
        file("config/genericity/allow.txt", "")
        file("config/genericity/hinglish.txt", "# The rule.\noder # or\nund # and\n")
        file("titles/harbour/cast.toml", "contacts = [{ name = \"$cast\" }]\n")
        file(
            "titles/harbour/title.toml",
            """
            id = "harbour"
            apps = [{ label = "Foghorn" }]
            [vocab]
            saidWords = ["oder", "und", "sprach"]
            [vocab.tools]
            "$tool" = "inspect"
            """.trimIndent(),
        )
        val project = ProjectBuilder.builder().withProjectDir(temporary.root).build()
        StudioGenericityPlugin().apply(project)
        val task = project.tasks.getByName("checkGenericity") as CheckGenericityTask
        task.sources.from(file(path, text))
        return runCatching { task.verify() }.exceptionOrNull()?.let {
            if (it is GradleException) it.message.orEmpty().lines() else throw it
        }.orEmpty()
    }
}
