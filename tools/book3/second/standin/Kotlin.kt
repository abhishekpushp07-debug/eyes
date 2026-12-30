@file:Suppress("unused", "UNUSED_PARAMETER")

package kotlin

/** Names the JVM compiler imports by itself. Compiled only, never run. */
internal fun standIn(): Nothing = throw NotImplementedError("compile only")

annotation class Synchronized

annotation class Volatile

annotation class JvmInline

annotation class JvmSynthetic

annotation class JvmName(val name: String)

inline fun <R> synchronized(lock: Any, block: () -> R): R = block()

class StackOverflowError : Error()

/** On another system its own arithmetic must give the very same numbers: saves are measured with them. */
object StrictMath {
    fun atan2(y: Double, x: Double): Double = standIn()

    fun toDegrees(angle: Double): Double = standIn()

    fun rint(value: Double): Double = standIn()
}

object Character {
    const val NON_SPACING_MARK: Byte = 6
    const val ENCLOSING_MARK: Byte = 7
    const val COMBINING_SPACING_MARK: Byte = 8
    const val OTHER_SYMBOL: Byte = 28

    fun charCount(point: Int): Int = standIn()

    fun isDigit(point: Int): Boolean = standIn()

    fun isLetterOrDigit(point: Int): Boolean = standIn()

    fun getType(point: Int): Int = standIn()

    fun toString(point: Int): String = standIn()
}
