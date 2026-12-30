@file:Suppress("PackageDirectoryMismatch", "unused")

package android.os

/** Old enough that the glass effects of a new phone stay off. */
object Build {
    object VERSION {
        const val SDK_INT: Int = 26
    }

    object VERSION_CODES {
        const val S: Int = 31
        const val TIRAMISU: Int = 33
    }
}

object SystemClock {
    fun uptimeMillis(): Long = System.nanoTime() / 1_000_000

    fun elapsedRealtime(): Long = uptimeMillis()
}

class Looper private constructor() {
    companion object {
        private val only = Looper()

        fun myLooper(): Looper = only

        fun getMainLooper(): Looper = only
    }
}

object Trace {
    fun beginSection(name: String) = Unit

    fun endSection() = Unit
}
