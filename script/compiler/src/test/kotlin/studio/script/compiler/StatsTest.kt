package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.Stats
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class StatsTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun matchesEverySeasonTableRowFromTheReference() {
        val root = Fixtures.repoRoot()
        val titleDir = root.resolve("titles/tareekh")
        val title = assertNotNull(ManifestReader.read(titleDir).getOrNull())
        val rules = assertNotNull(Stats.proofKeywords(titleDir.resolve("rules.toml")).getOrNull())
        val episodes =
            title.scripts.map { file ->
                val relative = titleDir.relativize(file).invariantSeparatorsPathString
                assertNotNull(
                    EpisodeParser
                        .parse(
                            Lexer.lines(Files.readString(file)),
                            relative,
                            title.manifest.vocab,
                        ).getOrNull(),
                )
            }
        val rows =
            Stats.season(episodes, rules).map { row ->
                listOf(
                    row.episode,
                    row.title,
                    row.words,
                    row.messages,
                    row.pins,
                    row.proof,
                    row.otherChoices,
                ).joinToString("\t")
            }
        val expected = Files.readAllLines(root.resolve("titles/_fixtures/golden/tareekh/stats.tsv")).drop(HEADER_ROWS)
        assertEquals(expected, rows)
    }

    @Test
    fun handlesAbsentRulesAndReportsMalformedKeywordsAtTheirField() {
        val rules = temporary.root.toPath().resolve("rules.toml")
        assertEquals(emptySet(), Stats.proofKeywords(rules).getOrNull())

        Files.writeString(rules, "proofKeywords = ['COUNT', 3]")
        val problem = Stats.proofKeywords(rules).problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_VALUE_INVALID, problem.code)
        assertEquals(SourceRef("rules.toml", FIRST_LINE), problem.ref)
    }

    private companion object {
        const val HEADER_ROWS = 1
        const val FIRST_LINE = 1
    }
}
