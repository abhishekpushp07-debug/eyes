package android.os

object Build { object VERSION { @JvmField val SDK_INT = 36 } }

class Looper private constructor() {
    companion object {
        private val one = Looper()
        @JvmStatic fun myLooper(): Looper? = one
        @JvmStatic fun getMainLooper(): Looper = one
    }
}

object SystemClock {
    @JvmStatic fun uptimeMillis(): Long = System.nanoTime() / 1_000_000
    @JvmStatic fun elapsedRealtime(): Long = uptimeMillis()
}

object Trace {
    @JvmStatic fun beginSection(name: String) = Unit
    @JvmStatic fun endSection() = Unit
}
