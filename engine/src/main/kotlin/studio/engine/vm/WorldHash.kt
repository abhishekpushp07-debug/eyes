package studio.engine.vm

import studio.engine.world.Carry
import studio.engine.world.Ctx
import studio.engine.world.Inventory
import studio.engine.world.Pending
import studio.engine.world.PlayerPin
import studio.engine.world.SeasonFacts
import studio.engine.world.Stats
import studio.engine.world.World
import studio.kernel.Hash
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.MeterDef
import studio.script.model.ProofRules
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.OpContext

/** A versioned, length-prefixed representation keeps field boundaries unambiguous. */
public object WorldHash {
    public fun of(world: World): String = WorldEncoding().hash(world)
}

/** The state in one fixed order. The rows of a timeline are written in ItemHash.kt. */
internal class WorldEncoding {
    private val text = StringBuilder()

    fun hash(world: World): String {
        value("studio-world-v1")
        world(world)
        return Hash.sha256(text.toString().encodeToByteArray()).hex
    }

    private fun world(world: World) {
        list(world.lexicon.entries.sortedBy { it.key }) { fields(it.key, it.value) }
        value(world.showActions.toString())
        val identity = world.episode
        fields(identity.title.value, identity.season.value, identity.episode.toString(), world.status.name)
        cursor(world)
        fields(
            contextKey(world.context),
            world.scene?.value,
            world.clock?.epochMinute?.toString(),
            world.seq.toString(),
        )
        value(world.rng.state.toString())
        list(world.brushOffsets.entries.sortedBy { it.key.value }) { fields(it.key.value, it.value.toString()) }
        state(world)
        contents(world)
        configuration(world)
        optional(world.result) { result ->
            carry(result.carry)
            stats(result.stats)
            list(result.attempts) { record ->
                fields(
                    record.index.toString(),
                    record.presentation.name,
                    record.state.name,
                    record.tries.toString(),
                    record.settled?.toString(),
                    record.hints.toString(),
                )
                list(record.pins) { value(it.value) }
            }
        }
        optional(world.fault) { fault -> fields(fault.code.name, fault.opIndex.toString(), fault.message) }
        optional(world.lastGood, ::world)
        phones(world)
    }

    /** Written only when a phone changed hands or something came meanwhile. A title that is one phone keeps its hash. */
    private fun phones(world: World) {
        if (world.hands.isEmpty() && world.away.isEmpty()) return
        list(
            world.hands,
        ) { fields(it.phone.value, it.holder.value, it.since.toString(), it.at?.epochMinute?.toString()) }
        list(world.away) { value(it.toString()) }
    }

    private fun cursor(world: World) {
        val cursor = world.cursor
        value(cursor.pc.toString())
        optional(
            cursor.frame,
        ) { frame -> fields(frame.interaction.toString(), frame.option.toString(), frame.index.toString()) }
    }

    private fun state(world: World) {
        list(world.flags.map { it.value }.sorted(), ::value)
        list(world.meters.entries.sortedBy { it.key.value }) { fields(it.key.value, it.value.toString()) }
        inventory(world.inventory)
        list(
            world.cards.sortedWith(compareBy({ it.series.value }, { it.n })),
        ) { fields(it.series.value, it.n.toString()) }
        list(world.patience.entries.sortedBy { it.key.value }) { fields(it.key.value, it.value.toString()) }
        list(world.pages.entries.sortedBy { it.key }) { (index, result) ->
            fields(index.toString(), result.correct.toString(), result.total.toString())
            list(result.values) { value(it.toString()) }
        }
        pending(world.pending)
        stats(world.stats)
        stats(world.counters)
    }

    private fun contents(world: World) {
        list(world.threads.entries.sortedBy { it.key.value }) { (thread, state) ->
            value(thread.value)
            list(state.items.sortedBy { it.seq }, this::item)
            list(state.members.map { it.value }.sorted(), ::value)
            list(state.online.map { it.value }.sorted(), ::value)
            list(
                state.lastSeen.entries.sortedBy { it.key.value },
            ) { fields(it.key.value, it.value.epochMinute.toString()) }
        }
        list(world.timelines.entries.sortedBy { contextKey(it.key) }) { (context, items) ->
            value(contextKey(context))
            list(items.sortedBy { it.seq }, this::item)
        }
    }

    private fun configuration(world: World) {
        value(world.player.value)
        value(CanonicalJson.encode(Cast.serializer(), world.cast).decodeToString())
        value(CanonicalJson.encode(ProofRules.serializer(), world.proof).decodeToString())
        list(world.meterDefs.entries.sortedBy { it.key.value }) {
            fields(it.key.value, CanonicalJson.encode(MeterDef.serializer(), it.value).decodeToString())
        }
    }

    private fun pending(pending: Pending) {
        fields(pending.interaction?.toString(), pending.page?.toString())
        list(pending.optional.sorted()) { value(it.toString()) }
        list(pending.offers.entries.sortedBy { it.key.value }) { (id, offer) ->
            fields(id.value, offer.source, offer.until?.toString(), contextKey(offer.context))
        }
        list(pending.attempts.entries.sortedBy { it.key }) { (interaction, record) ->
            fields(
                interaction.toString(),
                contextKey(record.context),
                record.state.name,
                record.presentation?.name,
                record.tries.toString(),
                record.dismissed.toString(),
                record.hints.toString(),
                record.misses.toString(),
                record.settled?.toString(),
            )
            optional(record.anchor) { fields(it.thread.value, it.seq?.toString(), it.contact.value) }
            list(record.tried.sorted()) { value(it.toString()) }
            list(record.pins) { value(it.value) }
            // Forms that no older title has, so every earlier hash stays what it was.
            for (answer in record.answers) {
                answer.given?.takeIf { it is ClauseTarget || it.table() != null }?.let { value(it.address) }
            }
        }
    }

    private fun carry(carry: Carry) {
        list(carry.flags.map { it.value }.sorted(), ::value)
        list(carry.meters.entries.sortedBy { it.key.value }) { fields(it.key.value, it.value.toString()) }
        inventory(carry.inventory)
        list(
            carry.cards.sortedWith(compareBy({ it.series.value }, { it.n })),
        ) { fields(it.series.value, it.n.toString()) }
        stats(carry.counters)
        list(carry.patience.entries.sortedBy { it.key.value }) { fields(it.key.value, it.value.toString()) }
        // Older evenings have none, so every earlier hash stays what it was.
        carry.facts?.let(::facts)
    }

    private fun facts(facts: SeasonFacts) {
        list(facts.members.entries.sortedBy { it.key.value }) { (chat, people) ->
            value(chat.value)
            list(people) { value(it.value) }
        }
        for (words in listOf(facts.presence, facts.names)) {
            list(words.entries.sortedBy { it.key.value }) { fields(it.key.value, it.value) }
        }
        list(facts.threads.map { it.value }.sorted(), ::value)
        list(facts.phones.entries.sortedBy { it.key.value }) { (phone, own) ->
            value(phone.value)
            facts(own)
        }
    }

    private fun inventory(inventory: Inventory) {
        list(inventory.pins.entries.sortedBy { it.key.value }) { (id, pin) ->
            fields(id.value, pin.grantedSeq.toString(), pin.source)
            list(pin.usedIn) { fields(it.episode.toString(), it.interaction.toString(), it.result.name) }
        }
        val order = compareBy<PlayerPin>({ it.episode }, { it.thread.value }, { it.seq }, { it.part?.address })
        list(inventory.playerPins.sortedWith(order)) {
            fields(it.episode.toString(), it.thread.value, it.seq.toString())
            it.part?.let { part -> fields(part.address) }
        }
    }

    private fun stats(stats: Stats) {
        with(stats) {
            fields(
                inputs.toString(),
                sends.toString(),
                choices.toString(),
                wrong.toString(),
                proofsRight.toString(),
                proofsPartial.toString(),
                proofsWrong.toString(),
                unlistedPins.toString(),
                toolMisses.toString(),
                hints.toString(),
                pinsHeld.toString(),
            )
            list(attempts.entries.sortedBy { it.key }) { fields(it.key.toString(), it.value.toString()) }
        }
    }

    fun fields(vararg values: String?) = values.forEach(::value)

    fun value(value: String?) {
        if (value == null) text.append("-:") else text.append(value.length).append(':').append(value)
    }

    fun <T> list(
        values: Collection<T>,
        write: (T) -> Unit,
    ) {
        value(values.size.toString())
        values.forEach(write)
    }

    private fun <T> optional(
        item: T?,
        write: (T) -> Unit,
    ) {
        value((item != null).toString())
        if (item != null) write(item)
    }
}

internal fun contextKey(context: Ctx): String =
    when (context) {
        is OpContext.InThread -> "thread/${context.id.value}"
        is OpContext.InApp -> "app/${context.id.value}"
        OpContext.InScene -> "scene"
    }
