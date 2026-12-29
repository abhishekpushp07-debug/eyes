package studio.surfaces.unlock

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/** A code can be sent, was sent before, or has too few dots. A slip and a repeat cost nothing. */
internal sealed interface PadTry {
    data class Send(
        val code: String,
    ) : PadTry

    data object KnownWrong : PadTry

    data object TooShort : PadTry
}

/** The keys pressed so far on somebody else's lock. Nothing sends itself: a try costs minutes, and a slip of the finger must not. */
internal data class PadState(
    val pattern: Boolean,
    /** Digits: exactly so many. A pattern: at least so many, and like every phone it does not say how many it waits for. */
    val length: Int,
    val keys: PersistentList<Int> = persistentListOf(),
    val refused: PersistentSet<String> = persistentSetOf(),
    /** Why the last try cost nothing, until the next key. */
    val slip: PadTry? = null,
) {
    private val code: String get() = keys.joinToString("")
    val full: Boolean get() = !pattern && keys.size >= length

    /** A pattern takes each dot once, and takes the free dot that lies exactly between two others. */
    fun press(key: Int): PadState =
        when {
            !pattern -> if (full) this else copy(keys = keys.adding(key), slip = null)
            key in keys -> this
            else -> copy(keys = keys.addingAll(listOfNotNull(between(key), key)), slip = null)
        }

    fun delete(): PadState = if (keys.isEmpty()) this else copy(keys = keys.removingAt(keys.lastIndex))

    /** Null while there is nothing to decide. */
    fun attempt(): PadTry? =
        when {
            keys.isEmpty() || (!pattern && !full) -> null
            keys.size < length -> PadTry.TooShort
            code in refused -> PadTry.KnownWrong
            else -> PadTry.Send(code)
        }

    fun cleared(): PadState = copy(keys = persistentListOf(), slip = null)

    /** What costs nothing empties the hand at once. A code to send stays on the glass until the story has answered. */
    fun decided(): PadState = attempt().takeIf { it !is PadTry.Send }?.let { cleared().copy(slip = it) } ?: this

    /** The verdict names the code it is about: the player may have begun the next one already. */
    fun refuse(wrong: String): PadState = (if (code == wrong) cleared() else this).copy(refused = refused.adding(wrong))

    /** What was tried here on an earlier day is known too. */
    fun knowing(tried: Set<String>): PadState = copy(refused = refused.addingAll(tried))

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
