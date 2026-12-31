package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class ManifestRulesTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun validatesEveryShippedTitleWithoutWarnings() {
        for (folder in listOf("tareekh", "_fixtures/mini", "_template")) {
            val dir = Fixtures.repoRoot().resolve("titles/$folder")
            val result = ManifestReader.read(dir).flatMap(ManifestRules::validate)
            assertEquals(emptyList(), result.problemsOrEmpty(), folder)
            assertNotNull(result.getOrNull())
        }
    }

    @Test
    fun eachIndependentMistakeHasOneSpecificCode() {
        val cases =
            mapOf(
                "duplicate-id.cast" to ProblemCode.SEMANTIC_DUPLICATE_ID,
                "duplicate-alias.cast" to ProblemCode.SEMANTIC_DUPLICATE_ALIAS,
                "unknown-member.cast" to ProblemCode.SEMANTIC_CONTACT_UNKNOWN,
                "unknown-app.title" to ProblemCode.SEMANTIC_APP_UNKNOWN,
                "blank-tool.title" to ProblemCode.SEMANTIC_TOOL_EMPTY,
                "future-api.title" to ProblemCode.PACK_ENGINE_TOO_OLD,
                "sequence.title" to ProblemCode.SEMANTIC_EPISODE_SEQUENCE,
                "gap.title" to ProblemCode.SEMANTIC_EPISODE_SEQUENCE,
                "missing-script.title" to ProblemCode.SEMANTIC_SCRIPT_MISSING,
            )
        for ((fixture, code) in cases) {
            val issue = assertIs<Outcome.Err>(checkFixture(fixture), fixture).problems.single()
            assertEquals(code, issue.code, fixture)
            assertEquals(Severity.ERROR, issue.severity)
            assertEquals(fixture.substringAfterLast('.') + ".toml", assertNotNull(issue.ref).file)
        }
    }

    @Test
    fun forgottenScriptIsAWarning() {
        val result = checkFixture("unlisted-script.title")
        val warning = result.problemsOrEmpty().single()
        assertNotNull(result.getOrNull())
        assertEquals(Severity.WARNING, warning.severity)
        assertEquals(ProblemCode.SEMANTIC_SCRIPT_UNLISTED, warning.code)
        assertEquals(SourceRef("seasons/s1/e1.story", FIRST_LINE), warning.ref)
    }

    /** The editor of Windows saves `e1.bind.toml.txt` and shows `e1.bind.toml`. Then every binding of the chapter is lost. */
    @Test
    fun aBindingFileWithAHiddenEndIsNamedAsOne() {
        val dir = checkFixture("valid.title").getOrNull()?.titleDir ?: error("a title without a fault")
        Files.createFile(dir.resolve("seasons/s1/e1.bind.toml.txt"))
        val told =
            ManifestReader
                .read(dir)
                .flatMap(ManifestRules::validate)
                .problemsOrEmpty()
                .single()
        assertEquals("seasons/s1/e1.bind.toml.txt", told.ref?.file)
        assertContains(told.message, "nobody reads its bindings")
    }

    private fun checkFixture(fixture: String): Outcome<TitleSource> {
        val root = Fixtures.repoRoot().resolve("titles/_fixtures/bad-manifests")
        val dir = temporary.newFolder().toPath()
        for (kind in listOf("title", "cast")) {
            val stem = if (fixture.endsWith(".$kind")) fixture else "valid.$kind"
            Files.copy(root.resolve("$stem.toml"), dir.resolve("$kind.toml"))
        }
        val season = Files.createDirectories(dir.resolve("seasons/s1"))
        Files.createFile(season.resolve("e1.story"))
        if (fixture == "gap.title") Files.createFile(season.resolve("e2.story"))
        return ManifestReader.read(dir).flatMap(ManifestRules::validate)
    }

    private companion object {
        const val FIRST_LINE = 1
    }
}
