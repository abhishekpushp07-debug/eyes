package studio.apps.evidence.picker

import androidx.compose.runtime.mutableStateOf
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.query.Pins
import studio.engine.query.Selectors
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.words.P63Words
import studio.ui.phone.plugin.PhotoSlot

/** One playback owns listing order and recent visits. The selector alone controls membership. */
public class EvidenceRecents {
    private val keys = ArrayDeque<String>()
    private val acquired = linkedSetOf<String>()
    private var followingDock = false
    private var owners = emptyMap<String, PlayerPin>()
    internal val names = mutableStateOf(emptyMap<String, String>())

    /** One UI collector owns the order. An older board coroutine cannot overwrite a newer observation. */
    internal fun observe(
        pins: Pins,
        other: List<String> = emptyList(),
    ) {
        followingDock = true
        inventory(pins.saved.associateBy { it.handle() }, pins.held, other)
    }

    internal fun board(
        current: Map<String, PlayerPin>,
        grants: Set<PinId>,
    ) {
        if (!followingDock) inventory(current, grants)
    }

    /** A later save of the same message has the same handle, but a new acquisition. */
    internal fun inventory(
        current: Map<String, PlayerPin>,
        grants: Set<PinId> = emptySet(),
        other: List<String> = emptyList(),
    ) {
        val held = grants.mapTo(linkedSetOf()) { it.value }
        held.addAll(current.keys)
        held.addAll(other)
        acquired.retainAll(held)
        for ((key, owner) in owners) if (current[key] !== owner) acquired.remove(key)
        acquired.addAll(held)
        if (names.value.isNotEmpty()) names.value = currentNames(current)
        owners = current
    }

    /** The selector owns membership. A just-published revision can arrive before the dock observes it. */
    internal fun <T : Any> newest(
        visible: List<T>,
        key: (T) -> String,
    ): List<T> {
        if (acquired.isEmpty()) return visible
        val pending = visible.associateByTo(linkedMapOf(), key)
        val known = acquired.mapNotNull(pending::remove)
        return pending.values + known.asReversed()
    }

    /** Labels remain in this playback. The picker never receives the name of a removed or hidden item. */
    public fun namesFor(inventory: Pins): PersistentMap<String, String> {
        if (names.value.isEmpty()) return persistentMapOf()
        return currentNames(inventory.saved.associateBy { it.handle() })
    }

    private fun currentNames(current: Map<String, PlayerPin>): PersistentMap<String, String> =
        names.value.filterKeys { key -> key in current && current[key] === owners[key] }.toPersistentMap()

    internal fun viewed(key: String) {
        keys.remove(key)
        keys.addFirst(key)
        if (keys.size > CAPACITY) keys.removeLast()
    }

    internal fun snapshot(): List<String> = keys.toList()

    private companion object {
        const val CAPACITY = 3
    }
}

/** Resolve one inventory revision, before the picker opens. Stale keys and unaccepted offers never reach media. */
public class PickerSources(
    selectors: Selectors,
    inventory: Pins,
    rows: List<ProofPin>,
    words: Lexicon,
) {
    private val grants = inventory.held.associate { it.value to selectors.pinOrigin(it) }
    private val saved = inventory.saved.associateBy { it.handle() }
    private val aliases =
        buildMap {
            for ((key, origin) in grants) {
                if (origin == null) continue
                val pin = inventory.saved.singleOrNull { it.covers(origin.thread, origin.seq) }
                if (pin != null) put(pin.handle(), key)
            }
        }
    private val origins = grants + (saved.keys - aliases.keys).associateWith { selectors.pinOrigin(PinId(it)) }
    private val newest =
        rows
            .filter { if (it.player) it.key in saved && it.key !in aliases else it.key in grants }
            .map { pin ->
                val origin = origins[pin.key] ?: return@map pin
                pin.copy(source = saved[pin.key]?.let { selectors.place(it, origin, words) } ?: origin.label)
            }
    private val index = newest.associateBy { it.key }

    public fun inventory(
        photos: PhotoSlot,
        recent: EvidenceRecents,
    ): PickerInventory {
        val ordered = recent.newest(newest, ProofPin::key)
        return PickerInventory(ordered, recent.snapshot().map(::canonical), photos) { key -> origins[key]?.image }
    }

    public fun shown(keys: Set<String>): Set<String> = keys.mapTo(hashSetOf(), ::canonical)

    public operator fun get(key: String): ProofPin? = index[canonical(key)]

    private fun canonical(key: String): String = aliases[key] ?: key
}

/** Only a pin of the whole row says the same as the story's own pin of that row. */
internal fun PlayerPin.covers(
    thread: ThreadId,
    seq: Int,
): Boolean = this.thread == thread && this.seq == seq && part == null

/** Where a kept message stands, and the minute of its words when they are not the first ones. */
internal fun Selectors.place(
    saved: PlayerPin,
    origin: Selectors.PinOrigin,
    words: Lexicon,
): String {
    if (origin.seq == saved.seq) return origin.label
    val minute =
        kept(saved)
            ?.at
            ?.clock
            ?.format()
            .orEmpty()
    val edited = words.text(P63Words.EDITED) + " " + minute
    return words.text(P63Words.JOIN, "left" to origin.label, "right" to edited.trim())
}

internal fun PlayerPin.handle(): String = Input.Present(CHOICE, this).pin.value

private const val CHOICE = 0
