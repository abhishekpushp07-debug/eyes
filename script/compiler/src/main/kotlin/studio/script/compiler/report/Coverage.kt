package studio.script.compiler.report

import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Presentation

public data class Coverage(
    val episode: Int,
    val choices: Int,
    val targets: Int,
    val pins: Int,
    val assets: Int,
) {
    public companion object {
        private const val FULL = 100

        public fun measure(tree: SeasonTree): List<Coverage> = tree.episodes.map(::measureEpisode)

        private fun measureEpisode(episode: SeasonEpisode): Coverage {
            val bound = episode.bindings.overrides
            val list = episode.ast?.items.orEmpty()
            val choices = list.filterIsInstance<Item.Choice>()
            val pins = list.filterIsInstance<Item.Pin>()
            val kinds = setOf(Presentation.TOOL, Presentation.ACTION)
            val options = choices.filter { bound.choices[it.ref]?.present in kinds }.flatMap { it.options }
            val pictures =
                episode.media.filterValues {
                    it.media.any { tag ->
                        tag is Media.Photo || tag is Media.Scan ||
                            tag is Media.Screenshot
                    }
                }
            val assets = pictures.keys + pins.map { it.ref }
            return Coverage(
                episode.number,
                percent(choices.count { bound.choices[it.ref]?.present != null }, choices.size),
                percent(options.count { it.ref in bound.targets }, options.size),
                percent(pins.count { bound.pins[it.ref]?.source != null }, pins.size),
                percent(assets.count { it in bound.art || bound.pins[it]?.card != null }, assets.size),
            )
        }

        private fun percent(
            n: Int,
            total: Int,
        ): Int = if (total == 0) 0 else n * FULL / total

        public fun markdown(tree: SeasonTree): String =
            buildString {
                appendLine("# Binding coverage")
                val rows = measure(tree)
                tree.episodes.forEachIndexed { index, episode ->
                    val row = rows[index]
                    val data = episode.bindings.overrides
                    appendLine("## Episode " + row.episode)
                    appendLine(
                        "Choices " + row.choices + "%, targets " + row.targets + "%, pins " + row.pins + "%, assets " +
                            row.assets +
                            "%",
                    )
                    episode.ast?.items.orEmpty().forEach { item ->
                        val missing =
                            when (item) {
                                is Item.Choice -> {
                                    data.choices[item.ref]?.present == null
                                }

                                is Item.Pin -> {
                                    data.pins[item.ref]?.source == null || data.pins[item.ref]?.card == null
                                }

                                is Item.Message -> {
                                    episode.media[item.ref]?.media?.any { it is Media.Photo } == true &&
                                        item.ref !in data.art
                                }

                                else -> {
                                    false
                                }
                            }
                        if (missing) appendLine("- Level 0 line " + item.ref.line)
                    }
                }
            }
    }
}
