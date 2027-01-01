package studio.script.compiler.bind

import studio.script.compiler.resolve.Context.InThread
import studio.script.compiler.ast.Item as AstItem
import studio.script.compiler.ast.Item.Choice
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.Fold
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.model.ir.Details
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** One validated choice. Resolve anchors against the full timeline before encoding an answer. */
internal class ReadingBinding private constructor(
    private val resolve: (String) -> Item?,
    private val byMessage: Map<Pair<String, String>, List<Displayed>>,
    private val idCounts: Map<Target.Message, Int>,
) {
    constructor(resolve: (String) -> Item?, displayed: List<Displayed> = emptyList()) : this(
        resolve,
        displayed.groupBy { it.thread to Fold.normalize(it.text) },
        displayed.groupingBy { it.id }.eachCount(),
    )

    /** Complete message and system-line inventory, including non-answerable display collisions. */
    data class Entry(
        val thread: ThreadId,
        val text: String,
        val clock: StoryClock?,
        val systemEvent: Boolean = false,
        val beforeOnEveryPath: Boolean = false,
        val hasPanel: Boolean = false,
    )

    companion object {
        private val comparisonFields = setOf("compare", "form", "earlier", "later", "tapOn", "reference", "kinds")
        private val readingForms = setOf("phrase", "set", "nothing", "details", "event")

        private fun isReading(target: String) = target.substringBefore('(').trim() in readingForms

        private fun resolveOptions(choice: Choice, overrides: List<Override>): Outcome<List<Option>> {
            val seen = mutableSetOf<Int>()
            val options = mutableListOf<Option>()
            for (row in overrides) {
                val index = row.at.takeIf { it.isNotBlank() }?.let { prefix ->
                    choice.options.indices.singleOrNull { choice.options[it].label.startsWith(prefix) }
                }
                if (index == null || !seen.add(index)) {
                    val ref = index?.let { choice.options[it].ref } ?: choice.ref
                    val issue = "BIND_OPTION_NOT_FOUND at ${ref.file} line ${ref.line}"
                    val problem = invalid(row.atRef ?: row.binding, issue, ProblemCode.BIND_OPTION_NOT_FOUND)
                    return Outcome.Err(listOf(problem))
                }
                row.targets?.let { options.add(Option(index, it, row.binding, row.targetRefs)) }
            }
            return Outcome.Ok(options)
        }

        // InteractionBinding reports option errors against the enclosing choice header.
        private fun readInteraction(
            anchors: Anchors,
            block: BindingBlock,
            index: Int,
            lines: Map<String, Int>,
        ): Outcome<InteractionBinding> {
            val parsed = InteractionBinding.read(anchors, block)
            if (parsed !is Outcome.Err || parsed.problems.singleOrNull()?.code != ProblemCode.BIND_OPTION_NOT_FOUND) {
                return parsed
            }
            val rows = decode(block, index, lines)
            if (rows.none { row -> row.targets.orEmpty().any(::isReading) }) return parsed
            val item = anchors.choice(block).getOrNull() as? Choice ?: return parsed
            val resolved = resolveOptions(item, rows)
            return if (resolved is Outcome.Err) resolved else parsed
        }

        /** Use the question's AST position even when the binding tables are out of order. */
        fun readEpisode(
            file: BindingFile,
            anchors: Anchors,
            documents: List<DocBinding>,
            panels: Set<SourceRef>,
            facts: (Choice) -> List<Item>,
        ): Outcome<List<Bound>> {
            val items = anchors.items
            val contexts = buildMap {
                for ((index, item) in items.withIndex()) {
                    if (item !is AstItem.Message && item !is AstItem.Event) continue
                    val thread = anchors.tree.resolved.contexts[item.ref] as? InThread ?: continue
                    put(index, Context(thread.id, item.ref in panels))
                }
            }
            return dispatch(file, anchors, documents) { choice ->
                timeline(items, items.indexOfFirst { it === choice }, contexts, facts(choice))
            }
        }

        /** Keep physical indices through validation. Build timeline facts only for reading choices. */
        fun readChoices(
            file: BindingFile,
            anchors: Anchors,
            documents: List<DocBinding>,
            inventory: (Choice) -> ReadingBinding,
        ): Outcome<List<Bound>> = dispatch(file, anchors, documents) { Outcome.Ok(inventory(it)) }

        private fun dispatch(
            file: BindingFile,
            anchors: Anchors,
            documents: List<DocBinding>,
            inventory: (Choice) -> Outcome<ReadingBinding>,
        ): Outcome<List<Bound>> {
            val parser = TargetBinding(anchors, file)
            val clocks = ClockBinding(anchors, documents)
            val results = mutableListOf<Bound>()
            val errors = mutableListOf<Problem>()
            val warnings = mutableListOf<Problem>()
            val seen = mutableSetOf<SourceRef>()
            file.blocks("choice").forEachIndexed { index, block ->
                val result = readInteraction(anchors, block, index, file.lines).flatMap { choice ->
                    if (!seen.add(choice.item.ref)) {
                        val issue = invalid(block.ref, "Duplicate choice binding", ProblemCode.BIND_DUPLICATE_KEY)
                        return@flatMap Outcome.Err(listOf(issue))
                    }
                    val reading = choice.options.values.any { option ->
                        option.targets.any(::isReading)
                    }
                    if (!reading) {
                        return@flatMap clocks.resolve(choice, parser).map { checked ->
                            val targets = checked.targets.filterValues { it.isNotEmpty() }
                            Bound(checked.choice, targets.mapKeys { choice.item.options[it.key].ref })
                        }
                    }
                    val tool = block["tool"] ?: anchors.tree.vocab.toolFor(choice.item.prompt)
                    if (tool == "compare" || block.data.keys.any { it in comparisonFields } ||
                        block["artifact"] != null || block.children("claim").isNotEmpty()
                    ) {
                        return@flatMap Outcome.Err(listOf(invalid(block.ref, "Incompatible reading and tool bindings")))
                    }
                    val rows = decode(block, index, file.lines)
                    inventory(choice.item).flatMap { binding ->
                        binding.withPins(anchors.tree.pins.pins.keys).bySource(choice.item, rows, tool, null)
                    }.map { Bound(choice, it) }
                }
                when (result) {
                    is Outcome.Err -> errors.addAll(result.problems)
                    is Outcome.Ok -> {
                        results.add(result.value)
                        warnings.addAll(result.warnings)
                    }
                }
            }
            return if (errors.isEmpty()) Outcome.Ok(results, warnings) else Outcome.Err(errors)
        }

        /** Keep every table, including choices without overrides, in physical binding order. */
        fun decode(file: BindingFile): List<List<Override>> =
            file.blocks("choice").mapIndexed { index, block -> decode(block, index, file.lines) }

        private fun decode(block: BindingBlock, choiceIndex: Int, lines: Map<String, Int>): List<Override> =
            block.children("option").mapIndexed { index, child ->
                val path = "choice[$choiceIndex].option[$index]"
                val targets = if ("targets" in child.data) child.strings("targets") else null
                val row = lines[path] ?: child.ref.line
                val at = SourceRef(child.ref.file, lines["$path.at"] ?: row)
                val binding = if (targets == null) at else SourceRef(child.ref.file, lines["$path.targets"] ?: row)
                val refs = targets.orEmpty().indices.map { i ->
                    lines["$path.targets[$i]"]?.let { SourceRef(child.ref.file, it) } ?: binding
                }
                Override(child["at"].orEmpty(), targets, binding, at, refs)
            }

        private val message = Regex("""message\(\s*([^,]+),\s*(?:(\d{1,2}[.:]\d\d),\s*)?"([^"]+)"\s*\)""")
        private val event = Regex("""event\(\s*([^,]+),\s*"([^"]+)"\s*\)""")

        private val anchor = Regex("""(file|app|pin|line)\(\s*([^\s(),"]+)\s*(?:,\s*([1-9][0-9]*)\s*)?\)""")

        /** Resolved compiler context keyed by physical AST position, never by label or display text. */
        fun bindAt(
            items: List<AstItem>,
            question: Int,
            contexts: Map<Int, Context>,
            facts: List<Item>,
            overrides: List<Override>,
            tool: String?,
            inferredTool: String?,
        ): Outcome<Map<Int, List<Target>>> {
            return timeline(items, question, contexts, facts).flatMap {
                it.bindChoice(items[question] as Choice, overrides, tool, inferredTool)
            }
        }

        private fun timeline(
            items: List<AstItem>,
            question: Int,
            contexts: Map<Int, Context>,
            facts: List<Item>,
        ): Outcome<ReadingBinding> {
            val choice = items.getOrNull(question) as? Choice
            fun invalid(reason: String, ref: SourceRef?): Outcome.Err =
                Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, reason, ref)))
            if (choice == null) return invalid("Expected a choice", items.getOrNull(question)?.ref)

            // A closed conditional can be skipped, even when a later branch repeats its flag expression.
            val open = ArrayDeque<Int>()
            val enclosing = mutableSetOf<Int>()
            val scopes = mutableMapOf<Int, Int?>()
            for ((index, item) in items.withIndex()) {
                when (item) {
                    is AstItem.BranchOpen -> open.addLast(index)
                    is AstItem.BranchClose -> if (open.removeLastOrNull() == null) {
                        return invalid("Unexpected branch close", item.ref)
                    }
                    is Choice -> if (index == question) enclosing.addAll(open)
                    is AstItem.Message, is AstItem.Event -> scopes[index] = open.lastOrNull()
                    else -> Unit
                }
            }
            if (open.isNotEmpty()) return invalid("Unclosed branch", items[open.last()].ref)
            val entries = scopes.map { (index, scope) ->
                val item = items[index]
                val context = contexts[index] ?: return invalid("Missing timeline context", item.ref)
                val before = index < question && (scope == null || scope in enclosing)
                if (item is AstItem.Message) {
                    val clock = StoryClock.parse(item.time).getOrNull() ?: return invalid("Invalid time", item.ref)
                    Entry(context.thread, item.text, clock, beforeOnEveryPath = before, hasPanel = context.hasPanel)
                } else {
                    Entry(context.thread, (item as AstItem.Event).text, null, systemEvent = true)
                }
            }
            return Outcome.Ok(fromDirectory(entries, facts))
        }

        /** Index resolved facts once. A repeated directory ID must never select an arbitrary row. */
        fun fromDirectory(entries: List<Entry>, facts: List<Item>): ReadingBinding {
            val directory = facts.groupBy { it.id }
            return fromTimeline(entries) { raw ->
                val (kind, name, number) = anchor.matchEntire(raw)?.destructured ?: return@fromTimeline null
                if ((kind == "line") != number.isNotEmpty()) return@fromTimeline null
                val key = when (kind) {
                    "file" -> Target.File(AssetId(name))
                    "app" -> Target.App(AppId(name))
                    "pin" -> Target.Pin(PinId(name))
                    "line" -> Target.Line(AssetId(name), number.toIntOrNull() ?: return@fromTimeline null)
                    else -> return@fromTimeline null
                }
                directory[key]?.singleOrNull()
            }
        }

        /** Use the pinned anchor's literal prefix rule, then the model's full folded message key. */
        fun fromTimeline(entries: List<Entry>, directory: (String) -> Item?): ReadingBinding {
            val rows = entries.map { row ->
                Displayed(row.thread.value, row.text, Target.Message(row.thread, Fold.normalize(row.text)))
            }
            val byThread = entries.indices.groupBy { entries[it].thread.value }
            val snapshot = entries.toList()
            fun resolve(raw: String): Item? {
                val system = raw.startsWith("event(")
                if (!system && !raw.startsWith("message(")) {
                    return directory(raw)?.takeUnless { it.id is Target.Message || it.systemEvent }
                }
                val values = (if (system) event else message).matchEntire(raw)?.groupValues ?: return null
                val thread = values[1].trim()
                val prefix = values.last()
                if (thread.isBlank() || Fold.normalize(prefix).isBlank()) return null
                val clock = if (system || values[2].isEmpty()) null else {
                    StoryClock.parse(values[2]).getOrNull() ?: return null
                }
                val index = byThread[thread]?.singleOrNull { i ->
                    val row = snapshot[i]
                    row.systemEvent == system && (clock == null || row.clock == clock) && row.text.startsWith(prefix)
                } ?: return null
                val row = snapshot[index]
                return Item(rows[index].id, row.text, row.beforeOnEveryPath, row.hasPanel, system)
            }
            return ReadingBinding(::resolve, rows)
        }
    }

    data class Context(val thread: ThreadId, val hasPanel: Boolean = false)

    data class Displayed(val thread: String, val text: String, val id: Target.Message)

    // A directory may outlive the season that supplied it. Check the resolved ID at the original target line.
    private fun withPins(known: Set<PinId>): ReadingBinding {
        fun checked(raw: String): Item? {
            val item = resolve(raw) ?: return null
            val pin = item.id as? Target.Pin
            if (pin == null && raw.substringBefore('(').trim() != "pin") return item
            val (kind, name, number) = anchor.matchEntire(raw)?.destructured ?: return null
            if (kind != "pin" || number.isNotEmpty() || pin == null || pin.id.value != name) return null
            return item.takeIf { pin.id in known }
        }
        return ReadingBinding(::checked, byMessage, idCounts)
    }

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

    data class Option(
        val index: Int,
        val targets: List<String>,
        val binding: SourceRef,
        val targetRefs: List<SourceRef> = emptyList(),
    )

    data class Override(
        val at: String,
        val targets: List<String>?,
        val binding: SourceRef,
        val atRef: SourceRef? = null,
        val targetRefs: List<SourceRef> = emptyList(),
    )

    /** Check every prefix, including speech-only options. Missing targets retain the fallback. */
    fun bindChoice(
        choice: Choice,
        overrides: List<Override>,
        tool: String?,
        inferredTool: String?,
    ): Outcome<Map<Int, List<Target>>> {
        val options = when (val resolved = resolveOptions(choice, overrides)) {
            is Outcome.Err -> return resolved
            is Outcome.Ok -> resolved.value
        }
        val inherited = mutableMapOf<Target.Pin, Int>()
        val replaced = options.mapTo(mutableSetOf()) { it.index }
        for ((index, option) in choice.options.withIndex()) {
            if (index in replaced) continue
            for (pin in option.pins) {
                val prior = inherited.put(Target.Pin(pin), index)
                if (prior != null && prior != index) {
                    return Input(index, "", option.ref, option.ref).fail("BIND_TARGET_SHARED")
                }
            }
        }
        return bindChoice(options, choice.options.map { it.ref }, tool, inferredTool, inherited)
    }

    data class Bound(val choice: InteractionBinding, val targets: Map<SourceRef, List<Target>>)

    /** Keep empty overrides and omit inherited answers when constructing Overrides.targets. */
    fun bySource(
        choice: Choice,
        overrides: List<Override>,
        tool: String?,
        inferredTool: String?,
    ): Outcome<Map<SourceRef, List<Target>>> {
        val seen = mutableSetOf<SourceRef>()
        for (option in choice.options) {
            if (!seen.add(option.ref)) {
                return Outcome.Err(listOf(Problem(
                    ProblemCode.BIND_INVALID, Severity.ERROR, "Duplicate option source", option.ref,
                )))
            }
        }
        return bindChoice(choice, overrides, tool, inferredTool).map { bound ->
            bound.mapKeys { (index, _) -> choice.options[index].ref }
        }
    }

    /** Supply all decoded overrides and the ordered script option refs, including unbound options. */
    fun bindChoice(
        options: List<Option>,
        script: List<SourceRef>,
        tool: String?,
        inferredTool: String?,
        inherited: Map<Target.Pin, Int> = emptyMap(),
    ): Outcome<Map<Int, List<Target>>> {
        val seen = mutableSetOf<Int>()
        val inputs = mutableListOf<Input>()
        for (option in options) {
            val index = option.index
            val ref = script.getOrNull(index)
            if (ref == null || !seen.add(index)) {
                return Input(index, "", option.binding, ref ?: option.binding).fail("BIND_READING_OPTION")
            }
            option.targets.forEachIndexed { i, target ->
                inputs.add(Input(index, target, option.targetRefs.getOrNull(i) ?: option.binding, ref))
            }
        }
        return bind(inputs, inherited).flatMap { bound ->
            if ((tool ?: inferredTool) == "cross") {
                val gathered = bound.values.any { targets -> targets.any { it is SetOf || it == EmptyAnswer } }
                val mixed = inputs.firstOrNull { it.expression.trim().substringBefore('(') !in setOf("nothing", "set") }
                if (gathered && mixed != null) return@flatMap mixed.fail("BIND_CROSS_MIXED")
                if (gathered && inherited.isNotEmpty()) {
                    val index = inherited.values.first()
                    return@flatMap inputs.first().copy(script = script[index]).fail("BIND_CROSS_MIXED")
                }
            }
            Outcome.Ok(seen.associateWith { bound[it].orEmpty() })
        }
    }

    /** One invocation per choice. An invalid entry never returns partially accepted answers. */
    fun bind(
        inputs: List<Input>,
        inherited: Map<Target.Pin, Int> = emptyMap(),
    ): Outcome<Map<Int, List<Target>>> {
        val owners = mutableMapOf<Target, Int>()
        owners.putAll(inherited)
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
                        if (item.systemEvent) return input.fail("BIND_SET_MEMBER", arg)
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
                "message", "file", "line", "pin", "app" -> {
                    val item = resolve(raw) ?: return input.fail("BIND_READING_ITEM")
                    val kind = when (item.id) {
                        is Target.Message -> "message"
                        is Target.File -> "file"
                        is Target.Line -> "line"
                        is Target.Pin -> "pin"
                        is Target.App -> "app"
                        else -> null
                    }
                    if (item.systemEvent || kind != name) return input.fail("BIND_READING_ITEM")
                    messageIssue(raw, item)?.let { return input.fail(it) }
                    answers.add(item.id)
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
