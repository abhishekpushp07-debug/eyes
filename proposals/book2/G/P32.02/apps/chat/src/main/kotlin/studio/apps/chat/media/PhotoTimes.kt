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
    capture: Art,
    takenAt: StoryInstant? = null,
    private val current: () -> Boolean = { true },
) {
    constructor(
        message: M,
        sent: StoryInstant,
        words: Words,
        capture: Art = Art(),
        format: (StoryInstant) -> String = { it.clock.format() },
    ) : this(message, sent, words, format, capture)

    data class Words(val taken: String, val sent: String, val device: String, val noCapture: String)

    // The optional art "sent" string cannot override the message's story time.
    data class Art(val taken: String? = null, val device: String? = null)
    data class Grant<M : Any>(
        val pin: PinId,
        val occurrence: M,
        val storyTime: StoryInstant,
        val device: String? = null,
    )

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
            return fromViewer(message, sent, grant.storyTime, grant.device, words, { true }, format)
        }

        fun <M : Any> fromViewer(
            message: M,
            sent: StoryInstant,
            taken: StoryInstant?,
            device: String?,
            words: Words,
            current: () -> Boolean,
            format: (StoryInstant) -> String,
        ): PhotoTimes<M>? {
            var valid = true
            fun live(): Boolean {
                if (valid && !current()) valid = false
                return valid
            }
            if (!live()) return null
            val guarded = { at: StoryInstant -> if (live()) format(at) else "" }
            return PhotoTimes(message, sent, words, guarded, Art(device = device), taken, ::live).takeIf { live() }
        }
    }

    enum class Field { TAKEN, SENT }
    sealed interface Selection<M : Any> { val message: M }
    data class Choice<M : Any>(override val message: M, val field: Field) : Selection<M>
    data class Ring<M : Any>(override val message: M, val x: Float, val y: Float) : Selection<M>
    class Row(val label: String, val value: String?, val field: Field? = null, val storyTime: StoryInstant? = null)

    val rows: List<Row> = buildList {
        val device = capture.device?.takeUnless(String::isBlank)
        val taken = takenAt?.let(format) ?: capture.taken?.takeUnless(String::isBlank)
        if (taken != null) add(Row(words.taken, taken, Field.TAKEN, takenAt))
        else if (device == null) add(Row(words.noCapture, null))
        add(Row(words.sent, format(sent), Field.SENT, sent))
        if (device != null) add(Row(words.device, device))
    }

    private var open = true
    private var selected: Selection<M>? = null

    fun dismiss() {
        open = false
        selected = null
    }

    private fun live(): Boolean {
        if (open && !current()) dismiss()
        return open
    }

    /** Resolve against the currently displayed panel, never translated text or a row number. */
    fun select(row: Row): Choice<M>? {
        val field = row.field ?: return null
        if (rows.none { it === row }) return null
        return select(Choice(message, field))
    }

    fun selectVisible(row: Row, attached: () -> Boolean) = selectVisible(attached) { select(row) }

    fun selectVisibleRing(x: Float, y: Float, attached: () -> Boolean) =
        selectVisible(attached) { selectRing(x, y) }

    private inline fun <T : Selection<M>> selectVisible(attached: () -> Boolean, pick: () -> T?): T? {
        val previous = selected
        val choice = pick() ?: return null
        // Page lookup can retire Info or the transform. Restore only if no newer pick won.
        val accepted = attached()
        if (selected !== choice) return null
        if (!accepted) selected = previous
        return choice.takeIf { accepted }
    }

    /** Normalized picture coordinates from tap or loupe lift. Hit testing stays with the image. */
    fun selectRing(x: Float, y: Float): Ring<M>? {
        if (x !in 0f..1f || y !in 0f..1f) return null
        return select(Ring(message, x, y))
    }

    private fun <T : Selection<M>> select(choice: T): T? {
        if (!open) return null
        // Lookup can synchronously select and confirm another target, leaving no selection behind.
        selected = choice
        return choice.takeIf { live() && selected === choice }
    }

    fun prepare(row: Row, attempt: DetailsAnswer.Attempt) = prepare(attempt) { select(row) }

    fun prepareRing(x: Float, y: Float, attempt: DetailsAnswer.Attempt) = prepare(attempt) { selectRing(x, y) }

    /** A delayed confirmation must still own the selection and the same live question attempt. */
    private fun <T : Selection<M>> prepare(
        attempt: DetailsAnswer.Attempt,
        pick: () -> T?,
    ): ((DetailsAnswer.Attempt?) -> T?)? {
        if (!attempt.available) return null
        val issued = attempt.dispatches
        val choice = pick() ?: return null
        if (issued != attempt.dispatches) {
            selected = null
            return null
        }
        return confirmation(choice, attempt)
    }

    /** Bind an immediate viewer pick to the same selection slot as prepare and prepareRing. */
    fun <T : Selection<M>> confirmation(
        choice: T,
        attempt: DetailsAnswer.Attempt,
    ): ((DetailsAnswer.Attempt?) -> T?)? {
        if (selected !== choice || !attempt.available) return null
        val issued = attempt.dispatches
        var used = false
        return confirm@{ current ->
            if (used || selected !== choice) return@confirm null
            used = true
            if (!live() || selected !== choice) return@confirm null
            selected = null
            choice.takeIf { current === attempt && attempt.available && issued == attempt.dispatches }
        }
    }
}
