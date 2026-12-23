package studio.script.compiler.parse

import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lex.RawLine

public data class RawBranch(
    val name: String,
    val desc: String,
    val expr: FlagExpr,
    val line: Int,
)

/** One register per episode. Invalid opens consume their own END during error recovery. */
public class BranchParser(
    private val file: String,
) {
    private var active: RawBranch? = null
    private var rejected = NONE

    public val current: String? get() = active?.name

    public fun open(line: RawLine.BranchOpen): Outcome<RawBranch> {
        val ref = SourceRef(file, line.line)
        if (active != null || rejected > NONE) {
            rejected++
            return parseFailure(ProblemCode.PARSE_BRANCH_NESTED, ref, "End the current branch before starting another")
        }
        val name = line.text.substringBefore('|').trim()
        val desc = line.text.substringAfter('|', "").trim()
        if ('|' !in line.text) {
            rejected++
            return parseFailure(ProblemCode.PARSE_FLAG_EXPR, ref, "Expected % IF expression | description")
        }
        return when (val result = FlagExpr.parse(name)) {
            is Outcome.Err -> {
                rejected++
                Outcome.Err(result.problems.map { it.copy(ref = ref) })
            }

            is Outcome.Ok -> {
                val branch = RawBranch(name, desc, result.value, line.line)
                active = branch
                Outcome.Ok(branch)
            }
        }
    }

    public fun close(line: RawLine.BranchClose): Outcome<String?> {
        if (rejected > NONE) {
            rejected--
            return Outcome.Ok(null)
        }
        val previous =
            active ?: return parseFailure(
                ProblemCode.PARSE_BRANCH_STRAY,
                SourceRef(file, line.line),
                "Remove the unmatched % END",
            )
        active = null
        return Outcome.Ok(previous.name)
    }

    public fun finish(): Outcome<Unit> {
        val previous = active ?: return Outcome.Ok(Unit)
        return parseFailure(
            ProblemCode.PARSE_BRANCH_UNCLOSED,
            SourceRef(file, previous.line),
            "Close this branch with % END",
        )
    }

    private companion object {
        const val NONE = 0
    }
}
