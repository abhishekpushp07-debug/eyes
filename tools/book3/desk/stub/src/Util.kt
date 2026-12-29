package android.util

object Log {
    @JvmStatic fun e(tag: String?, text: String?, fault: Throwable? = null): Int = 0.also { System.err.println("$tag: $text") }
    @JvmStatic fun w(tag: String?, text: String?, fault: Throwable? = null): Int = e(tag, text, fault)
}
