package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.report.EmojiAudit
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class EmojiAuditTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val root = Fixtures.repoRoot()
    private val reports = root.resolve("build/reports/titles")

    @Test
    fun miniFlagsOnlyTheSalutingFace() {
        val result = EmojiAudit.write(root.resolve("titles/_fixtures/mini"), reports)
        val rows = assertNotNull(result.getOrNull())
        assertEquals(mapOf("🙏" to ONE, "🫡" to ONE), rows.associate { it.glyph to it.count })
        val newer = rows.single { it.version == FOURTEEN }
        assertEquals("🫡", newer.glyph)
        val warning = result.problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_EMOJI_VERSION, warning.code)
        assertEquals(Severity.WARNING, warning.severity)
        assertEquals(newer.first, warning.ref)
        assertContains(warning.message, newer.glyph)
        assertContains(Files.readString(reports.resolve("mini/emoji.md")), "| 🫡 | 14 | 1 | Recommended |")
    }

    @Test
    fun writesTheSixEpisodeReportWithTwoFontRecommendations() {
        val result = EmojiAudit.write(root.resolve("titles/tareekh"), reports)
        val rows = assertNotNull(result.getOrNull())
        assertEquals(DISTINCT, rows.size)
        assertEquals(OCCURRENCES, rows.sumOf { it.count })
        val flagged = rows.filter { it.version == FOURTEEN }
        assertEquals(mapOf("🫡" to ONE, "🥹" to ONE), flagged.associate { it.glyph to it.count })
        val warnings = result.problemsOrEmpty()
        assertEquals(flagged.map { it.first }, warnings.map { it.ref })
        assertTrue(warnings.all { it.code == ProblemCode.SEMANTIC_EMOJI_VERSION && it.severity == Severity.WARNING })
        val markdown = Files.readString(reports.resolve("tareekh/emoji.md"))
        for (row in rows) assertContains(markdown, "| ${row.glyph} |")
    }

    @Test
    fun groupsClustersAndOmitsCommentsAndOrdinaryDigits() {
        val title = temp.newFolder("title").toPath()
        Files.copy(root.resolve("titles/_fixtures/mini/title.toml"), title.resolve("title.toml"))
        val season = Files.createDirectories(title.resolve("seasons/s1"))
        Files.writeString(season.resolve("e1.story"), "# 🫡\n123 👩🏽‍💻👩🏽‍💻🇮🇳\n")
        val result = EmojiAudit.write(title, temp.newFolder("reports").toPath())
        assertTrue(result.problemsOrEmpty().isEmpty())
        val rows = assertNotNull(result.getOrNull())
        assertEquals(mapOf("👩🏽‍💻" to TWO, "🇮🇳" to ONE), rows.associate { it.glyph to it.count })
    }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val FOURTEEN = 14
        const val DISTINCT = 24
        const val OCCURRENCES = 101
    }
}
