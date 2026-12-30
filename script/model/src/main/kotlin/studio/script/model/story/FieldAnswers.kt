package studio.script.model.story

import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target

/** The scene that this question plays, or null for any other question. */
public fun EpisodePack.fieldScene(interaction: Int): FieldScene? =
    FieldTable.TABLE
        .of(this)
        ?.scenes
        ?.get(interaction)

/** The first option whose own order ends as this one does. Null when this is no order of the scene. */
public fun EpisodePack.fieldOption(
    interaction: Int,
    submitted: Target,
): Int? {
    val scene = fieldScene(interaction) ?: return null

    fun end(answer: Target) = Order.of(answer)?.let(scene::play)?.degree
    val end = end(submitted) ?: return null
    val options = interactions[interaction].options
    return options.indices.firstOrNull { index -> options[index].targets.any { end(it) == end } }
}

/** Nobody was sent, nothing was kept. A walk has no such order, so its question says itself what silence means. */
public fun EpisodePack.fieldSilence(interaction: Int): Int? = fieldOption(interaction, NOBODY)

private val NOBODY = Order(emptyList()).target()
