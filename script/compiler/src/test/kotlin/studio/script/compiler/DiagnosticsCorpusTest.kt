package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal data class DiagnosticFixture(
    val run: (Path) -> List<Problem>,
    val guidance: String,
)

private val numberedMarker = Regex("""^# EXPECT ([1-9][0-9]*)$""")

internal fun diagnosticSource(file: Path): String =
    Files.readAllLines(file).joinToString("\n") { if (numberedMarker.matches(it)) "" else it }

class DiagnosticsCorpusTest {
    @Test
    fun everyFrontEndDiagnosticHasOneFixtureAndWriterGuidance() {
        val prior = priorDiagnosticCases()
        val added = phaseFourDiagnosticCases()
        assertEquals(emptySet(), prior.keys intersect added.keys)
        val cases = prior + added + choiceDiagnosticCases() + cardDiagnosticCases()
        val expectedCodes =
            ProblemCode.entries
                .filter {
                    it.name.startsWith("PARSE_") || it.name.startsWith("SEMANTIC_")
                }.toSet()
        assertEquals(expectedCodes, cases.keys)

        val root = Fixtures.repoRoot()
        val bad = root.resolve("titles/_fixtures/bad")
        val files =
            Files.list(bad).use { paths ->
                paths.filter { it.fileName.toString().endsWith(".story") }.toList().toSet()
            }
        assertEquals(cases.keys.mapTo(mutableSetOf()) { bad.resolve("${it.name}.story") }, files)

        val mismatches =
            cases.mapNotNull { (code, fixture) ->
                mismatch(
                    bad.resolve("${code.name}.story"),
                    code,
                    fixture,
                )
            }

        writeGuide(root, cases)
        assertTrue(mismatches.isEmpty(), mismatches.joinToString("\n"))
    }

    private fun writeGuide(
        root: Path,
        cases: Map<ProblemCode, DiagnosticFixture>,
    ) {
        val guide =
            buildString {
                appendLine("# Script diagnostics")
                appendLine()
                appendLine("| Code | Meaning and fix |")
                appendLine("| --- | --- |")
                for ((code, fixture) in cases.entries.sortedBy { it.key.name }) {
                    appendLine("| `${code.name}` | ${fixture.guidance} |")
                }
            }
        val reports = Files.createDirectories(root.resolve("build/reports/titles"))
        Files.writeString(reports.resolve("dsl-diagnostics.md"), guide)
        val checkedIn = root.resolve("docs/dsl-diagnostics.md")
        require(Files.exists(checkedIn))
        assertEquals(guide, Files.readString(checkedIn))
    }

    private fun mismatch(
        file: Path,
        code: ProblemCode,
        fixture: DiagnosticFixture,
    ): String? =
        runCatching {
            val expected = listOf(code to expectedLine(file))
            val actual = fixture.run(file).map { it.code to it.ref?.line }
            if (actual == expected) null else "${file.fileName} expected $expected and produced $actual"
        }.getOrElse { "${file.fileName} could not run. ${it.message}" }

    private fun expectedLine(file: Path): Int =
        Files
            .readAllLines(file)
            .mapIndexedNotNull { index, line ->
                numberedMarker
                    .matchEntire(line)
                    ?.groupValues
                    ?.last()
                    ?.toInt()
                    ?: index.inc().takeIf { line.endsWith(" # EXPECT") }
            }.single()
}
