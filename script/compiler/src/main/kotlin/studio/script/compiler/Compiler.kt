package studio.script.compiler

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TitleSource
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

public data class CompileOptions(
    val strict: Boolean = false,
    val release: Boolean = false,
)

public data class Compilation(
    val packs: List<ByteArray>,
    val problems: List<Problem>,
    val reports: Map<String, String>,
)

public object Compiler {
    private const val FIRST_LINE = 1

    public fun compile(
        title: TitleSource,
        options: CompileOptions = CompileOptions(),
    ): Compilation {
        val seasons = title.manifest.seasons.map { checkSeason(title, it, options.strict) }
        val reports =
            mapOf(
                "strict" to options.strict.toString(),
                "release" to options.release.toString(),
                "seasons" to seasons.size.toString(),
                "episodes" to seasons.sumOf { it.tree.episodes.size }.toString(),
                "checks" to seasons.sumOf { it.report.results.size }.toString(),
                "failures" to seasons.sumOf { it.report.failed }.toString(),
            )
        return Compilation(emptyList(), seasons.flatMap { it.problems }, reports)
    }

    internal fun compileWith(
        title: TitleSource,
        options: CompileOptions,
        stages: Stages<*, *, *, *, *>,
    ): Compilation {
        val packs = mutableListOf<ByteArray>()
        val problems = mutableListOf<Problem>()
        for (path in title.scripts) {
            val result = load(title, path).flatMap(stages::run)
            problems.addAll(result.problemsOrEmpty())
            result.getOrNull()?.let(packs::addAll)
        }
        val reports = mapOf("strict" to options.strict.toString(), "release" to options.release.toString())
        return Compilation(packs, problems, reports)
    }

    internal fun load(
        title: TitleSource,
        path: Path,
    ): Outcome<ScriptBytes> {
        val name = title.titleDir.relativize(path).invariantSeparatorsPathString
        val error =
            Problem(
                ProblemCode.SEMANTIC_SCRIPT_MISSING,
                Severity.ERROR,
                "Cannot read script",
                SourceRef(name, FIRST_LINE),
            )
        if (path !in title.scripts || !Files.isRegularFile(path, NOFOLLOW_LINKS)) return Outcome.Err(listOf(error))
        return try {
            Outcome.Ok(ScriptBytes(name, Files.readAllBytes(path)))
        } catch (_: IOException) {
            Outcome.Err(listOf(error))
        }
    }
}
