package studio.engine.field

import studio.engine.vm.Execution
import studio.engine.vm.Input
import studio.engine.vm.pick
import studio.engine.world.save
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTable
import studio.script.model.story.Order
import studio.script.model.story.play

/** The scene that this question plays, or null for any other question. */
internal fun EpisodePack.fieldScene(interaction: Int): FieldScene? =
    FieldTable.TABLE
        .of(this)
        ?.scenes
        ?.get(interaction)

/** The first option whose own order ends as this one does. Null when this is no order of the scene. */
internal fun EpisodePack.fieldOption(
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
internal fun EpisodePack.fieldSilence(interaction: Int): Int? = fieldOption(interaction, NOBODY)

/** The number of an option stays what it is in every other question. */
internal fun EpisodePack.takesOrder(input: Input.Submit): Boolean =
    input.target !is Target.Pick && fieldScene(input.interaction) != null

/** The order itself is kept: a later chapter may ask who stood where. A broken one is refused and is no miss. */
internal fun Execution.give(input: Input.Submit): String? {
    val option = pack.fieldOption(input.interaction, input.target) ?: return "This is no order of the scene"
    val picture = bestPicture(input)
    val issue = pick(Input.Choose(input.interaction, option), input.target)
    if (issue == null && picture != null) world = world.copy(inventory = world.inventory.save(picture))
    return issue
}

/** The words of an order one after the other, as the compact history of a finished episode keeps them. */
internal fun Target.Sequence.orderWords(): List<String> =
    Order
        .of(this)
        ?.moves
        .orEmpty()
        .flatMap { listOf(it.at, it.what) }

internal fun List<String>.wordsOrder(): Target = Order(chunked(MOVE) { (at, what) -> Order.Move(at, what) }).target()

private const val MOVE = 2
private val NOBODY = Order(emptyList()).target()
