package studio.script.compiler.parse

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.lex.RawLine

public enum class OptionKind { OK, X, PIN }

public enum class OptionResult { RIGHT, WRONG, PARTIAL }

// The six option fields in the reference tree and their physical line.
@Suppress("LongParameterList")
public data class RawOption(
    val kind: OptionKind,
    val pins: List<String>,
    val result: OptionResult,
    val label: String,
    val outcome: String,
    val flags: List<String>,
    val line: Int,
)

public object OptionParser {
    private const val ARROW = " => "
    private val flag = Regex("""\{([A-Z0-9_+-]+)}""")
    private val pin = Regex("""pin +([^\s/\]]+(?:/[^\s/\]]+)*)(?: +([x~]))?""")

    public fun parse(
        line: RawLine.Option,
        file: String,
        followsPrompt: Boolean,
    ): Outcome<RawOption> {
        val ref = SourceRef(file, line.line)
        if (!followsPrompt) {
            return parseFailure(ProblemCode.PARSE_OPTION_ORPHAN, ref, "Place options immediately after a prompt")
        }
        val tag =
            tag(line.text.substringBefore(']', missingDelimiterValue = ""))
                ?: return parseFailure(
                    ProblemCode.PARSE_OPTION,
                    ref,
                    "Expected [ok], [x] or [pin ids] with optional x or ~",
                )
        // Keep the gap after the tag and restore the trailing gap the lexer trimmed from a bare arrow.
        val content = line.text.substringAfter(']') + " "
        val label = content.substringBefore(ARROW).trim()
        val outcome = content.substringAfter(ARROW, missingDelimiterValue = "")
        val flags = flag.findAll(outcome).map { it.groupValues.last() }.toList()
        val text = outcome.replace(flag, "").trim()
        val option = RawOption(tag.kind, tag.pins, tag.result, label, text, flags, line.line)
        val (code, detail) =
            when {
                label.isEmpty() -> ProblemCode.PARSE_OPTION_LABEL_EMPTY to "Give the answer a label."
                "=>" in label || '{' in label || '}' in label -> ProblemCode.PARSE_OPTION to "Remove arrows or braces."
                else -> return Outcome.Ok(option)
            }
        return Outcome.Ok(option, listOf(Problem(code, Severity.WARNING, detail, ref)))
    }

    private data class Tag(
        val kind: OptionKind,
        val pins: List<String>,
        val result: OptionResult,
    )

    private fun tag(value: String): Tag? {
        if (value == "ok") return Tag(OptionKind.OK, emptyList(), OptionResult.RIGHT)
        if (value == "x") return Tag(OptionKind.X, emptyList(), OptionResult.WRONG)
        val (ids, modifier) = pin.matchEntire(value)?.destructured ?: return null
        val result =
            when (modifier) {
                "x" -> OptionResult.WRONG
                "~" -> OptionResult.PARTIAL
                else -> OptionResult.RIGHT
            }
        return Tag(OptionKind.PIN, ids.split('/'), result)
    }
}
