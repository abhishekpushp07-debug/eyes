package studio.apps.chat.media

import studio.apps.chat.answer.DetailsAnswer
import studio.kernel.PinId
import studio.kernel.StoryInstant

/** One opening of one revealed message. Reuse neither rows nor callbacks across openings. */
internal class PhotoTimes<M : Any> private constructor(
    private val message: M,
    sent: StoryInstant,
    words: Words,
    format: (StoryInstant) -> String,
    capture: Capture,
) {
    constructor(
        message: M,
        sent: StoryInstant,
        words: Words,
        capture: Art = Art(),
        format: (StoryInstant) -> String = { it.clock.format() },
    ) : this(message, sent, words, format, capture)

    data class Words(val taken: String, val sent: String, val device: String, val noCapture: String)

    sealed interface Capture {
        val device: String?
    }

    // The optional art "sent" string cannot override the message's story time.
    data class Art(val taken: String? = null, override val device: String? = null) : Capture
    data class Grant<M : Any>(
        val pin: PinId,
        val occurrence: M,
        val storyTime: StoryInstant,
        override val device: String? = null,
    ) : Capture

    companion object {
        /** The host supplies only revealed grants. A pin can recur, even at the same clock time. */
        fun <M : Any> shutter(
            message: M,
            pin: PinId,
            sent: StoryInstant,
            words: Words,
            revealed: Iterable<Grant<M>>,
            format: (StoryInstant) -> String = { it.clock.format() },
        ): PhotoTimes<M>? {
            val grant = revealed.singleOrNull { it.pin == pin && it.occurrence == message } ?: return null
            return PhotoTimes(message, sent, words, format, grant)
        }
    }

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
            is Grant<*> -> add(Row(words.taken, format(capture.storyTime), Field.TAKEN, capture.storyTime))
        }
        add(Row(words.sent, format(sent), Field.SENT, sent))
        if (device != null) add(Row(words.device, device))
    }

    private var open = true
    private var selected: Choice<M>? = null

    fun dismiss() {
        open = false
        selected = null
    }

    /** Resolve against the currently displayed panel, never translated text or a row number. */
    fun select(row: Row): Choice<M>? {
        val field = row.field ?: return null
        if (!open || rows.none { it === row }) return null
        return Choice(message, field).also { selected = it }
    }

    /** A delayed confirmation must still own the selection and the same live question attempt. */
    fun prepare(row: Row, attempt: DetailsAnswer.Attempt): ((DetailsAnswer.Attempt?) -> Choice<M>?)? {
        if (!attempt.available) return null
        val choice = select(row) ?: return null
        val issued = attempt.dispatches
        return confirm@{ current ->
            if (selected !== choice) return@confirm null
            selected = null
            choice.takeIf { current === attempt && attempt.available && issued == attempt.dispatches }
        }
    }
}
