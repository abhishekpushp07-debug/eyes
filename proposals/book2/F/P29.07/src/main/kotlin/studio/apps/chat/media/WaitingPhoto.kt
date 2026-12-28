package studio.apps.chat.media

/** One object per photo. Apply each batch synchronously in order on the UI thread, using active time. */
internal class WaitingPhoto(private val binding: MediaOpen?) {
    /** Validated timing from the performed interaction and the title's viewing profile. */
    data class MediaOpen(val nudgeMs: Long, val fallbackMs: Long, val viewingMs: Long)
    enum class Input { ARRIVE, TICK, TAP, CLOSE }
    enum class Effect { NUDGE, ACT_MEDIA_OPEN, TIMEOUT, SHOW_VIEWER, CONTINUE }
    enum class Preview { GLASS, FLAT_TINT, OPEN }
    data class Bubble(val preview: Preview, val size: String? = null, val prompt: String? = null)

    private enum class Phase { ABSENT, CLOSED, NUDGED, VIEWING, RELEASED }
    private var phase = Phase.ABSENT
    private var since = 0L
    private var latest = 0L

    fun bubble(glass: Boolean, size: String, prompt: String): Bubble? = when (phase) {
        Phase.ABSENT -> null
        Phase.CLOSED, Phase.NUDGED -> Bubble(if (glass) Preview.GLASS else Preview.FLAT_TINT, size, prompt)
        Phase.VIEWING, Phase.RELEASED -> Bubble(Preview.OPEN)
    }

    fun handle(input: Input, activeMs: Long): List<Effect> {
        if (activeMs < latest || phase == Phase.RELEASED) return emptyList()
        if (phase == Phase.ABSENT) {
            if (input != Input.ARRIVE) return emptyList()
            latest = activeMs
            since = activeMs
            if (binding == null) return release()
            phase = Phase.CLOSED
            return emptyList()
        }
        if (input == Input.ARRIVE || binding == null) return emptyList()
        val elapsed = activeMs - since
        if (phase == Phase.VIEWING) {
            if (input == Input.TAP) return emptyList()
            latest = activeMs
            return if (input == Input.CLOSE || elapsed >= binding.viewingMs) release() else emptyList()
        }
        if (input == Input.CLOSE) return emptyList()
        latest = activeMs
        val event = when {
            elapsed >= binding.fallbackMs -> Effect.TIMEOUT
            input == Input.TAP -> Effect.ACT_MEDIA_OPEN
            phase == Phase.CLOSED && elapsed >= binding.nudgeMs -> {
                phase = Phase.NUDGED
                return listOf(Effect.NUDGE)
            }
            else -> return emptyList()
        }
        phase = Phase.VIEWING
        since = activeMs
        val actions = listOf(event, Effect.SHOW_VIEWER)
        return if (binding.viewingMs == 0L) actions + release() else actions
    }

    private fun release(): List<Effect> {
        phase = Phase.RELEASED
        return listOf(Effect.CONTINUE)
    }
}
