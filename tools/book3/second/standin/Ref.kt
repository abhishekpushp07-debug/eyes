@file:Suppress("unused", "UNUSED_PARAMETER")

package java.lang.ref

class WeakReference<T : Any>(value: T?) {
    fun get(): T? = standIn()
}
