@file:Suppress("unused", "UNUSED_PARAMETER")

package java.util.regex

class PatternSyntaxException : IllegalArgumentException() {
    val description: String get() = standIn()
}

class Pattern private constructor() {
    fun matcher(text: CharSequence): Matcher = standIn()

    companion object {
        fun compile(pattern: String): Pattern = standIn()
    }
}

class Matcher private constructor() {
    fun find(): Boolean = standIn()

    fun group(): String = standIn()

    fun matches(): Boolean = standIn()

    fun region(from: Int, end: Int): Matcher = standIn()

    fun lookingAt(): Boolean = standIn()

    fun start(): Int = standIn()

    fun start(group: String): Int = standIn()

    fun end(): Int = standIn()
}
