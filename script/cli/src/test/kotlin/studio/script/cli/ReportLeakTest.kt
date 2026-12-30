package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReportLeakTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root: Path get() = temporary.root.toPath().toRealPath()

    @Test
    fun sixPracticeChaptersShareOnlyFixedWordsWithTheReport() {
        val folder = temporary.newFolder(CANARY).toPath()
        writePracticeChapters(folder)
        val file = root.resolve("MACHINE.md")
        val (status, summary) = run("story", "check", "--loose", folder.toString(), "--report", file.toString())
        assertEquals(SUCCESS, status)
        assertTrue(Regex("""6 chapters, [0-9]+ problems""").matches(summary.trim()))
        val report = Files.readString(file)
        assertEquals(CHAPTERS, report.lineSequence().count { it.startsWith("## Chapter ") })
        assertEquals(CHAPTERS, report.lineSequence().count { it.startsWith("| Code | Line |") })
        assertFalse(report.contains(CANARY))
        val chapters =
            Files.newDirectoryStream(folder, "e??").use { items ->
                items.map { Files.readString(it.resolve("${it.fileName}.txt")) }
            }
        assertEquals(CHAPTERS, chapters.size)
        val fixed =
            words(
                listOf(
                    HEADINGS,
                    "LOOSE_SPEAKER_MISSING Name the speaker before the opening quote in this reply.",
                    "LOOSE_THREAD_NEEDED Add an @ heading before sending a message when returning to the phone.",
                    Fixtures.read("docs/dsl-diagnostics.md"),
                    Fixtures.read("docs/questions.md"),
                ).joinToString(" "),
            )
        val privateWords = words(chapters.joinToString("\n")) - fixed
        assertTrue(privateWords.isNotEmpty())
        // A failed secrecy assertion must not expose the matching words either.
        assertEquals(ZERO, words(report + summary).intersect(privateWords).size)
    }

    @Test
    fun emptyFoldersAndPlansProduceAnEmptyReport() {
        val folder = temporary.newFolder(FOLDER).toPath()
        repeat(TWO_CHECKS) {
            val (status, report) = run("check", "--loose", FOLDER)
            assertEquals(SUCCESS, status)
            assertEquals("# Chapter check\n\n0 chapters, 0 problems\n", report)
            if (it == ZERO) Files.createDirectory(folder.resolve("e01"))
        }
    }

    @Test
    fun writerExampleReportsCountsWithoutAnyOfItsNamesOrAnnotations() {
        val example = checkNotNull(javaClass.getResource("/loose-example.txt")).readText()
        val file = temporary.newFolder(FOLDER, "e01").toPath().resolve("e01.txt")
        Files.writeString(file, example)
        val (status, output) = run("story", "check", "--loose", FOLDER)
        assertEquals(SUCCESS, status)
        assertTrue(output.contains("1 chapters, 0 problems"))
        assertTrue(output.contains("| 42 | 14 | 1 | 2 | 1 | 1 |"))
        assertTrue(output.contains("| 3 | 1 | 1 | 1 | 11 |"))
        assertEquals(ZERO, (words(example) - words(HEADINGS)).intersect(words(output)).size)
    }

    @Test
    fun problemsUseOnlyBundledSentencesAndWholeFileLineNumbers() {
        writeExample()
        val docs = Files.createDirectory(root.resolve("docs"))
        Files.writeString(docs.resolve("dsl-diagnostics.md"), "| `SEMANTIC_CLOCK_BACK` | $CANARY |")
        val (status, output) = run("check", "--loose", FOLDER)
        assertEquals(SUCCESS, status)
        assertTrue(output.contains("| `SEMANTIC_CLOCK_BACK` | 5 | Time moves backwards."))
        assertFalse(output.contains(CANARY))
        val file = root.resolve(FOLDER).resolve("MACHINE.md")
        val (result, summary) = run("check", "--loose", FOLDER, "--report", file.toString())
        assertEquals(SUCCESS, result)
        assertTrue(Regex("""1 chapters, [1-9][0-9]* problems""").matches(summary.trim()))
        assertTrue(Files.readString(file) == output)
    }

    @Test
    fun everyScriptDiagnosticHasFixedGuidance() {
        val chapter = checkLoose(writeExample()).single()
        val codes = ProblemCode.entries.map { it.name }.filter { it.startsWith("PARSE_") || it.startsWith("SEMANTIC_") }
        val problems = codes.map { LooseProblem(it, BAD_LINE) }
        val report = chapterReport(listOf(chapter.copy(problems = problems)))
        for (code in codes) {
            assertTrue(report.contains("| `$code` | $BAD_LINE | "), "Missing fixed sentence for $code")
        }
    }

    @Test
    fun unknownCodesCannotInjectMarkdown() {
        val folder = writeExample()
        val chapter = checkLoose(folder).single()
        val forged = LooseProblem("PARSE_LINE | $CANARY", BAD_LINE)
        val report = chapterReport(listOf(chapter.copy(problems = listOf(forged))))
        assertFalse(report.contains(CANARY))
        assertTrue(report.contains("| `CHECK_UNKNOWN` | $BAD_LINE | Review the indicated line."))
    }

    @Test
    fun invalidArgumentsNeverFallThroughToTheTitleChecker() {
        val invalid =
            listOf(
                arrayOf("story", "check", "--loose"),
                arrayOf("check", "--loose", CANARY, "--report"),
                arrayOf("check", "--loose", CANARY, "--loose", FOLDER),
                arrayOf("check", "--loose", FOLDER, "--report", CANARY, "--report", FOLDER),
                arrayOf("check", "--report", CANARY),
                arrayOf("check", "--loose", CANARY, "--strict"),
                arrayOf("compile", CANARY, "--loose", FOLDER),
            )
        for (args in invalid) {
            val (status, output) = run(*args)
            assertEquals(USAGE, status)
            assertFalse(output.contains(CANARY))
        }
    }

    @Test
    fun filesCannotRedirectTheReportOrRevealFailedPaths() {
        val folder = writeExample()
        val source = folder.resolve("e01/e01.txt")
        val before = Files.readString(source)
        val linked = Files.createSymbolicLink(root.resolve(CANARY), source)
        for (target in listOf(source, linked)) {
            val (status, output) = run("check", "--loose", FOLDER, "--report", target.toString())
            assertEquals(CONTENT_ERROR, status)
            assertTrue(output.trim() == "Chapter check failed.")
        }
        assertTrue(before == Files.readString(source))
        val (status, output) = run("check", "--loose", "$CANARY/missing")
        assertEquals(CONTENT_ERROR, status)
        assertTrue(output.trim() == "Chapter check failed.")
    }

    @Test
    fun linkedChaptersAndScriptsAreRejectedWithoutFollowingTheirTargets() {
        val folder = writeExample()
        val input = folder.resolve("e01/e01.txt")
        val hidden = Files.move(input, root.resolve(CANARY))
        Files.createSymbolicLink(input, hidden)
        assertRejected()
        Files.delete(input)
        Files.move(hidden, input)
        Files.createSymbolicLink(folder.resolve("e02"), input.parent)
        assertRejected()
    }

    private fun assertRejected() {
        val (status, output) = run("story", "check", "--loose", FOLDER, "--report", "MACHINE.md")
        assertEquals(CONTENT_ERROR, status)
        assertTrue(output.trim() == "Chapter check failed.")
        assertFalse(Files.exists(root.resolve("MACHINE.md")))
    }

    private fun writeExample(): Path {
        val folder = temporary.newFolder(FOLDER).toPath()
        Files.writeString(
            Files.createDirectory(folder.resolve("e01")).resolve("e01.txt"),
            """
            = EP 1 | $CANARY | 1 Jan 2030 | $CANARY
            # PHONE: $CANARY, from 09:00
            @ $CANARY
            09:02 $CANARY: $CANARY
            09:01 ME: $CANARY
            ! 23:50 · $CANARY: $CANARY
            """.trimIndent(),
        )
        return folder
    }

    private fun run(vararg args: String): Pair<Int, String> {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*args), root, it) }
        return code to output.toString(Charsets.UTF_8)
    }

    private fun words(text: String): Set<String> {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()
        return WORD.findAll(normalized).map { it.value }.toSet()
    }

    private companion object {
        const val CANARY = "Unprinted"
        const val FOLDER = "chapters"
        const val ZERO = 0
        const val CHAPTERS = 6
        const val TWO_CHECKS = 2
        const val BAD_LINE = 5
        const val HEADINGS =
            "Chapter check chapters problems lines messages questions answers flags set read " +
                "phone pieces pictures voice notes films writer code line guidance\n"
        val WORD = Regex("""\p{L}[\p{L}\p{M}]{3,}""")
    }
}
