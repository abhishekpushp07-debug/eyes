package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TextRules
import studio.script.compiler.read.TitleWalker
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.io.path.extension
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextRulesTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun sevenFaultsHaveDistinctCodesAndNeverRewriteSources() {
        val fixtures =
            listOf(
                "\uFEFFstart".encodeToByteArray() to ProblemCode.PARSE_TEXT_BOM,
                "one\ntwo\r\nthree\r\n".encodeToByteArray() to ProblemCode.PARSE_TEXT_CRLF,
                "one\ne\u0301".encodeToByteArray() to ProblemCode.PARSE_TEXT_NFC,
                "one\na\tb".encodeToByteArray() to ProblemCode.PARSE_TEXT_TAB,
                "one\na\u200db".encodeToByteArray() to ProblemCode.PARSE_TEXT_ZERO_WIDTH,
                ("one\n".encodeToByteArray() + INVALID_BYTE) to ProblemCode.PARSE_TEXT_UTF8,
                ("one\n" + "x".repeat(TOO_LONG)).encodeToByteArray() to ProblemCode.PARSE_TEXT_LINE_LENGTH,
            )
        val root = temp.root.toPath()
        val season = Files.createDirectories(root.resolve("seasons/s1"))
        fixtures.forEachIndexed { index, (bytes, _) -> Files.write(season.resolve("e${index.inc()}.story"), bytes) }
        val findings = TextRules.check(root)
        assertEquals(fixtures.size, findings.size)
        fixtures.forEachIndexed { index, (bytes, code) ->
            val path = "seasons/s1/e${index.inc()}.story"
            val finding = findings.single { it.code == code }
            val line = if (code == ProblemCode.PARSE_TEXT_BOM) FIRST else SECOND
            assertEquals(SourceRef(path, line), finding.ref)
            val severity = if (code == ProblemCode.PARSE_TEXT_CRLF) Severity.WARNING else Severity.ERROR
            assertEquals(severity, finding.severity)
            assertContentEquals(bytes, Files.readAllBytes(root.resolve(path)))
        }
    }

    @Test
    fun validEmojiAndLongSupplementaryLinesAreAccepted() {
        val root = temp.root.toPath()
        val file = Files.createDirectories(root.resolve("seasons/s1")).resolve("e1.story")
        Files.writeString(file, "👩🏽‍💻 and ❤️\n" + "🙏".repeat(LIMIT))
        assertTrue(TextRules.check(root).isEmpty())
    }

    @Test
    fun malformedUtf8DoesNotHideControlsOnTheNextLine() {
        val root = temp.root.toPath()
        Files.write(root.resolve("lexicon.toml"), byteArrayOf(INVALID_BYTE) + "\nA\u0000B".encodeToByteArray())
        val findings = TextRules.check(root)
        assertEquals(listOf(ProblemCode.PARSE_TEXT_UTF8, ProblemCode.PARSE_TEXT_CONTROL), findings.map { it.code })
        assertEquals(SECOND, findings.last().ref?.line)
    }

    @Test
    fun sixOriginalEpisodesAndTheirManifestsAreClean() {
        val root = Fixtures.repoRoot().resolve("titles/tareekh")
        assertEquals(EPISODES, TitleWalker.files(root).count { it.extension == "txt" })
        assertEquals(emptyList(), TextRules.check(root))
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val EPISODES = 6
        const val TOO_LONG = 5000
        const val LIMIT = 4000
        const val INVALID_BYTE: Byte = -1
    }
}
