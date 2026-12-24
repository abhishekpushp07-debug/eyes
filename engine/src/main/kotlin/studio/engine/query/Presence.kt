package studio.engine.query

private const val NONE = 0L

internal sealed interface PresenceEvent {
    data object Online : PresenceEvent

    data class Seen(
        val written: String,
    ) : PresenceEvent

    data object Sent : PresenceEvent

    data object Removed : PresenceEvent
}

internal sealed interface PresenceLabel {
    data object Blank : PresenceLabel

    data object Online : PresenceLabel

    data class Seen(
        val written: String,
    ) : PresenceLabel
}

/** Fold only revealed events for this contact. Director time pauses with playback. */
internal data class Presence(
    private val explicit: PresenceLabel = PresenceLabel.Blank,
    private val untilMs: Long = Long.MIN_VALUE,
    private val removed: Boolean = false,
) {
    fun apply(
        event: PresenceEvent,
        directorMs: Long,
        lingerMs: Long,
    ): Presence {
        if (removed) return this
        return when (event) {
            PresenceEvent.Online -> {
                Presence(PresenceLabel.Online)
            }

            is PresenceEvent.Seen -> {
                if (event.written.isBlank()) Presence() else Presence(PresenceLabel.Seen(event.written))
            }

            PresenceEvent.Removed -> {
                Presence(removed = true)
            }

            PresenceEvent.Sent -> {
                val duration = lingerMs.coerceAtLeast(NONE)
                val until = if (directorMs > Long.MAX_VALUE - duration) Long.MAX_VALUE else directorMs + duration
                val retained = if (explicit == PresenceLabel.Online) explicit else PresenceLabel.Blank
                copy(explicit = retained, untilMs = until)
            }
        }
    }

    fun at(directorMs: Long): PresenceLabel =
        when {
            removed -> PresenceLabel.Blank
            directorMs < untilMs -> PresenceLabel.Online
            else -> explicit
        }
}
