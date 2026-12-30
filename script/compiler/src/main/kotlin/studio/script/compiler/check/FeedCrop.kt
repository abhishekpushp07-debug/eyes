package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.bind.Geometry
import studio.script.compiler.bind.Region
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story

/**
 * A feed cuts a tall or a wide picture to a glance at its middle. A place that the writer marked for the player can lie outside
 * of it. He is told, unless he wants the player to open the post and look at the whole picture.
 */
internal object FeedCrop : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val lines = SeasonLines(input)
        if (lines.feeds.isEmpty()) return emptyList()
        val rows = input.episodes.mapNotNull { it.tables.of(SocialTable.TABLE) }.flatMap { it.value.rows }
        return input.tree.episodes.flatMap { tree ->
            val episode = input.episodes.first { it.pack.header.episode == tree.number }
            val meant = tree.meant().toSet()
            tree.bindings.overrides.art.values.filterNot { it.item.ref in meant }.flatMap { art ->
                val line = episode.place(art.item.ref)?.let(lines::line)?.takeIf(lines::inFeed)
                when (val row = rows.find { it.at == line }) {
                    null, is Post -> line?.let { art.cut("The feed", Post.TALLEST, Post.WIDEST, ASIDE) }
                    is Story -> art.cut("A story", Story.TALLEST, Story.WIDEST, "")
                    else -> null
                }.orEmpty()
            }
        }
    }

    private fun ArtBinding.cut(
        who: String,
        tallest: Float,
        widest: Float,
        aside: String,
    ): List<Problem> {
        val ratio = ArtBinding.ratio(aspect)
        val wide = minOf(WHOLE, widest / ratio)
        val high = minOf(WHOLE, ratio / tallest)
        val seen = Region("", "rect", listOf((WHOLE - wide) / HALF, (WHOLE - high) / HALF, wide, high), null)
        return regions
            .filter { Geometry.common(it, seen) < Geometry.common(it, it) - ROUNDING }
            .map { region ->
                val says = "$who shows only the middle of this picture, and '${region.id}' is not whole in it"
                val advice = "Move it to the middle, or give the picture a shape that stands there whole$aside"
                Problem(ProblemCode.BIND_REGION_BOUNDS, Severity.WARNING, "$says. $advice", block.ref)
            }
    }

    private const val WHOLE = 1.0
    private const val HALF = 2
    private const val ROUNDING = 1e-6
    private const val ASIDE = ". If the player shall open the post for it, write '# MEANT: why' above the post"
}
