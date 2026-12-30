package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.ProblemCode.STORY_ANSWER_ABSENT
import studio.kernel.ProblemCode.STORY_NEED_OPEN
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.check.KnownFindings
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Two titles were out before a release waited for anything (decision 127). Only what was found in them then goes free. */
@Suppress("MagicNumber") // Lines and columns of the sample.
internal class KnownFindingsTest {
    @get:Rule val temporary = TemporaryFolder()

    /** What was not known then stops a release, in an old chapter as in any other. */
    @Test
    fun aNewFindingInAnOldChapterStopsARelease() {
        val root = copy(SECOND)
        assertEquals(listOf("WARNING seasons/s1/e1.txt:21"), needs(root))
        // Not a letter of the chapter has changed, only what says how its question plays is gone.
        Files.delete(root.resolve("seasons/s1/e2.bind.toml"))
        assertEquals(listOf("WARNING seasons/s1/e1.txt:21", "ERROR seasons/s1/e2.txt:29"), needs(root))
    }

    /** It is the finding that goes free: the same line with another code, or the line below it, is a new one. */
    @Test
    fun aRowFreesOneFindingAndNoOther() {
        val known = KnownFindings(storySource(FIRST))
        val finding =
            Problem(STORY_ANSWER_ABSENT, Severity.WARNING, "Which one?", SourceRef("seasons/s1/e1.txt", ANSWER))
        assertEquals(Severity.WARNING, known.held(finding).severity)
        val others =
            listOf(
                finding.copy(code = ProblemCode.STORY_WATCH_UNFAIR),
                finding.copy(ref = SourceRef("seasons/s1/e1.txt", ANSWER + 1)),
                finding.copy(ref = SourceRef("seasons/s1/e2.txt", ANSWER)),
                finding.copy(ref = null),
            )
        assertEquals(others.map { it.copy(severity = Severity.ERROR) }, others.map(known::held))
    }

    @Test
    fun oneChangedLetterMakesTheChapterNew() {
        val root = copy(FIRST)
        val chapter = root.resolve("seasons/s1/e1.txt")
        Files.writeString(chapter, Files.readString(chapter).replaceFirst("\n# ", "\n# x"))
        val stops = found(root).filter { it.code in waitedFor && it.severity == Severity.ERROR }
        assertEquals(
            listOf(ANSWER to STORY_ANSWER_ABSENT, CLOCK to STORY_NEED_OPEN),
            stops.map {
                it.ref?.line to
                    it.code
            },
        )
        assertEquals(setOf("seasons/s1/e1.txt"), stops.map { it.ref?.file }.toSet())
    }

    /** Whoever takes a row out lowers the number here. Nobody ever raises it: a new finding is mended or answered. */
    @Test
    fun theNumberOfRowsOnlyFalls() = assertEquals(21, KnownFindings.rows.size)

    @Test
    fun aReleasePrintsEveryRowItUsedAndADraftIsNotTroubled() {
        val printed =
            listOf(FIRST, SECOND).flatMap { title ->
                val root = copy(title)
                assertEquals(emptyList(), found(root, false).filter { it.code == STORY_NEED_OPEN })
                found(root).filter { it.message.startsWith(KnownFindings.KNOWN) }.map {
                    assertEquals(Severity.WARNING, it.severity)
                    val ref = assertNotNull(it.ref)
                    "${Hash.sha256(Files.readAllBytes(root.resolve(ref.file))).hex}\t${it.code}\t${ref.line}"
                }
            }
        // The rows of a chapter that its writer has changed since are used by nobody.
        val here = printed.map { it.substringBefore('\t') }.toSet()
        assertEquals(
            KnownFindings.rows.filter {
                it.substringBefore('\t') in here
            },
            printed.sortedBy(KnownFindings.rows::indexOf),
        )
        val second = Emitter.emit(storySource(SECOND), temporary.newFolder().toPath(), CompileOptions(release = true))
        assertNotNull(second.getOrNull(), "The second title is released")
        assertEquals(1, second.problemsOrEmpty().count { it.message.startsWith(KnownFindings.KNOWN) })
    }

    private fun needs(root: Path) =
        found(root).filter { it.code.name.startsWith("STORY_NEED_") }.map {
            "${it.severity} ${it.ref?.file}:${it.ref?.line}"
        }

    private fun found(
        root: Path,
        release: Boolean = true,
    ): List<Problem> =
        Emitter
            .prepare(assertNotNull(ManifestReader.read(root).getOrNull()), CompileOptions(release = release))
            .compilation.problems

    private fun copy(title: String): Path {
        val root = temporary.newFolder().toPath()
        storySource(title).titleDir.toFile().copyRecursively(root.toFile(), overwrite = true)
        return root
    }

    private companion object {
        const val FIRST = "tareekh"
        const val SECOND = "demo-two"
        const val ANSWER = 137
        const val CLOCK = 85
        val waitedFor = setOf(STORY_ANSWER_ABSENT, STORY_NEED_OPEN)
    }
}
