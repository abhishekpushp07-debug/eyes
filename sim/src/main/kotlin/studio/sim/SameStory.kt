package studio.sim

import kotlinx.serialization.json.JsonElement
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.vm.declared
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** What moved, by its place in the pack. Never a line of the story: these reports travel. */
internal data class Difference(
    val item: String,
    val what: String,
)

/**
 * A second look may change what is seen, never what happened. Empty when [new] tells the story of [old] with other pictures.
 * An option may gain an answer in the new picture. It keeps the earlier one, because a save remembers what was touched.
 */
internal fun sameStory(
    old: EpisodePack,
    new: EpisodePack,
): List<Difference> =
    buildList {
        if (old.header.run { title to season to episode } != new.header.run { title to season to episode }) {
            add(Difference("episode", "another episode"))
        }
        if (old.header.date != new.header.date) add(Difference("episode", "another day"))
        aligned("beat", old.ops, new.ops) { _, before, after -> beat(before, after) }
        aligned("page", old.pages, new.pages) { _, before, after -> "a page changed".takeIf { before != after } }
        aligned("info page", old.infoPages, new.infoPages) { _, before, after ->
            "a page changed".takeIf { before != after }
        }
        if (old.tables != new.tables) add(Difference("episode", "another table of the story"))
        if (old.places != new.places) add(Difference("episode", "other names of places"))
        aligned("pin", old.pins, new.pins) { _, before, after -> "a pin changed".takeIf { before != after } }
        aligned("question", old.interactions, new.interactions) { index, before, after ->
            question(before, after) ?: price(index, old, new)
        }
        if (old.interactions.size != new.interactions.size) return@buildList
        old.interactions.zip(new.interactions).forEachIndexed { index, (before, after) ->
            aligned("question ${index.inc()} option", before.options, after.options) { option, was, now ->
                option(was, now) ?: swapped(now, before.options.filterIndexed { other, _ -> other != option })
            }
        }
    }

private fun <T> MutableList<Difference>.aligned(
    item: String,
    old: List<T>,
    new: List<T>,
    compare: (Int, T, T) -> String?,
) {
    if (old.size != new.size) {
        add(Difference(item, "${old.size} became ${new.size}"))
        return
    }
    old.zip(new).forEachIndexed { index, (before, after) ->
        compare(index, before, after)?.let { add(Difference("$item ${index.inc()}", it)) }
    }
}

private fun beat(
    old: Op,
    new: Op,
): String? =
    when {
        old == new -> null
        old::class != new::class -> "another kind of beat"
        old.minute() != new.minute() -> "another minute"
        else -> "other words"
    }

private fun Op.minute(): Any? =
    when (this) {
        is Op.Say -> at
        is Op.Sys -> at
        is Op.Narrate -> at
        is Op.Scene -> at
        is Op.Lock -> at
        else -> null
    }

private fun question(
    old: InteractionDef,
    new: InteractionDef,
): String? =
    when {
        old.present != new.present || old.resolve != new.resolve -> "another kind of question"
        old.anchor != new.anchor || old.closesAt != new.closesAt -> "it is asked or closed elsewhere"
        old.prompt != new.prompt -> "another question"
        else -> null
    }

private val prices = listOf("missCost", "missLine", "deadline")
private val help = listOf("missLimit", "optionPolicy", "optionDelayMs")

/** Another tool brings another patience of its own. After a second look it must be written down. */
private fun price(
    index: Int,
    old: EpisodePack,
    new: EpisodePack,
): String? {
    val before = old.choice(index)
    val after = new.choice(index)
    val silent = help.all { after[it] == null }
    val tool = old.interactions[index].tool != new.interactions[index].tool
    return when {
        prices.any { before[it] != after[it] } -> "a miss or a wait has another price"
        tool && silent -> "another tool: write down when the list opens"
        !(tool && help.all { before[it] == null }) && help.any { before[it] != after[it] } -> "the list opens elsewhere"
        else -> null
    }
}

private fun EpisodePack.choice(index: Int): Map<String, JsonElement> {
    val pc = ops.indexOfFirst { it is Op.Ask && it.interaction == index }
    return direction["choice.$pc"].orEmpty()
}

private fun option(
    old: OptionDef,
    new: OptionDef,
): String? =
    when {
        old.effects() != new.effects() -> "another consequence"
        old.label != new.label || old.say != new.say -> "other words"
        old.targets.isEmpty() && new.targets.isNotEmpty() -> "it gained an answer"
        !new.targets.containsAll(old.targets) -> "it lost the answer that older saves hold"
        else -> null
    }

private fun OptionDef.effects(): List<Any?> = listOf(result, pins, flags, meters, outcome, glyph)

private fun swapped(
    now: OptionDef,
    others: List<OptionDef>,
): String? = "it took the answer of another option".takeIf { now.targets.any { t -> others.any { t in it.targets } } }

/**
 * Walks both episodes hand in hand and counts the walks that ended apart. The old one leads: its options are followed by
 * their place, so a swapped answer is not seen here. That is what [sameStory] looks for.
 */
internal fun walksApart(
    title: TitlePack,
    old: EpisodePack,
    new: EpisodePack,
    walks: Int,
): Int {
    val vocab = title.manifest.vocab
    val apart =
        List(walks) { walk ->
            val chosen = Followed(Random())
            val before = VmRun(old, vocab).play(World.start(title, old), chosen, Rng(walk.toLong()))
            val after = VmRun(new, vocab).play(World.start(title, new), Follower(chosen.moves), Rng(walk.toLong()))
            before.stop != after.stop || WorldHash.of(before.world) != WorldHash.of(after.world)
        }
    return apart.count { it }
}

/**
 * Plays the saves of the old episode in the new one, as the phone does after an update, and counts those in which any
 * single step leaves another world. A save holds the touched thing itself, never its number.
 */
internal fun savesApart(
    title: TitlePack,
    old: EpisodePack,
    new: EpisodePack,
    walks: Int,
): Int {
    val vocab = title.manifest.vocab
    val apart =
        List(walks) { walk ->
            val run = VmRun(old, vocab).play(World.start(title, old), Random(), Rng(walk.toLong()))
            val save = run.journal.map { it.touched(old) }
            save.worlds(title, old) != save.worlds(title, new)
        }
    return apart.count { it }
}

private fun List<Input>.worlds(
    title: TitlePack,
    pack: EpisodePack,
): List<String> =
    buildList {
        var world = Vm.run(pack, World.start(title, pack)).world
        for (input in this@worlds) {
            world = Vm.apply(pack, world, input).getOrNull()?.world ?: return@buildList
            add(WorldHash.of(world))
        }
    }

private fun Input.touched(pack: EpisodePack): Input {
    val number = (this as? Input.Submit)?.target as? Target.Pick ?: return this
    return Input.Submit(interaction, checkNotNull(pack.interactions[interaction].declared(number)))
}

private class Followed(
    private val inner: Policy<Input>,
) : Policy<Input> {
    val moves = mutableListOf<Move<Input>>()

    override fun choose(
        moves: List<Move<Input>>,
        history: List<Input>,
        rng: Rng,
    ): Move<Input> = inner.choose(moves, history, rng).also(this.moves::add)
}

/** The answer itself may look different, so an option is followed by its place and everything else by its input. */
private class Follower(
    private val lead: List<Move<Input>>,
) : Policy<Input> {
    override fun choose(
        moves: List<Move<Input>>,
        history: List<Input>,
        rng: Rng,
    ): Move<Input> {
        val step = lead.getOrNull(history.size)
        return moves.firstOrNull { step != null && it.follows(step) } ?: LOST
    }

    private fun Move<Input>.follows(step: Move<Input>): Boolean =
        kind == step.kind && if (key == null) input == step.input else key == step.key

    private companion object {
        /** Not among the offered moves, so the walk stops as faulted instead of going its own way. */
        val LOST = Move<Input>(Input.Send, MoveKind.DECLINE)
    }
}
