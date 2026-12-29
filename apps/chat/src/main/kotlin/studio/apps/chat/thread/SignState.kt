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

private const val APART = "  "
private const val CLOSER = " "

/** So long it stands at least, once it is there: long enough to look up from the keyboard and to look twice. */
internal const val SIGN_STAYS_MS = 4_000L

/** An answer is read out this long after it came, and the sign after it. */
private const val ANSWER_READ_MS = ANNOUNCEMENT_WINDOW_MS + SIGN_AFTER_MS

/**
 * What stands under the name. [shown] is one text for both words, so neither can be larger or brighter than the other.
 * [short] is there while two words stand: they may be said shorter, but not cut. [spoken] belongs to the heading.
 */
internal data class PresenceLine(
    val shown: String,
    val spoken: String = shown,
    val short: String? = null,
) {
    /** The wording that fits beside each other, closer together before the header grows. Else each word has its own line. */
    fun beside(
        room: Int,
        widthOf: (String) -> Int,
    ): String? = listOfNotNull(shown, short, short?.replace(APART, CLOSER)).firstOrNull { widthOf(it) <= room }
}

/**
 * [line] is what the header says about the person, [hers] whether that is that she is here, writing or not. While the
 * account is [signed] in and used it reads "online" once more, or for the first time, and never why. [again] is that
 * second word for the ear, which could take the same word twice for a stutter.
 */
internal fun presenceLine(
    line: String,
    online: String,
    again: String,
    hers: Boolean,
    signed: Boolean,
): PresenceLine =
    when {
        !signed -> {
            PresenceLine(line)
        }

        !hers -> {
            PresenceLine(online)
        }

        else -> {
            PresenceLine(
                "$line$APART$online",
                if (line ==
                    online
                ) {
                    again
                } else {
                    "$line, $online"
                },
                "$online$APART$online",
            )
        }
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
