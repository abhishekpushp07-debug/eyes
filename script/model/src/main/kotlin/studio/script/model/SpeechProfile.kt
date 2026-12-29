package studio.script.model

import kotlinx.serialization.Serializable

/**
 * How long a voice needs. A breath is taken between two sentences, not after the last one. Three dots are a silence, and
 * it is heard: twice as long as somebody takes before they reply.
 */
@Serializable
public data class SpeechProfile(
    val wordsPerMinute: Int = 150,
    val answerPauseMs: Int = 500,
    val stopPauseMs: Int = 250,
) {
    init {
        require(wordsPerMinute > NONE && answerPauseMs >= NONE && stopPauseMs >= NONE)
    }

    public fun durationMs(text: String): Long {
        val words = text.split(space).filter { word -> word.any(Char::isLetterOrDigit) }
        if (words.isEmpty() && text.isNotBlank()) return SILENT_PAUSES * answerPauseMs
        val stops = words.dropLast(LAST).count { it.trimEnd(*closing).lastOrNull()?.let(STOPS::contains) == true }
        return words.size * MINUTE_MS / wordsPerMinute + stops.toLong() * stopPauseMs
    }
}

private const val NONE = 0
private const val LAST = 1
private const val SILENT_PAUSES = 2L
private const val MINUTE_MS = 60_000L
private const val STOPS = ".!?…।"
private val space = Regex("\\s+")
private val closing = charArrayOf('"', '\'', '”', '’', ')')
