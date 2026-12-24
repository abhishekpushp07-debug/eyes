package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.Fold

@Immutable
internal class Transcript(
    raw: String?,
) {
    val text: String? = raw?.trim()?.removePair()?.takeUnless(String::isBlank)
    val available: Boolean get() = text != null
    val searchTokens: PersistentList<String> by lazy { text?.let(Fold::tokens).orEmpty().toPersistentList() }

    fun initiallyExpanded(
        titleDefault: Boolean,
        searchHit: Boolean,
        unavailable: Boolean,
    ): Boolean = available && (titleDefault || searchHit || unavailable)

    /** Remove only a matching outer pair. Nested quotations and authored whitespace stay intact. */
    private fun String.removePair(): String {
        if (length < PAIR) return this
        val lastQuote =
            when (first()) {
                '"' -> '"'
                '“' -> '”'
                '‘' -> '’'
                '\'' -> '\''
                '«' -> '»'
                else -> return this
            }
        return if (last() == lastQuote) substring(FIRST_CONTENT, lastIndex) else this
    }

    private companion object {
        const val PAIR = 2
        const val FIRST_CONTENT = 1
    }
}
