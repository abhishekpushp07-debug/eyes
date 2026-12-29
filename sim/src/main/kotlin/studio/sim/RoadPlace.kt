package studio.sim

import studio.engine.query.interactionView
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.resolveAnchor
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.model.ir.Anchor
import studio.script.model.ir.EpisodePack

/** What was told on the way: conditional messages by their instruction or by the answer that brought them, and patience. */
internal data class RoadTold(
    val heard: Set<Int> = emptySet(),
    val said: Set<OptionKey> = emptySet(),
    /** For each contact who has lost some since the start of the search, or came with less. */
    val patience: Map<ContactId, Int> = emptyMap(),
) {
    fun after(
        step: Step,
        given: OptionKey?,
        ahead: RoadAhead,
    ): RoadTold =
        RoadTold(
            heard + step.visited.filter { it in ahead.heard },
            said + listOfNotNull(given).filter { it in ahead.said },
            patience + step.emits.filterIsInstance<Emit.PatienceChanged>().associate { it.contact to it.left },
        )
}

/** What was tried on a question that is open, and whom it is meant for with how much patience left. */
internal data class RoadTry(
    val tried: Set<Int>,
    /** How many pins of each option, and how many that no option lists. */
    val shown: Map<Int?, Int>,
    val meant: Pair<ContactId?, Int?>?,
)

/** Everything the rest of the way can depend on. All that follows on one of two equal places can follow on the other. */
internal data class RoadPlace(
    val pc: Int,
    val flags: Set<FlagId>,
    val pins: Pair<Set<PinId>, Set<PinId>>,
    val told: RoadTold,
    val questions: Map<Int, RoadTry>,
    val speakers: Map<Anchor, ContactId?>,
)

/** [reads] are the flags that still make a difference. */
internal fun RoadAhead.place(
    world: World,
    told: RoadTold,
    reads: Map<FlagId, Int> = flags,
): RoadPlace {
    val pc = world.cursor.pc

    fun <T> Iterable<T>.still(last: Map<T, Int>) =
        filterTo(mutableSetOf()) { fact -> last[fact]?.let { it >= pc } == true }
    val open = world.pending.optional + listOfNotNull(world.pending.interaction)
    return RoadPlace(
        pc,
        world.flags.still(reads),
        world.inventory.pins.keys
            .filterTo(mutableSetOf()) { shown(it) >= pc } to
            world.pending.offers.keys
                .filterTo(mutableSetOf()) { shown(it) >= pc },
        RoadTold(told.heard.still(heard), told.said.still(said), told.patience.takeIf { pc <= tested }.orEmpty()),
        open.associateWith { world.tried(pack, it) },
        anchors.filterValues { it >= pc }.mapValues { world.speaker(it.key) },
    )
}

private fun World.tried(
    pack: EpisodePack,
    index: Int,
): RoadTry {
    val given = pending.attempt(index)
    val def = pack.interactions[index]
    val strict = def.losesPatience()
    val shown = given.pins.map { pin -> def.options.indexOfFirst { pin in it.pins }.takeIf { it >= 0 } }
    val view = if (strict) interactionView(pack, index) else null
    val meant = view?.anchor?.let { at -> threads[at.thread]?.items?.find { it.seq == at.seq } as? Item.Bubble }
    return RoadTry(
        given.tried,
        shown.filter { strict || it != null }.groupingBy { it }.eachCount(),
        view?.let { meant?.from to it.patienceLeft },
    )
}

/** Only a contact can answer a proof, so the player's own lines are passed over. */
private fun World.speaker(anchor: Anchor): ContactId? =
    generateSequence(resolveAnchor(anchor)) { resolveAnchor(anchor, it.seq.dec()) }.firstOrNull { it.from != player }?.from
