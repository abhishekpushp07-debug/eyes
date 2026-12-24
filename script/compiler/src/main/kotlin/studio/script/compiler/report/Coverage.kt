package studio.script.compiler.report

import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Overrides
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.Vocab
import studio.script.model.ir.Presentation

public data class Coverage(
    val episode: Int,
    val choices: Int,
    val targets: Int,
    val pins: Int,
    val assets: Int,
) {
    public companion object {
        public fun measure(tree: SeasonTree): List<Coverage> =
            tree.episodes.map { Inventory(it, tree.vocab).coverage() }

        public fun markdown(tree: SeasonTree): String =
            buildString {
                appendLine("# Binding coverage")
                tree.episodes.forEach { episode ->
                    val inventory = Inventory(episode, tree.vocab)
                    val row = inventory.coverage()
                    appendLine("## Episode " + row.episode)
                    appendLine(
                        "Choices " + row.choices + "%, targets " + row.targets + "%, pins " + row.pins +
                            "%, assets " + row.assets + "%",
                    )
                    for ((label, metric) in inventory.metrics) {
                        metric.missing.forEach { appendLine("- Level 0 line " + it.line + " (" + label + ")") }
                    }
                }
            }
    }
}

private class Metric(
    val refs: List<SourceRef>,
    included: (SourceRef) -> Boolean,
) {
    val missing = refs.filterNot(included)
    val percent: Int get() = if (refs.isEmpty()) NONE else (refs.size - missing.size) * FULL / refs.size

    private companion object {
        const val NONE = 0
        const val FULL = 100
    }
}

/** Include inferred tools in the denominator even when only some choices have been bound. */
private class Inventory(
    episode: SeasonEpisode,
    vocab: Vocab,
) {
    private val number = episode.number
    private val bound: Overrides = episode.bindings.overrides
    private val list = episode.ast?.items.orEmpty()
    private val choices = list.filterIsInstance<Item.Choice>()
    private val pins = list.filterIsInstance<Item.Pin>().map { it.ref }
    private val options = choices.filter { needsTargets(it, vocab) }.flatMap { it.options }.map { it.ref }
    private val pictures =
        episode.media.filterValues {
            it.media.any { tag -> tag is Media.Photo || tag is Media.Scan || tag is Media.Screenshot }
        }
    private val presentations =
        Metric(choices.map { it.ref }) { ref ->
            val choice = bound.choices[ref]
            val tool = choice?.let { it.block["tool"] ?: vocab.toolFor(it.item.prompt) }
            choice?.present != null && (tool != "compare" || choice.block["form"] != null)
        }
    private val targets = Metric(options) { it in bound.targets }
    private val sources = Metric(pins) { bound.pins[it]?.source != null }
    private val assets = Metric(pictures.keys.toList() + pins) { it in bound.art || bound.pins[it]?.card != null }
    val metrics = mapOf("presentation" to presentations, "target" to targets, "source" to sources, "asset" to assets)

    fun coverage() = Coverage(number, presentations.percent, targets.percent, sources.percent, assets.percent)

    private fun needsTargets(
        choice: Item.Choice,
        vocab: Vocab,
    ): Boolean =
        when (bound.choices[choice.ref]?.present) {
            Presentation.TOOL, Presentation.ACTION -> true
            null -> vocab.toolFor(choice.prompt) != null
            else -> false
        }
}
