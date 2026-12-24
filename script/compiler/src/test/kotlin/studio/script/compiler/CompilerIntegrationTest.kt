package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class CompilerIntegrationTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun compileRejectsLoweringErrorsAndAFailedRuleTogether() {
        val source =
            mini { lines ->
                val card = lines.single { it.startsWith("* Shelf rule ") }
                lines.dropLast(ENDING).map {
                    if (it.startsWith("? Show the link")) "? Show the link to \"Never sent\"" else it
                } + card
            }
        Files.writeString(
            source.titleDir.resolve("rules.toml"),
            """
            [[rules]]
            type="min-coverage"
            episode=1
            metric="choices"
            minimum=100
            """.trimIndent(),
        )
        val result = Compiler.compile(source)
        assertTrue(result.packs.isEmpty())
        val errors = result.problems.filter { it.severity == Severity.ERROR }
        val codes =
            setOf(
                ProblemCode.SEMANTIC_PROOF_ANCHOR_MISSING,
                ProblemCode.SEMANTIC_CARD_DUPLICATE,
                ProblemCode.SEMANTIC_EPISODE_NO_ENDING,
                ProblemCode.STORY_RULE_FAILED,
            )
        assertEquals(codes, errors.map { it.code }.toSet())
        assertTrue(errors.any { it.code == ProblemCode.STORY_RULE_FAILED && "min-coverage.choices" in it.message })
    }

    @Test
    fun compileReportsStoryFlagsOnARetryableNearMiss() {
        val source =
            mini(patience = true) { lines ->
                lines.map { if (it.startsWith("- [pin P01 ~]")) "$it {EXTRA}" else it }
            }
        assertTrue(Compiler.compile(source).problems.any { it.code == ProblemCode.SEMANTIC_PARTIAL_HAS_FLAG })
    }

    @Test
    fun checkSeasonVerifiesTheLoweredGrantInstructions() {
        val source = mini { lines -> lines.flatMap { if (it.startsWith("+ P01 ")) listOf(it, it) else listOf(it) } }
        val result = checkSeason(source, source.manifest.seasons.single())
        val invariant = result.problems.single { it.code == ProblemCode.PACK_INVARIANT }
        assertEquals("grant", invariant.message)
    }

    private fun mini(
        patience: Boolean = false,
        change: (List<String>) -> List<String>,
    ): TitleSource {
        val source = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val copy = temporary.newFolder().toPath()
        for (file in listOf("title.toml", "cast.toml", "seasons/s1/e2.story")) {
            Files.createDirectories(copy.resolve(file).parent)
            Files.copy(source.resolve(file), copy.resolve(file))
        }
        if (patience) {
            val binding = "[[choice]]\nat='Show the link'\nresolve='patience'"
            Files.writeString(copy.resolve("seasons/s1/e1.bind.toml"), binding)
        }
        val first = "seasons/s1/e1.story"
        Files.write(copy.resolve(first), change(Files.readAllLines(source.resolve(first))))
        return assertNotNull(ManifestReader.read(copy).getOrNull())
    }

    private companion object {
        const val ENDING = 1
    }
}
