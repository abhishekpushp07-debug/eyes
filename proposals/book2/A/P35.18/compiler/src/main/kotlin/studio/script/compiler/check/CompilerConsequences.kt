package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.check.DeadConsequence.Block
import studio.script.compiler.check.DeadConsequence.Choice
import studio.script.compiler.check.DeadConsequence.Kind
import studio.script.compiler.check.DeadConsequence.Option
import studio.script.compiler.check.DeadConsequence.Site
import studio.script.compiler.report.DecisionLedger
import studio.script.compiler.report.DecisionLedger.Setter
import studio.script.compiler.resolve.BranchBlocks
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.resolve.ThreadTable
import studio.script.model.MeterDef
import studio.script.model.ThreadKind

/** Pass the same resolved thread table as Lowering. Omitting it retains the pre-lowering AST review. */
internal fun DeadConsequence.inspectCompiler(
    episodes: List<EpisodeAst>,
    meters: List<MeterDef>,
    contexts: Map<SourceRef, Context>,
    threads: ThreadTable? = null,
): DeadConsequence.Review {
    if (threads != null) {
        require(threads.problems.none { it.severity == Severity.ERROR }) { "Resolve thread errors before review" }
        require(threads.threads.all { (id, thread) -> id == thread.id }) { "Mismatched thread identifiers" }
    }
    val ledger = DecisionLedger.build(episodes, meters)
    require(ledger.problems.none { it.severity == Severity.ERROR }) { "Resolve decision errors before review" }
    val setters = mutableMapOf<Setter, MutableSet<String>>()
    val reads = mutableMapOf<Site, MutableMap<String, Boolean>>()
    for ((id, row) in ledger.flags) {
        for (setter in row.setters) setters.getOrPut(setter) { mutableSetOf() }.add(id.value)
        for (read in row.reads) {
            val terms = reads.getOrPut(Site(read.episode, read.line)) { mutableMapOf() }
            require(terms.put(id.value, read.negated) == null)
        }
    }
    val registry = FlagRegistry.build(episodes, meters)
    val choices = mutableListOf<Choice>()
    val blocks = mutableListOf<Block>()
    for (episode in episodes) {
        val number = episode.number
        val items = episode.items
        require(items.zipWithNext().all { (a, b) -> a.ref.line < b.ref.line })
        for (choice in items.filterIsInstance<Item.Choice>()) {
            val prompt = Site(number, choice.ref.line)
            val options = choice.options.mapIndexed { index, option ->
                val site = Site(number, option.ref.line, index + 1)
                val key = Setter(number, prompt.line, site.line, site.option)
                Option(site, setters.remove(key).orEmpty())
            }
            choices += Choice(prompt, options)
        }
        val ranges = BranchBlocks.build(episode, registry).blocks
        require(items.count { it is Item.BranchOpen || it is Item.BranchClose } == ranges.size * 2)
        val identities = mutableMapOf<Pair<Context, Item>, String>()
        for (range in ranges) {
            val open = items[range.firstItem - 1].ref
            val close = items[range.lastItem + 1].ref
            val site = Site(number, open.line)
            val terms = requireNotNull(reads.remove(site))
            require(terms.size == range.expr.flags.size)
            val body = items.subList(range.firstItem, range.lastItem + 1).map { item ->
                // Intern structural values, never concatenated fields or a hash alone.
                val context = contexts.getValue(item.ref)
                val key = context to item.foldedIdentity()
                val identity = identities.getOrPut(key) { identities.size.toString() }
                when (item) {
                    is Item.Message -> {
                        // Lowering.message drops archive messages, but still emits inferred chats without a heading.
                        val id = (context as? Context.InThread)?.id
                        val kind = if (threads?.threads?.get(id)?.kind == ThreadKind.ARCHIVE) Kind.NOTE else Kind.TEXT
                        DeadConsequence.Item(kind, identity, item.text)
                    }
                    is Item.Notif -> DeadConsequence.Item(Kind.TEXT, identity, item.text)
                    is Item.Note, is Item.ThreadSwitch -> DeadConsequence.Item(Kind.NOTE, identity)
                    else -> DeadConsequence.Item(Kind.CUE, identity)
                }
            }
            blocks += Block(site, close.line, contexts.getValue(open).toString(), terms, body)
        }
    }
    require(setters.isEmpty() && reads.isEmpty())
    return inspect(blocks, choices, Fold::normalize)
}

private val neutral = SourceRef("", 1)

// A symbol can be the whole choice field. Preserve it only when no search key survives.
private fun choiceField(text: String): String = Fold.normalize(text).ifEmpty { text.trim() }

private fun Item.foldedIdentity(): Item = when (this) {
    is Item.Message -> copy(text = "", ref = neutral)
    is Item.Notif -> copy(text = "", ref = neutral)
    is Item.Event -> copy(text = Fold.normalize(text), ref = neutral)
    is Item.Note -> copy(text = Fold.normalize(text), ref = neutral)
    is Item.ThreadSwitch -> copy(ref = neutral)
    is Item.Pin -> copy(title = Fold.normalize(title), description = Fold.normalize(description), ref = neutral)
    is Item.LedgerLine -> copy(text = Fold.normalize(text), answers = answers.map(Fold::normalize), ref = neutral)
    is Item.Choice -> copy(
        prompt = choiceField(prompt),
        options = options.map {
            it.copy(label = choiceField(it.label), outcome = choiceField(it.outcome), ref = neutral)
        },
        ref = neutral,
    )
    is Item.BranchOpen, is Item.BranchClose -> error("Nested branch")
}
