package studio.sim

import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack

/** Compare canonical routes without storing contact ids, thread ids or authored text in the output. */
internal class CanonicalWalk(
    private val inputs: CompiledInputs,
) {
    fun transcripts(
        route: CanonicalRoute,
        episodes: List<EpisodePack> = inputs.episodes,
    ): List<String> {
        var carry = Carry()
        val aliases = Aliases()
        val policy = policy(route)
        return episodes.mapIndexed { index, pack ->
            val output = Transcripts()
            val start = World.start(inputs.title, pack, carry)
            val archives = ArchiveVisits(start)
            val play =
                VmRun(pack, inputs.title.manifest.vocab) { step ->
                    for (emit in step.emits) {
                        if (emit is Emit.ContextEntered) {
                            archives.open(emit.context).forEach { aliases.record(output, emit.context, it) }
                        }
                        if (emit is Emit.ItemAdded) aliases.record(output, emit.context, emit.item)
                    }
                }
            val trace = play.play(start, policy, Rng(SEED).fork(index.toString()))
            check(trace.stop == Stop.ENDED) { "Route $route could not complete episode ${index.inc()}" }
            val replay = Replayer.replay(pack, start, Journal(trace.journal.toPersistentList()))
            check(replay is ReplayResult.Finished)
            check(WorldHash.of(replay.step.world) == WorldHash.of(trace.world))
            check(Invariants.check(pack, trace.world).isEmpty())
            val result = checkNotNull(trace.world.result)
            val sameSeason =
                episodes
                    .getOrNull(index.inc())
                    ?.header
                    ?.season == pack.header.season
            carry = if (sameSeason) result.carry else Carry()
            output.toString()
        }
    }

    private fun policy(route: CanonicalRoute): Policy<Input> =
        when (route) {
            CanonicalRoute.FIRST_RIGHT -> FirstRight()
            CanonicalRoute.WRONG_FIRST -> WrongFirst()
            CanonicalRoute.FIXED_RANDOM -> Random()
        }

    private class Aliases {
        private val contexts = mutableMapOf<Ctx, String>()
        private val contacts = mutableMapOf<ContactId, ContactId>()

        fun record(
            output: Transcripts,
            context: Ctx,
            item: Item,
        ) {
            val id = contexts.getOrPut(context) { "context-${contexts.size.inc()}" }
            val author =
                when (item) {
                    is Item.Bubble -> item.from
                    is Item.Deleted -> item.from
                    else -> null
                }
            val sender = author?.let { contacts.getOrPut(it) { ContactId("contact-${contacts.size.inc()}") } }
            val kind = requireNotNull(item::class.simpleName)
            output.append(id, sender, kind, description(item))
        }

        private fun description(item: Item): String =
            when (item) {
                is Item.Bubble -> {
                    item.body.readable()
                }

                is Item.Narration -> {
                    item.beats.joinToString(" ")
                }

                is Item.Pill -> {
                    item.event.kind + " " +
                        item.event.fields
                            .toSortedMap()
                            .values
                            .joinToString(" ")
                }

                is Item.PlayerAction -> {
                    item.label
                }

                is Item.PinDrop -> {
                    item.pin.value
                }

                is Item.CardEarned -> {
                    item.text
                }

                is Item.SceneHeader -> {
                    item.place.value
                }

                is Item.Deleted -> {
                    ""
                }
            }
    }

    private companion object {
        const val SEED = 1L
    }
}
