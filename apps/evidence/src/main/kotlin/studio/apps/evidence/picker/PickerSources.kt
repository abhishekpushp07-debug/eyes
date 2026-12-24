package studio.apps.evidence.picker

import androidx.compose.runtime.mutableStateOf
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.query.Pins
import studio.engine.query.Selectors
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.ui.phone.plugin.PhotoSlot

/** Only the three most recently opened detail keys in this playback. The filtered inventory owns eligibility. */
public class EvidenceRecents {
    private val keys = ArrayDeque<String>()
    private var owners = emptyMap<String, PlayerPin>()
    internal val names = mutableStateOf(emptyMap<String, String>())

    /** A later save of the same message has the same handle, but a new acquisition. */
    internal fun inventory(current: Map<String, PlayerPin>) {
        if (names.value.isNotEmpty()) names.value = currentNames(current)
        owners = current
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
) {
    private val grants = inventory.held.associate { it.value to selectors.pinOrigin(it) }
    private val saved = inventory.saved.associateBy { it.handle() }
    private val aliases =
        buildMap {
            for ((key, origin) in grants) {
                if (origin == null) continue
                val pin = inventory.saved.singleOrNull { it.thread == origin.thread && it.seq == origin.seq }
                if (pin != null) put(pin.handle(), key)
            }
        }
    private val origins = grants + (saved.keys - aliases.keys).associateWith { selectors.pinOrigin(PinId(it)) }
    private val newest =
        rows
            .filter { if (it.player) it.key in saved && it.key !in aliases else it.key in grants }
            .map { pin -> origins[pin.key]?.let { pin.copy(source = it.label) } ?: pin }
    private val index = newest.associateBy { it.key }

    public fun inventory(
        photos: PhotoSlot,
        recent: EvidenceRecents,
    ): PickerInventory =
        PickerInventory(newest, recent.snapshot().map(::canonical), photos) { key -> origins[key]?.image }

    public fun shown(keys: Set<String>): Set<String> = keys.mapTo(hashSetOf(), ::canonical)

    public operator fun get(key: String): ProofPin? = index[canonical(key)]

    private fun canonical(key: String): String = aliases[key] ?: key
}

internal fun PlayerPin.handle(): String = Input.Present(CHOICE, this).pin.value

private const val CHOICE = 0
