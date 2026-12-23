package studio.sim

import studio.kernel.ContactId
import studio.kernel.Graphemes
import studio.kernel.Hash

internal enum class CanonicalRoute {
    FIRST_RIGHT,
    WRONG_FIRST,
    FIXED_RANDOM,
}

/** Redact as items arrive. No raw text or reversible encoding is retained in the result. */
internal class Transcripts {
    private val output = StringBuilder()

    fun append(
        contextId: String,
        sender: ContactId?,
        kind: String,
        text: String,
    ) {
        val id = sender?.value
        require(slug.matches(contextId) && (id == null || slug.matches(id)) && code.matches(kind))
        val hash = Hash.sha256(text.encodeToByteArray()).short
        output
            .append(contextId)
            .append(' ')
            .append(id ?: "-")
            .append(' ')
            .append(kind)
            .append(' ')
            .append(Graphemes.count(text))
            .append(' ')
            .append(hash)
            .append('\n')
    }

    override fun toString(): String = output.toString()

    private companion object {
        val slug = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
        val code = Regex("[A-Za-z][A-Za-z0-9_.-]*")
    }
}
