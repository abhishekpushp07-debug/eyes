package studio.app.film

/** Store per title, separately from story state. Save InProgress before starting the decoder. */
internal sealed interface FilmView {
    data object New : FilmView
    data class InProgress(val positionMs: Long, val replay: Boolean) : FilmView
    data object Closed : FilmView
}

internal enum class FilmPhase { PLAYING, INTERRUPTED, OFFER, CLOSED }
internal enum class FilmInterruption { CALL, BACKGROUND }
internal enum class FilmExit { BEGIN_EPISODE, RETURN_TO_TITLE }

/** One visit, on the UI thread after comfort. The only output to navigation is takeExit(). */
internal class FilmGate(
    saved: FilmView,
    durationMs: Long?,
    replayRequested: Boolean = false,
    interruptions: Set<FilmInterruption> = emptySet(),
) {
    private val lastMs = (durationMs?.takeIf { it in 1L..120_000L } ?: 0L) - 1L
    private val blockers = interruptions.toMutableSet()
    private val replay = (saved as? FilmView.InProgress)?.replay ?: replayRequested
    private var playing = saved !is FilmView.InProgress && blockers.isEmpty()
    private var delivered = false

    var view: FilmView = when {
        lastMs < 0 || (saved == FilmView.Closed && !replay) -> FilmView.Closed
        saved is FilmView.InProgress -> saved.copy(positionMs = saved.positionMs.coerceIn(0L, lastMs))
        else -> FilmView.InProgress(0, replay)
    }
        private set

    val phase: FilmPhase
        get() = when {
            view == FilmView.Closed -> FilmPhase.CLOSED
            blockers.isNotEmpty() -> FilmPhase.INTERRUPTED
            playing -> FilmPhase.PLAYING
            else -> FilmPhase.OFFER
        }

    val canSkip get() = phase == FilmPhase.PLAYING || phase == FilmPhase.OFFER
    val wordsOn get() = view is FilmView.InProgress

    fun interrupt(reason: FilmInterruption, active: Boolean) {
        if (active) {
            blockers.add(reason)
            playing = false
        } else {
            blockers.remove(reason)
        }
    }

    fun resume() {
        if (phase == FilmPhase.OFFER) playing = true
    }

    fun position(ms: Long) {
        val current = view as? FilmView.InProgress ?: return
        if (phase == FilmPhase.PLAYING && ms in current.positionMs..lastMs) {
            view = current.copy(positionMs = ms)
        }
    }

    fun skip() {
        if (canSkip) view = FilmView.Closed
    }

    fun back() = skip()

    fun ended() {
        if (phase == FilmPhase.PLAYING) view = FilmView.Closed
    }

    fun fileMissing() {
        view = FilmView.Closed
    }

    fun takeExit(): FilmExit? {
        if (view != FilmView.Closed || blockers.isNotEmpty() || delivered) return null
        delivered = true
        return if (replay) FilmExit.RETURN_TO_TITLE else FilmExit.BEGIN_EPISODE
    }
}
