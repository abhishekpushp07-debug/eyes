package studio.surfaces.unlock

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/** A code can be sent, was sent before, or is only a slip of the finger. A slip and a repeat cost nothing. */
internal sealed interface PadTry {
    data class Send(
        val code: String,
    ) : PadTry

    data object KnownWrong : PadTry

    data object TooShort : PadTry
}

/** The keys pressed so far on somebody else's lock. Digits send themselves at full length, a pattern when the finger lifts. */
internal data class PadState(
    val pattern: Boolean,
    val length: Int,
    val keys: PersistentList<Int> = persistentListOf(),
    val refused: PersistentSet<String> = persistentSetOf(),
) {
    private val code: String get() = keys.joinToString("")
    val full: Boolean get() = !pattern && keys.size >= length

    /** A pattern takes each dot once, and takes the free dot that lies exactly between two others. */
    fun press(key: Int): PadState =
        when {
            !pattern -> if (full) this else copy(keys = keys.adding(key))
            key in keys -> this
            else -> copy(keys = keys.addingAll(listOfNotNull(between(key), key)))
        }

    fun delete(): PadState = if (keys.isEmpty()) this else copy(keys = keys.removingAt(keys.lastIndex))

    /** Null while there is nothing to decide. The pad keeps its keys until [cleared], so the player sees what was tried. */
    fun attempt(): PadTry? =
        when {
            keys.isEmpty() || (!pattern && !full) -> null
            pattern && keys.size < length -> PadTry.TooShort
            code in refused -> PadTry.KnownWrong
            else -> PadTry.Send(code)
        }

    fun cleared(): PadState = copy(keys = persistentListOf())

    fun refuse(): PadState = copy(keys = persistentListOf(), refused = refused.adding(code))

    private fun between(next: Int): Int? {
        val last = keys.lastOrNull() ?: return null
        val (row, column) = cell(last)
        val (toRow, toColumn) = cell(next)
        if ((row + toRow) % HALF != EVEN || (column + toColumn) % HALF != EVEN) return null
        return dot((row + toRow) / HALF, (column + toColumn) / HALF).takeIf { it != last && it !in keys }
    }

    companion object {
        const val SIDE = 3
        private const val HALF = 2
        private const val EVEN = 0

        fun cell(dot: Int): Pair<Int, Int> = dot.dec() / SIDE to dot.dec() % SIDE

        fun dot(
            row: Int,
            column: Int,
        ): Int = (row * SIDE + column).inc()
    }
}
