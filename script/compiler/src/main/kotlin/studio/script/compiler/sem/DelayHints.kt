package studio.script.compiler.sem

import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.Lexicons

public data class DelayHint(
    val storyMinutes: Int,
)

public class DelayHints(
    private val lexicon: Lexicon = Lexicons.defaults,
) {
    private val numbers = words(LexKeys.PACING_NUMBERS)
    private val seconds = words(LexKeys.PACING_SECONDS)
    private val units = seconds + words(LexKeys.PACING_MINUTES)
    private val later = words(LexKeys.PACING_LATER)
    private val passing = words(LexKeys.PACING_PASS)
    private val silence = words(LexKeys.PACING_SILENCE)

    public fun read(text: String): DelayHint? {
        val phrase =
            text
                .lowercase()
                .trim()
                .trimEnd('.', ':', '…')
                .replace('-', ' ')
        val parts = phrase.split(' ')
        val at = parts.indexOfFirst { it in units }
        if (at < FIRST) return null
        val tail = parts.drop(at.inc()).joinToString(" ")
        val delayed = tail.substringBefore(' ') in later
        val quiet = tail.isEmpty() && silence.any { phrase.startsWith(it) }
        if (!delayed && !quiet && tail !in passing && tail.isNotEmpty()) return null
        val amount = amount(parts.take(at))
        val minutes = if (parts[at] in seconds) amount.dec() / SECONDS_PER_MINUTE + FIRST else amount
        return DelayHint(minutes)
    }

    private fun amount(parts: List<String>): Int {
        val digits = parts.last().toIntOrNull()
        if (digits != null) return digits.coerceAtLeast(FIRST)
        val compound = numbers.indexOf(parts.takeLast(PAIR).joinToString(" ")).inc()
        if (compound >= FIRST) return compound
        return numbers.indexOf(parts.last()).inc().coerceAtLeast(FIRST)
    }

    private fun words(key: String) = lexicon.text(key).lowercase().split(',')

    private companion object {
        const val FIRST = 1
        const val PAIR = 2
        const val SECONDS_PER_MINUTE = 60
    }
}
