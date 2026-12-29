package studio.script.compiler.bind

import studio.kernel.Fold
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.model.ir.Details
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** One validated choice. Resolve anchors against the full timeline before encoding an answer. */
internal class ReadingBinding(
    private val resolve: (String) -> Item?,
    displayed: List<Displayed> = emptyList(),
) {
    data class Displayed(val thread: String, val text: String, val id: Target.Message)

    private val byMessage = displayed.groupBy { it.thread to Fold.normalize(it.text) }
    private val idCounts = displayed.groupingBy { it.id }.eachCount()

    private fun messageIssue(raw: String?, item: Item): String? {
        if (item.id !is Target.Message) return null
        val thread = item.id.thread.value
        val text = item.text ?: return "BIND_READING_ITEM"
        if (raw != null && (!raw.startsWith("message(") ||
                raw.removePrefix("message(").substringBefore(',').trim() != thread)) return "BIND_READING_ITEM"
        val rows = byMessage[thread to Fold.normalize(text)] ?: return "BIND_READING_ITEM"
        val only = rows.singleOrNull() ?: return "BIND_MESSAGE_AMBIGUOUS"
        if (idCounts[only.id] != 1) return "BIND_MESSAGE_ID_COLLISION"
        return if (only.id == item.id && only.text == text) null else "BIND_READING_ITEM"
    }

    data class Item(
        val id: Target,
        val text: String? = null,
        val beforeOnEveryPath: Boolean = false,
        val hasPanel: Boolean = false,
        val systemEvent: Boolean = false,
    )

    data class Input(val option: Int, val expression: String, val binding: SourceRef, val script: SourceRef)

    /** One invocation per choice. An invalid entry never returns partially accepted answers. */
    fun bind(inputs: List<Input>): Outcome<Map<Int, List<Target>>> {
        val owners = mutableMapOf<Target, Int>()
        val answers = mutableListOf<Target>()
        for (input in inputs) {
            if (input.option < 0) return input.fail("BIND_READING_OPTION")
            val raw = input.expression.trim()
            val name = raw.substringBefore('(')
            val args = arguments(raw) ?: return input.fail("BIND_READING_SYNTAX")
            when (name) {
                "nothing" -> {
                    if (args.isNotEmpty()) return input.fail("BIND_READING_SYNTAX")
                    answers.add(EmptyAnswer)
                }
                "set" -> {
                    val members = linkedSetOf<Target>()
                    for (arg in args) {
                        val item = resolve(arg) ?: return input.fail("BIND_READING_ITEM")
                        when (item.id) {
                            is Target.Message, is Target.File, is Target.Line, is Target.Pin -> Unit
                            else -> return input.fail("BIND_SET_MEMBER", arg)
                        }
                        messageIssue(arg, item)?.let { return input.fail(it, arg) }
                        members.add(item.id)
                    }
                    if (members.size < 2) return input.fail("BIND_SET_TOO_SMALL")
                    answers.add(SetOf(members))
                }
                "phrase" -> {
                    if (args.size != 2) return input.fail("BIND_READING_SYNTAX")
                    val words = quoted(args.last()) ?: return input.fail("BIND_READING_SYNTAX")
                    val item = resolve(args.first()) ?: return input.fail("BIND_READING_ITEM")
                    if (item.id !is Target.Message && item.id !is Target.Line) return input.fail("BIND_PHRASE_SOURCE")
                    messageIssue(args.first(), item)?.let { return input.fail(it, args.first()) }
                    if (!item.beforeOnEveryPath) return input.fail("BIND_PHRASE_UNREACHABLE")
                    val tokens = Fold.tokens(words)
                    if (tokens.isEmpty() || item.text == null) return input.fail("BIND_PHRASE_NOT_IN_TEXT")
                    // Slide by one word so overlapping occurrences are counted.
                    val matches = Fold.tokens(item.text).asSequence().windowed(tokens.size)
                        .filter { it == tokens }.take(2).count()
                    if (matches == 0) return input.fail("BIND_PHRASE_NOT_IN_TEXT")
                    if (matches > 1) return input.fail("BIND_PHRASE_AMBIGUOUS")
                    answers.add(Phrase(item.id, words))
                }
                "details" -> {
                    val arg = args.singleOrNull() ?: return input.fail("BIND_READING_SYNTAX")
                    val item = resolve(arg) ?: return input.fail("BIND_READING_ITEM")
                    if (!item.hasPanel || (item.id !is Target.Message &&
                            item.id !is Target.File && item.id !is Target.App)) {
                        return input.fail("BIND_DETAILS_NO_PANEL")
                    }
                    messageIssue(arg, item)?.let { return input.fail(it, arg) }
                    answers.add(Details(item.id))
                }
                "event" -> {
                    if (args.size != 2 || quoted(args.last()).isNullOrBlank()) return input.fail("BIND_READING_SYNTAX")
                    val item = resolve(raw) ?: return input.fail("BIND_READING_ITEM")
                    if (item.id !is Target.Message || !item.systemEvent) return input.fail("BIND_READING_ITEM")
                    messageIssue(null, item)?.let { return input.fail(it) }
                    answers.add(item.id)
                }
                else -> return input.fail("BIND_READING_SYNTAX")
            }
            val key = answers.last()
            val previous = owners.put(key, input.option)
            if (previous != null && previous != input.option) {
                return input.fail(if (key == EmptyAnswer) "BIND_NOTHING_TWICE" else "BIND_TARGET_SHARED")
            }
        }
        val grouped = inputs.indices.groupBy({ inputs[it].option }, { answers[it] })
        return Outcome.Ok(grouped.mapValues { it.value.distinct() })
    }

    private fun quoted(value: String): String? =
        value.takeIf { it.length >= 2 && it.first() == '"' && it.last() == '"' && it.count { c -> c == '"' } == 2 }
            ?.substring(1, value.lastIndex)

    private fun arguments(raw: String): List<String>? {
        if ('(' !in raw || !raw.endsWith(')')) return null
        val body = raw.substringAfter('(').dropLast(1)
        if (body.isBlank()) return emptyList()
        var start = 0
        var depth = 0
        var quoted = false
        val result = mutableListOf<String>()
        for ((index, c) in body.withIndex()) {
            if (c == '"') quoted = !quoted
            if (quoted) continue
            when (c) {
                '(' -> depth++
                ')' -> if (--depth < 0) return null
                ',' -> if (depth == 0) {
                    result.add(body.substring(start, index).trim())
                    start = index + 1
                }
            }
        }
        if (depth != 0 || quoted) return null
        result.add(body.substring(start).trim())
        return result.takeUnless { it.any(String::isEmpty) }
    }

    private fun Input.fail(issue: String, target: String? = null): Outcome.Err {
        val code = if (issue == "BIND_TARGET_SHARED") ProblemCode.BIND_TARGET_SHARED else ProblemCode.BIND_INVALID
        val detail = target?.let { " for $it" }.orEmpty()
        return Outcome.Err(listOf(Problem(code, Severity.ERROR, "$issue$detail at ${script.file} line ${script.line}", binding)))
    }
}
