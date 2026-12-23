package studio.apps.evidence

import studio.apps.evidence.board.HeldPin

/** The action does not take an anchor or a bubble id. All bubbles get the same affordance. */
internal fun attachAction(
    proofOpenInThread: Boolean,
    label: String,
): String? = label.takeIf { proofOpenInThread }

internal fun tileDescription(
    pin: HeldPin,
    alreadyShown: Boolean,
    shownLabel: String,
): String =
    listOfNotNull(pin.title, pin.source.label, shownLabel.takeIf { alreadyShown })
        .filter { it.isNotBlank() }
        .joinToString(", ")

/** Seed from the last announced grant on restore, independently of Compose recompositions. */
internal class GrantAnnouncements(
    private var lastSequence: Long,
) {
    fun announce(
        sequence: Long,
        title: String,
        format: (String) -> String,
        speak: (String) -> Unit,
    ) {
        if (sequence <= lastSequence) return
        lastSequence = sequence
        speak(format(title))
    }
}
