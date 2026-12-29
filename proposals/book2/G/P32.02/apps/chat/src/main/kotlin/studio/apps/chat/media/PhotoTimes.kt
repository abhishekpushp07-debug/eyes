package studio.apps.chat.media

import studio.kernel.StoryInstant

/** One opening of one revealed message. Reuse neither rows nor callbacks across openings. */
internal class PhotoTimes<M : Any>(
    private val message: M,
    sent: StoryInstant,
    words: Words,
    capture: Capture = Art(),
    format: (StoryInstant) -> String = { it.clock.format() },
) {
    data class Words(val taken: String, val sent: String, val device: String, val noCapture: String)

    sealed interface Capture {
        val device: String?
    }

    // The optional art "sent" string cannot override the message's story time.
    data class Art(val taken: String? = null, override val device: String? = null) : Capture
    data class Shutter(val storyTime: StoryInstant, override val device: String? = null) : Capture

    enum class Field { TAKEN, SENT }
    data class Choice<M : Any>(val message: M, val field: Field)
    class Row(val label: String, val value: String?, val field: Field? = null, val storyTime: StoryInstant? = null)

    val rows: List<Row> = buildList {
        val device = capture.device?.takeUnless(String::isBlank)
        when (capture) {
            is Art -> {
                val taken = capture.taken?.takeUnless(String::isBlank)
                if (taken != null) add(Row(words.taken, taken, Field.TAKEN))
                else if (device == null) add(Row(words.noCapture, null))
            }
            is Shutter -> add(Row(words.taken, format(capture.storyTime), Field.TAKEN, capture.storyTime))
        }
        add(Row(words.sent, format(sent), Field.SENT, sent))
        if (device != null) add(Row(words.device, device))
    }

    /** Resolve against the currently displayed panel, never translated text or a row number. */
    fun select(row: Row): Choice<M>? {
        val field = row.field ?: return null
        return if (rows.any { it === row }) Choice(message, field) else null
    }
}
