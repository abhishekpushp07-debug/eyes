package studio.engine.vm

import studio.engine.world.Carry
import studio.engine.world.Ctx
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.Pending
import studio.engine.world.Stats
import studio.engine.world.World
import studio.kernel.Hash
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.MeterDef
import studio.script.model.ProofRules
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.SayMeta

/** A versioned, length-prefixed representation keeps field boundaries unambiguous. */
public object WorldHash {
    public fun of(world: World): String = WorldEncoding().hash(world)
}

private class WorldEncoding {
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
            list(state.items.sortedBy { it.seq }, ::item)
            list(state.members.map { it.value }.sorted(), ::value)
            list(state.online.map { it.value }.sorted(), ::value)
            list(
                state.lastSeen.entries.sortedBy { it.key.value },
            ) { fields(it.key.value, it.value.epochMinute.toString()) }
        }
        list(world.timelines.entries.sortedBy { contextKey(it.key) }) { (context, items) ->
            value(contextKey(context))
            list(items.sortedBy { it.seq }, ::item)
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
    }

    private fun inventory(inventory: Inventory) {
        list(inventory.pins.entries.sortedBy { it.key.value }) { (id, pin) ->
            fields(id.value, pin.grantedSeq.toString(), pin.source)
            list(pin.usedIn) { fields(it.episode.toString(), it.interaction.toString(), it.result.name) }
        }
        list(inventory.playerPins.sortedWith(compareBy({ it.episode }, { it.thread.value }, { it.seq }))) {
            fields(it.episode.toString(), it.thread.value, it.seq.toString())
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

    private fun tag(
        kind: String,
        lockKeeps: Boolean,
    ): String = if (lockKeeps) "$kind.keep" else kind

    private fun SayMeta.tag(): String =
        tag(if (dated) "dated" else "bubble", lockKeeps) + setAt?.let { ".set.${it.epochMinute}" }.orEmpty()

    private fun Item.Narration.tag(): String = forwardedCount?.let { "narration.forward.$it" } ?: "narration"

    private fun Item.PlayerAction.tag(): String = glyph?.let { "action.$it" } ?: "action"

    private fun item(item: Item) {
        fields(item.seq.toString(), item.at?.epochMinute?.toString())
        when (item) {
            is Item.Bubble -> {
                fields(
                    item.meta.tag(),
                    item.from.value,
                    item.meta.forwarded.toString(),
                    item.meta.delayedStoryMinutes?.toString(),
                )
                body(item.body)
            }

            is Item.Pill -> {
                fields("pill", item.event.kind)
                list(
                    item.event.fields.entries
                        .sortedBy { it.key },
                ) { fields(it.key, it.value) }
            }

            is Item.Narration -> {
                value(item.tag())
                list(item.beats, ::value)
            }

            is Item.SceneHeader -> {
                fields("scene", item.place.value)
            }

            is Item.PinDrop -> {
                fields("pin", item.pin.value)
            }

            is Item.PlayerAction -> {
                fields(item.tag(), item.label)
            }

            is Item.CardEarned -> {
                fields("card", item.series.value, item.n.toString(), item.text)
            }

            is Item.Deleted -> {
                fields(tag("deleted", item.lockKeeps), item.from.value)
            }
        }
    }

    private fun body(body: Body) {
        when (body) {
            is Body.Text -> {
                fields("text", body.text)
            }

            is Body.Media -> {
                fields(
                    "media",
                    body.kind,
                    body.count.toString(),
                    body.seconds?.toString(),
                    body.caption,
                    body.transcript,
                )
                list(body.assets) { value(it.value) }
            }

            is Body.Forward -> {
                fields("forward", body.what)
            }

            is Body.Doc -> {
                fields("document", body.name, body.asset?.value)
            }
        }
    }

    private fun fields(vararg values: String?) = values.forEach(::value)

    private fun value(value: String?) {
        if (value == null) text.append("-:") else text.append(value.length).append(':').append(value)
    }

    private fun <T> list(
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
