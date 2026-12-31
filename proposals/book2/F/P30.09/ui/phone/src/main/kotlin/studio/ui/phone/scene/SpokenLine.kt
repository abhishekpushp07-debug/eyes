package studio.ui.phone.scene

import studio.kernel.ContactId

/** One already-revealed beat. Keep the label, quote and tail together even inside a thread. */
internal class SpokenLine private constructor(
    val surface: Surface,
    label: String?,
    words: String,
    tail: String,
) {
    enum class Surface { SCENE, NARRATION_CARD }
    enum class Role { SPEAKER_LABEL, UPRIGHT_BODY, SERIF_ITALIC }

    data class Part(val role: Role, val text: String)

    val parts: List<Part> = buildList {
        if (!label.isNullOrBlank()) add(Part(Role.SPEAKER_LABEL, label))
        add(Part(Role.UPRIGHT_BODY, words))
        if (tail.isNotEmpty()) add(Part(Role.SERIF_ITALIC, tail))
    }

    companion object {
        /** Match the current cast by ID before resolving the label. Only an absent contact skips resolution. */
        fun <T : Any> heardFromCast(
            surface: Surface,
            speaker: ContactId,
            words: String,
            tail: String,
            contacts: List<T>,
            idOf: (T) -> ContactId,
            displayName: (T) -> String?,
        ): SpokenLine {
            var match: T? = null
            for (contact in contacts) {
                if (idOf(contact) != speaker) continue
                require(match == null) { "Duplicate speaker in cast" }
                match = contact
            }
            return SpokenLine(surface, match?.let(displayName), words, tail)
        }

        /** Legacy strict callbacks treat every NoSuchElementException as a miss. Prefer heardFromCast. */
        fun heard(
            surface: Surface,
            speaker: ContactId,
            words: String,
            tail: String,
            displayName: (ContactId) -> String?,
        ): SpokenLine {
            val label = try {
                displayName(speaker)
            } catch (_: NoSuchElementException) {
                // A strict cast lookup can miss a revealed speaker during a language change.
                null
            }
            return SpokenLine(surface, label, words, tail)
        }

        fun player(you: String, words: String, tail: String = ""): SpokenLine =
            SpokenLine(Surface.SCENE, you, words, tail)
    }
}
