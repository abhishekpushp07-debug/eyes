@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.collection

/**
 * Newer than the published sources. Compose keeps the handful of reusable rows of a list in it and reads the four fields
 * itself: a byte of [metadata] is 0x80 for an empty slot, [nodes] holds the next younger slot in bits 31 to 61 and [tail]
 * is the oldest. No hashing: it never holds more than a few.
 */
public sealed class OrderedScatterSet<E> {
    @JvmField public var metadata: LongArray = LongArray(2) { EMPTY }
    @JvmField public var elements: Array<Any?> = arrayOfNulls(START)
    @JvmField public var nodes: LongArray = LongArray(START)
    @JvmField public var tail: Int = NONE
    protected val order: ArrayDeque<Int> = ArrayDeque()

    public val size: Int get() = order.size

    public fun isEmpty(): Boolean = order.isEmpty()

    public operator fun contains(element: E): Boolean = order.any { elements[it] == element }

    protected companion object {
        const val START: Int = 8
        const val NONE: Int = Int.MAX_VALUE
        const val EMPTY: Long = -0x7f7f7f7f7f7f7f80L
    }
}

public class MutableOrderedScatterSet<E> : OrderedScatterSet<E>() {
    public fun add(element: E): Boolean {
        if (element in this) return false
        var free = elements.indices.firstOrNull { it !in order }
        if (free == null) {
            free = elements.size
            elements = elements.copyOf(free + free)
        }
        elements[free] = element
        order.addLast(free)
        link()
        return true
    }

    public fun remove(element: E): Boolean {
        removeElementAt(order.firstOrNull { elements[it] == element } ?: return false)
        return true
    }

    public fun removeElementAt(index: Int) {
        elements[index] = null
        order.remove(index)
        link()
    }

    public fun retainAll(elements: Collection<E>): Boolean {
        val gone = order.filter { this.elements[it] !in elements }
        gone.forEach(::removeElementAt)
        return gone.isNotEmpty()
    }

    public fun trimToSize(maxSize: Int) {
        while (size > maxSize) removeElementAt(order.first())
    }

    public fun clear(): Unit = trimToSize(0)

    @Suppress("UNCHECKED_CAST")
    public fun asMutableSet(): MutableSet<E> = order.mapTo(LinkedHashSet()) { elements[it] as E }

    private fun link() {
        tail = order.firstOrNull() ?: NONE
        nodes = LongArray(elements.size)
        metadata = LongArray(elements.size / Long.SIZE_BYTES + 1) { EMPTY }
        order.forEachIndexed { at, slot ->
            nodes[slot] = (order.getOrNull(at + 1) ?: NONE).toLong() shl 31
            val word = slot / Long.SIZE_BYTES
            metadata[word] = metadata[word] and (0xffL shl (slot % Long.SIZE_BYTES * Byte.SIZE_BITS)).inv()
        }
    }
}

public fun <E> mutableOrderedScatterSetOf(): MutableOrderedScatterSet<E> = MutableOrderedScatterSet()
