package studio.sim

import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

internal data class CarryKey(
    val flags: Set<FlagId>,
    val pins: Set<PinId>,
    val meters: Map<MeterId, Int>,
) {
    /** Length prefixes make the tie-break independent of map iteration and separator characters. */
    fun orderKey(): String =
        buildString {
            fun field(value: String) = append(value.length).append(':').append(value)
            append('F')
            flags.sortedBy { it.value }.forEach { field(it.value) }
            append('P')
            pins.sortedBy { it.value }.forEach { field(it.value) }
            append('M')
            meters.entries.sortedBy { it.key.value }.forEach { (key, value) ->
                field(key.value)
                field(value.toString())
            }
        }
}

internal data class CarrySummary(
    val distinct: Int,
    val frequent: List<Pair<CarryKey, Int>>,
    val unread: Set<FlagId>,
)

internal class CarryMatrix {
    private val counts = mutableMapOf<Int, MutableMap<CarryKey, Int>>()
    private val writes = mutableMapOf<Int, Set<FlagId>>()
    private val reads = mutableSetOf<FlagId>()

    fun record(
        episode: Int,
        carry: CarryKey,
    ) {
        require(episode > ZERO)
        val key = CarryKey(carry.flags.toSet(), carry.pins.toSet(), carry.meters.toMap())
        counts.getOrPut(episode) { mutableMapOf() }.merge(key, ONE, Int::plus)
    }

    /** Inspect the whole authored season, including guards skipped by this campaign. */
    fun usage(pack: EpisodePack) {
        val set =
            buildSet {
                for (question in pack.interactions) {
                    for (option in question.options) addAll(option.flags)
                }
            }
        val read =
            buildSet {
                for (op in pack.ops) if (op is Op.JumpUnless) addAll(op.expr.flags)
            }
        usage(pack.header.episode, set, read)
    }

    fun usage(
        episode: Int,
        set: Set<FlagId>,
        read: Set<FlagId>,
    ) {
        writes[episode] = writes[episode].orEmpty() + set
        reads.addAll(read)
    }

    fun summary(episode: Int): CarrySummary {
        val all = counts[episode].orEmpty()
        val order = compareByDescending<Map.Entry<CarryKey, Int>> { it.value }.thenBy { it.key.orderKey() }
        val frequent =
            all.entries
                .sortedWith(order)
                .take(TOP)
                .map { it.key to it.value }
        val unused =
            writes
                .filterKeys { it <= episode }
                .values
                .flatten()
                .toSet() - reads
        return CarrySummary(all.size, frequent, unused)
    }

    private companion object {
        const val TOP = 20
    }
}

private const val ONE = 1
private const val ZERO = 0
