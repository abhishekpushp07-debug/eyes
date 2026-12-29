@file:Suppress("unused", "UNUSED_PARAMETER")

package java.util.concurrent.atomic

class AtomicReference<T>(value: T? = null) {
    fun get(): T = standIn()

    fun set(value: T): Unit = standIn()

    fun compareAndSet(expected: T, value: T): Boolean = standIn()
}
