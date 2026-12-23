package studio.logging

import studio.kernel.LogEvent
import java.util.concurrent.ConcurrentHashMap

/** One warning per missing key per lexicon, even when multiple readers discover it at once. */
internal class MissingKeyLog {
    private val seen = ConcurrentHashMap.newKeySet<String>()

    fun report(key: String) {
        if (seen.add(key)) Log.w { LogEvent.LEXICON_MISSING_KEY }
    }
}
