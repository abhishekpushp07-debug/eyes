package studio.apps.chat.thread

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformLatest
import studio.apps.chat.composer.ANNOUNCEMENT_WINDOW_MS

/** The time between the player's message leaving the field and the word under the name. */
internal const val SIGN_AFTER_MS = 240L

/** So long it stands at least, once it is there: long enough to look up from the keyboard and to look twice. */
internal const val SIGN_STAYS_MS = 4_000L

/** An answer is read out this long after it came, and the sign after it. */
private const val ANSWER_READ_MS = ANNOUNCEMENT_WINDOW_MS + SIGN_AFTER_MS

/** [shown] is how she is, as always. [sign] is the line below it, only while somebody else is there on her account. */
internal data class PresenceLine(
    val shown: String,
    val sign: String? = null,
    /** Both of them, for the heading. */
    val spoken: String = shown,
)

/** [where] is the line of the sign: online, and on which phone. [both] is that line together with her own "online". */
internal class SignWords(
    val where: String,
    val both: String,
)

/** The line of the sign says where. It takes nothing from [line], which stays true: she is here, writing, or away. */
internal fun presenceLine(
    line: String,
    words: HeaderWords,
    signed: Boolean,
): PresenceLine {
    if (!signed) return PresenceLine(line)
    val where = words.sign.where
    val spoken =
        if (line ==
            words.online
        ) {
            words.sign.both
        } else {
            listOf(line, where).filter(String::isNotEmpty).joinToString()
        }
    return PresenceLine(line, where, spoken)
}

/** The sign of a message stands, or something stands after the message, or nobody has it open any more. */
internal enum class SignPhase { STANDS, PASSED, SHUT }

/** What one frame says about [message], the last one that had a sign. */
internal data class SignNow(
    val message: Int?,
    val phase: SignPhase,
)

/**
 * Is the word there? It comes [SIGN_AFTER_MS] after each message and goes with the next item, but not before it has stood
 * [SIGN_STAYS_MS]. When the window shuts it goes at once. One that already stands when the conversation is opened is there.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<SignNow>.afterTheMessage(clock: () -> Long): Flow<Boolean> =
    flow {
        val time = WordTime()
        val word =
            distinctUntilChanged().transformLatest { sign ->
                val now = clock()
                if (time.over(now)) emit(false)
                val from = time.since(sign, now) ?: return@transformLatest emit(false)
                delay(from - now)
                emit(true)
                if (sign.phase == SignPhase.STANDS) return@transformLatest
                delay(from + SIGN_STAYS_MS - clock())
                emit(false)
            }
        emitAll(word.distinctUntilChanged())
    }

/** A message that is sent while a word stands takes the word over without a gap. */
private class WordTime {
    private var visited = false
    private var message: Int? = null
    private var since: Long? = null

    /** The word that was there has stood its time, so the next one is a new one. */
    fun over(now: Long): Boolean = visited && stood(now)

    /** When the word came or will come. Null when there is none any more. */
    fun since(
        sign: SignNow,
        now: Long,
    ): Long? {
        val sent = sign.message != message
        since =
            when {
                sign.shut -> null
                sent -> if (visited) now + SIGN_AFTER_MS else now
                else -> since.takeUnless { stood(now) }
            }
        message = sign.message.takeUnless { sign.shut }
        visited = true
        return since
    }

    private fun stood(now: Long): Boolean = since.let { it == null || now >= it + SIGN_STAYS_MS }
}

/**
 * Is it being said? Once for a sign, after her answer has been read out, or when the word has stood its time and she has
 * not answered. Another message in between does not put it off.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<SignNow>.afterTheAnswer(clock: () -> Long): Flow<Boolean> =
    flow {
        var message: Int? = null
        var due: Long? = null
        val voice =
            distinctUntilChanged().transformLatest { sign ->
                val now = clock()
                emit(false)
                if (sign.message != message) due = due ?: (now + SIGN_AFTER_MS + SIGN_STAYS_MS)
                if (sign.phase == SignPhase.PASSED) due = due?.let { now + ANSWER_READ_MS }
                if (sign.shut) due = null
                message = sign.message.takeUnless { sign.shut }
                val at = due ?: return@transformLatest
                delay(at - now)
                due = null
                emit(true)
            }
        emitAll(voice.distinctUntilChanged())
    }

private val SignNow.shut: Boolean get() = phase == SignPhase.SHUT
