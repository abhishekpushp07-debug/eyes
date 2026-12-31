package studio.script.compiler.check

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import java.nio.file.Files

/**
 * A rule that had to stop counting says so in one voice: a warning in a draft, and a release waits for it. [ask] is the
 * question the writer answers himself, and yes means that all is well. `# MEANT: why` above the line says so for good.
 */
internal fun notChecked(
    ref: SourceRef,
    ask: String,
): Problem {
    val message = "Not checked: more roads lead here than the studio can follow."
    val answer = "$message $ask If so, write '# MEANT: why' above it."
    return Problem(ProblemCode.STORY_NOT_CHECKED, Severity.WARNING, answer, ref)
}

/** The same for roads that nobody could walk to their end. */
internal fun Outcome.Err.unproven(
    ref: SourceRef,
    ask: String,
): List<Problem> = problems.map { if (it.code == ProblemCode.STORY_NOT_CHECKED) notChecked(ref, ask) else it }

/** The lines that the writer has answered for himself, in a chapter or in any table beside it. */
internal class Answered(
    private val input: SeasonInput,
) {
    private val files = mutableMapOf<String, List<String>>()

    /** The notes that stand together right above a line belong to it. */
    fun has(problem: Problem): Boolean {
        val ref = problem.ref ?: return false
        if (problem.code != ProblemCode.STORY_NOT_CHECKED || problem.severity == Severity.ERROR) return false
        val lines = files.getOrPut(ref.file) { read(ref.file) }
        return lines.take(ref.line.dec()).takeLastWhile { it.trimStart().startsWith("#") }.any(MEANS::containsMatchIn)
    }

    /** A table beside a chapter is named without its season. */
    private fun read(file: String): List<String> {
        val root = input.source.titleDir
        val places = listOf(root.resolve(file), root.resolve("seasons/${input.tree.season.id.value}/$file"))
        return places.firstOrNull(Files::isRegularFile)?.let(Files::readAllLines).orEmpty()
    }

    private companion object {
        val MEANS = Regex("""^\s*#\s*MEANT:\s*\S""")
    }
}
