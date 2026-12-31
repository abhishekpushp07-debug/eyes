package studio.script.compiler.paper

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.testkit.Fixtures
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The small title with three pages and one picture in its directory, and whatever table of papers a test writes. */
@Suppress("MagicNumber") // Lines of a synthetic title.
internal class PaperBench {
    /** Lines of the binding file before the first line a test writes. */
    private var before = 0

    fun assertSound(
        toml: String,
        why: String = toml,
    ) = assertEquals(emptyList(), check(toml).errors(), why)

    fun assertProblems(
        toml: String,
        code: ProblemCode,
        vararg expected: Pair<Int, String>,
    ) {
        val problems = check(toml).errors()
        assertEquals(expected.map { it.first }, problems.map { it.ref?.line?.minus(before) }, "$toml\n$problems")
        assertEquals(setOf(code), problems.map { it.code }.toSet())
        for ((problem, line) in problems.zip(expected)) {
            assertTrue(line.second in problem.message, "${line.second}: ${problem.message}")
        }
    }

    fun check(papers: String): CheckedSeason = title(papers).let { checkSeason(it, it.manifest.seasons.first()) }

    /** The small title with a directory of three pages, the picture "scan" and one table of papers. */
    fun title(papers: String): TitleSource {
        val root = createTempDirectory("papers")
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val ids = listOf("first", "second", "third")
        val desk = "[[folder]]\nid = \"desk\"\nname = \"Desk\"\n"
        root.resolve("files.toml").writeText(ids.joinToString("", desk, SCAN, transform = ::file))
        val binding = root.resolve("seasons/s1/e1.bind.toml")
        val pages =
            ids.joinToString(
                "",
            ) { "\n[[doc]]\nid = \"$it-page\"\ntemplate = \"plain\"\npages = [\"The $it page\"]\n" }
        val text = binding.readText().trimEnd() + "\n" + pages
        before = text.lines().size.dec()
        binding.writeText(text + papers)
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    private fun file(id: String) =
        "[[file]]\nid = \"$id\"\nfolder = \"desk\"\nname = \"$id\"\nkind = \"document\"\n" +
            "date = \"29 Feb 2024\"\ndoc = \"$id-page\"\nvisibleFrom = \"always\"\n"
}

/** Any fault of the season counts, or a title that never got as far as this rule would pass for a sound one. */
internal fun CheckedSeason.errors(): List<Problem> = problems.filter { it.severity == Severity.ERROR }

internal const val PLACE = "{ x = 0.1, y = 0.2, width = 0.3, height = 0.04 }"

private const val SCAN =
    "[[file]]\nid = \"scan\"\nfolder = \"desk\"\nname = \"scan\"\nkind = \"image\"\n" +
        "date = \"29 Feb 2024\"\nimage = \"scan\"\nvisibleFrom = \"always\"\n"

/** A line torn by a machine that knows only waves. */
@Suppress("MagicNumber") // Synthetic teeth.
internal fun tear(seed: Double): List<Double> = List(33) { 0.03 * sin(it / (3 + seed)) + 0.02 * sin(it * (1.7 + seed)) }
