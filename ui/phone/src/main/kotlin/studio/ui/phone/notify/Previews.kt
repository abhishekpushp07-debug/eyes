package studio.ui.phone.notify

import studio.kernel.Graphemes

private const val NONE = 0
private val breaks = Regex("[\\r\\n\\u0085\\u2028\\u2029]+")

internal enum class PreviewSurface { LOCK, BANNER, SHADE, THREAD }

/** Phrases come from the active lexicon. The caller supplies only the revealed text of this message. */
internal data class PreviewSource(
    val original: String,
    val groupSender: String? = null,
    val mediaPhrase: String? = null,
    val deletedPhrase: String? = null,
    val lockKeeps: Boolean = false,
)

internal object Previews {
    const val MAX_LINES = 2

    fun text(
        source: PreviewSource,
        surface: PreviewSurface,
    ): String {
        val keep = source.lockKeeps && surface == PreviewSurface.LOCK
        val body = if (keep) source.original else source.deletedPhrase ?: source.mediaPhrase ?: source.original
        val name = source.groupSender?.trim()?.takeWhile { !it.isWhitespace() }
        val prefix = if (name.isNullOrEmpty() || surface == PreviewSurface.THREAD) "" else "$name: "
        return prefix + breaks.replace(body, " ")
    }

    /** The layout supplies the measured capacity of both lines together, including the ellipsis. */
    fun fit(
        text: String,
        capacity: Int,
    ): String {
        if (capacity <= NONE) return ""
        val fitted = Graphemes.take(text, capacity)
        return if (fitted.length == text.length) text else Graphemes.take(fitted, capacity.dec()) + "…"
    }
}
