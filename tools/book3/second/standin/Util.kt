@file:Suppress("unused", "UNUSED_PARAMETER")

package java.util

class Locale private constructor() {
    companion object {
        val ROOT: Locale get() = standIn()
    }
}

object Collections {
    fun <T> unmodifiableList(list: List<T>): List<T> = standIn()

    fun swap(list: MutableList<*>, first: Int, second: Int): Unit = standIn()
}

class BitSet {
    operator fun get(index: Int): Boolean = standIn()

    fun set(index: Int): Unit = standIn()

    fun set(from: Int, end: Int): Unit = standIn()
}
