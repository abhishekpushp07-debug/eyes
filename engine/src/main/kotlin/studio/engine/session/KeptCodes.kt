package studio.engine.session

import studio.engine.vm.Input
import studio.engine.vm.address
import studio.engine.vm.addressed
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Target

/**
 * How a replay writes a line that he keeps or lets go. What is dropped again leaves no trace in the result, so all of it
 * stands here, and the conversation and the pin by their names.
 */
internal object KeptCodes {
    fun write(input: Input.SavePin): List<Int> {
        val line = line(SAVE, input.thread, input.seq, input.part, input.episode)
        return if (input.episode == null) line else line + (input.evidence?.value?.code ?: NONE)
    }

    fun write(input: Input.DropPin): List<Int> = line(DROP, input.thread, input.seq, input.part, input.episode)

    /** Which line. Of an earlier evening its number too, and the letters of the part, none for the whole line. */
    private fun line(
        form: List<Int>,
        thread: ThreadId,
        seq: Int,
        part: Target?,
        episode: Int?,
    ): List<Int> =
        buildList {
            add(
                form[
                    if (episode != null) {
                        EARLIER
                    } else if (part != null) {
                        PART
                    } else {
                        WHOLE
                    },
                ],
            )
            add(thread.value.code)
            add(seq)
            if (episode != null) add(episode)
            if (part != null || episode != null) addWord(part?.address.orEmpty())
        }

    /** Null when [tag] is no such line. */
    fun read(
        tag: Int,
        codes: Iterator<Int>,
        limit: Int,
        threadOf: (Int) -> ThreadId,
        pinOf: (Int) -> PinId,
    ): Input? {
        val form = listOf(SAVE, DROP).find { tag in it } ?: return null
        val thread = threadOf(codes.next())
        val seq = codes.next()
        val episode = if (tag == form[EARLIER]) codes.next() else null
        val letters = if (tag == form[WHOLE]) "" else codes.nextWord(limit)
        val part = if (letters.isEmpty()) null else requireNotNull(addressed(letters))
        if (form === DROP) return Input.DropPin(thread, seq, part, episode)
        val evidence = if (episode == null) NONE else codes.next()
        return Input.SavePin(thread, seq, part, episode, if (evidence == NONE) null else pinOf(evidence))
    }

    private const val NONE = -1
    private const val WHOLE = 0
    private const val PART = 1
    private const val EARLIER = 2

    private const val SAVED = -5
    private const val DROPPED = -6
    private const val SAVED_PART = -14
    private const val DROPPED_PART = -15
    private const val SAVED_EARLIER = -18
    private const val DROPPED_EARLIER = -19
    private val SAVE = listOf(SAVED, SAVED_PART, SAVED_EARLIER)
    private val DROP = listOf(DROPPED, DROPPED_PART, DROPPED_EARLIER)
}

private const val EMPTY = 0

internal fun <T> List<T>.position(value: T): Int = indexOf(value).also { check(it in indices) }

internal fun MutableList<Int>.addWord(text: String) {
    add(text.length)
    text.mapTo(this) { it.code }
}

/** No size in a replay is larger than the replay. */
internal fun Iterator<Int>.nextSize(limit: Int): Int = next().also { require(it in EMPTY..limit) }

internal fun Iterator<Int>.nextWord(limit: Int): String = String(CharArray(nextSize(limit)) { next().toChar() })
