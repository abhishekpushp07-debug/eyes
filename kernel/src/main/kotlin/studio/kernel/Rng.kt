package studio.kernel

import java.util.Collections

/** SplitMix64. Persist [state] after each draw to resume the same stream. */
@JvmInline
public value class Rng(
    public val state: Long,
) {
    public fun nextLong(): Pair<Long, Rng> {
        val next = state + INCREMENT.toLong()
        return mix(next) to Rng(next)
    }

    /** Draws uniformly from zero up to the exclusive bound. A positive bound is a caller invariant. */
    public fun nextInt(bound: Int): Pair<Int, Rng> {
        require(bound > ZERO) { "Bound must be positive" }
        var cursor = this
        val lastFullStart = Int.MAX_VALUE - (bound - ONE)
        while (true) {
            val (bits, next) = cursor.nextLong()
            val sample = (bits ushr SAMPLE_SHIFT).toInt()
            val result = sample % bound
            // Reject the incomplete group at the top of the 31-bit range to avoid modulo bias.
            if (sample - result <= lastFullStart) return result to next
            cursor = next
        }
    }

    public fun fork(label: String): Rng = Rng(mix(state xor fnv1a64(label)))

    /** An empty list has no choice and consumes no draw. */
    public fun <T> pick(items: List<T>): Pair<T?, Rng> {
        if (items.isEmpty()) return null to this
        val (index, next) = nextInt(items.size)
        return items[index] to next
    }

    public fun <T> shuffled(items: List<T>): Pair<List<T>, Rng> {
        var cursor = this
        val result =
            buildList<T>(items.size) {
                addAll(items)
                for (index in lastIndex downTo ONE) {
                    val (other, next) = cursor.nextInt(index + ONE)
                    Collections.swap(this, index, other)
                    cursor = next
                }
            }
        return result to cursor
    }

    private companion object {
        const val INCREMENT = 0x9e3779b97f4a7c15uL
        const val FIRST_FACTOR = 0xbf58476d1ce4e5b9uL
        const val SECOND_FACTOR = 0x94d049bb133111ebuL
        const val FIRST_SHIFT = 30
        const val SECOND_SHIFT = 27
        const val FINAL_SHIFT = 31
        const val SAMPLE_SHIFT = 33
        const val ZERO = 0
        const val ONE = 1

        fun mix(value: Long): Long {
            val first = (value xor (value ushr FIRST_SHIFT)) * FIRST_FACTOR.toLong()
            val second = (first xor (first ushr SECOND_SHIFT)) * SECOND_FACTOR.toLong()
            return second xor (second ushr FINAL_SHIFT)
        }
    }
}

private const val FNV_OFFSET = 0xcbf29ce484222325uL
private const val FNV_PRIME = 0x100000001b3L

internal fun fnv1a64(text: String): Long {
    var hash = FNV_OFFSET.toLong()
    for (byte in text.encodeToByteArray()) hash = (hash xor byte.toUByte().toLong()) * FNV_PRIME
    return hash
}
