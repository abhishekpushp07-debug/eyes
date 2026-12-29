package androidx.lifecycle

internal class WeakReference<T : Any>(reference: T) {
    private val held = java.lang.ref.WeakReference(reference)

    fun get(): T? = held.get()
}
