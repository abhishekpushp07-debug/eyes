@file:Suppress("unused", "UNUSED_PARAMETER")

package kotlin.collections

fun <K, V> Map<out K, V>.getOrDefault(key: K, default: V): V = standIn()

fun <K, V> MutableMap<K, V>.merge(key: K, value: V, join: (V, V) -> V): V = standIn()

/** Java compares strings by their UTF-16 units. The hash of a pack, and with it a saved game, hangs on that order. */
fun <K : Comparable<K>, V> Map<out K, V>.toSortedMap(): Map<K, V> = standIn()

fun <T : Comparable<T>> sortedSetOf(): MutableSet<T> = standIn()
