package studio.surfaces.hearing

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import studio.kernel.Graphemes

/** One line of the record. [spokenMs] is how long the words took; without it the line is simply there. */
@Immutable
@Suppress("LongParameterList")
internal data class RecordRow(
    val number: Int,
    val who: String,
    val words: String,
    val time: String = "",
    val stamp: String = "",
    val struck: Boolean = false,
    val ours: Boolean = false,
    val spokenMs: Long = AT_ONCE,
)

/** What he saw between two lines, [after] so many of them. No clerk wrote it: it has no number and nothing answers it. */
@Immutable
internal data class RecordAside(
    val after: Int,
    val words: String,
)

/** [asked] is the number of the line that a paper is put to when he names none: the last thing the other side said. */
internal data class RecordSheet(
    val title: String,
    val rows: PersistentList<RecordRow>,
    val asked: Int? = null,
    /** Somebody draws breath for the next line. */
    val breath: Breath? = null,
    val asides: PersistentList<RecordAside> = persistentListOf(),
) {
    /** The next line has its number and its place before anybody has said it. */
    val coming: RecordRow? = breath?.let { RecordRow(rows.size + ONE, "", "") }

    /** All that stands on the page. */
    val lines: PersistentList<RecordRow> = coming?.let(rows::adding) ?: rows

    /** The page from top to bottom: places in [lines], and in between what stands there in pencil. */
    val page: List<Any> =
        buildList {
            val notes = asides.groupBy { it.after }
            addAll(notes[NONE].orEmpty())
            for (at in lines.indices) {
                add(at)
                addAll(notes[at + ONE].orEmpty())
            }
        }

    /** The line he answers, whether he took one or not. */
    fun answered(held: Int?): RecordRow? = (held ?: asked)?.let { rows.getOrNull(it - ONE) }
}

/** Where each written letter of [words] ends. A vowel sign stands on its letter and comes with it. */
internal fun letterEnds(words: String): IntArray {
    val ends = IntArray(Graphemes.count(words))
    var end = NONE
    for (letter in ends.indices) {
        end += Graphemes.take(words.substring(end), ONE).length
        ends[letter] = end
    }
    return ends
}

/** Every written letter takes the same time, a comma lets the speaker breathe and the end of a sentence lets him think. */
internal class TypingPace(
    words: String,
    val durationMs: Long,
    ends: IntArray = letterEnds(words),
) {
    private val due = LongArray(ends.size)

    init {
        var spent = AT_ONCE
        for (i in ends.indices) {
            spent += LETTER
            due[i] = spent
            spent += rest(words[ends[i] - ONE])
        }
        if (due.isNotEmpty()) {
            val whole = due.last()
            for (i in due.indices) due[i] = due[i] * durationMs / whole
        }
    }

    /** How many letters are on the page after [elapsedMs]. Called while drawing. */
    fun letters(elapsedMs: Long): Int {
        val at = due.binarySearch(elapsedMs)
        return if (at < NONE) at.inv() else at + ONE
    }

    private fun rest(letter: Char): Long =
        when (letter) {
            ',', ';', ':' -> BREATH
            '.', '?', '!', '…', '।' -> THOUGHT
            else -> AT_ONCE
        }
}

/**
 * The hand that types the newest line. A page reads it while drawing and never while composing, so a letter costs one draw.
 * Lines up to [settled] were on the record before the page was opened.
 */
@Stable
internal class RecordPen(
    settled: Int = NONE,
    private val cursor: Boolean = true,
) {
    private var line by mutableIntStateOf(settled)
    private var elapsed by mutableLongStateOf(FINISHED)
    private var lit by mutableStateOf(true)
    private var ahead by mutableIntStateOf(NONE)

    /** Nothing is typed and nothing blinks while this is set. */
    var stopped: Boolean by mutableStateOf(false)

    /** For the draw phase: letters of line [number] on the page, or all of them. */
    fun letters(
        number: Int,
        pace: TypingPace,
    ): Int =
        if (number > line) {
            NONE
        } else if (number < line) {
            ALL
        } else {
            pace.letters(elapsed)
        }

    /** Whether every letter of line [number] is on the page. A line that is still to come is not. */
    fun isWritten(number: Int): Boolean = number < line || (number == line && elapsed == FINISHED)

    /** A stopped cursor stands still and stays in sight. */
    fun showsCursor(number: Int): Boolean = cursor && number == line + ahead && (lit || stopped)

    /** While the room waits for an [answer], all that was said stands there and the cursor is at the place of the next line. */
    fun awaits(answer: Boolean) {
        ahead = if (answer) ONE else NONE
        if (answer && !stopped) elapsed = FINISHED
    }

    /** True when line [number] was still being typed. A stopped pen is not hurried either. */
    fun finish(number: Int): Boolean {
        val typing = number == line && elapsed < FINISHED
        if (typing && !stopped) elapsed = FINISHED
        return typing
    }

    suspend fun write(
        row: RecordRow,
        atOnce: Boolean,
    ) {
        if (row.number > line) {
            lit = true
            elapsed = if (atOnce || row.spokenMs == AT_ONCE) FINISHED else AT_ONCE
            line = row.number
        }
        var last = withFrameMillis { it }
        while (row.number == line && elapsed < row.spokenMs) {
            withFrameMillis { now ->
                if (!stopped && elapsed < row.spokenMs) elapsed += now - last
                last = now
            }
            // A page that waits asks for no frames.
            if (stopped) {
                snapshotFlow { stopped }.first { !it }
                last = withFrameMillis { it }
            }
        }
        elapsed = FINISHED
    }

    suspend fun blink() {
        while (cursor) {
            delay(BLINK_MS)
            snapshotFlow { stopped || elapsed < FINISHED }.first { !it }
            withFrameMillis { lit = !lit }
        }
    }
}

internal const val AT_ONCE = 0L
internal const val ONE = 1
internal const val NONE = 0
private const val ALL = Int.MAX_VALUE
private const val FINISHED = Long.MAX_VALUE
private const val LETTER = 2L
private const val BREATH = 6L
private const val THOUGHT = 14L
private const val BLINK_MS = 530L
