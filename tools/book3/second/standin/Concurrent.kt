@file:Suppress("unused", "UNUSED_PARAMETER")

package java.util.concurrent

interface ConcurrentMap<K, V> : MutableMap<K, V> {
    fun putIfAbsent(key: K, value: V): V?
}

class ConcurrentHashMap<K, V> : HashMap<K, V>(), ConcurrentMap<K, V> {
    override fun putIfAbsent(key: K, value: V): V? = standIn()

    companion object {
        fun <T> newKeySet(): MutableSet<T> = standIn()
    }
}
