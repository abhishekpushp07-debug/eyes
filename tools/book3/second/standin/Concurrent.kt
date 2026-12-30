@file:Suppress("unused", "UNUSED_PARAMETER")

package java.util.concurrent

class ConcurrentHashMap<K, V> : HashMap<K, V>() {
    companion object {
        fun <T> newKeySet(): MutableSet<T> = standIn()
    }
}
