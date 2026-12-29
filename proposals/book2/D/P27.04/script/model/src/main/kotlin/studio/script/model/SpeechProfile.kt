package studio.script.model

data class SpeechProfile(
    val wordsPerMinute: Int = 150,
    val answerPauseMs: Int = 500,
    val stopPauseMs: Int = 250,
) {
    init {
        require(wordsPerMinute in 110..190 && answerPauseMs in 200..1500 && stopPauseMs >= 0) {
            "SEMANTIC_SPEECH_RANGE"
        }
    }

    /** Spoken time only. The director applies the answer pause before the line. */
    fun durationMs(text: String): Long {
        var words = 0L
        var stops = 0L
        var inWord = false
        var atStop = false
        for (c in text) {
            when {
                c.isWhitespace() -> {
                    if (atStop) stops++
                    inWord = false
                    atStop = false
                }
                c.isLetterOrDigit() -> {
                    if (!inWord) words++
                    inWord = true
                    atStop = false
                }
                c == '.' && inWord -> atStop = true
            }
        }
        if (atStop) stops++
        return (words * 60_000L + wordsPerMinute / 2) / wordsPerMinute + stops * stopPauseMs
    }
}
