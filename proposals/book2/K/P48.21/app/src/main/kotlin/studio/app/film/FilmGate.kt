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

/** Restore only for the same visit. The title's Closed marker alone loses the exit destination. */
internal data class FilmVisit(val view: FilmView, val replay: Boolean, val delivered: Boolean) {
    init {
        require(view != FilmView.New)
        require(view !is FilmView.InProgress || (view.replay == replay && !delivered))
    }
}

/** One visit, on the UI thread after comfort. The only output to navigation is takeExit(). */
internal class FilmGate private constructor(
    saved: FilmView,
    durationMs: Long?,
    private val replay: Boolean,
    interruptions: Set<FilmInterruption>,
    private var delivered: Boolean,
) {
    constructor(
        saved: FilmView,
        durationMs: Long?,
        replayRequested: Boolean = false,
        interruptions: Set<FilmInterruption> = emptySet(),
    ) : this(
        if (saved == FilmView.Closed && replayRequested) FilmView.New else saved,
        durationMs, (saved as? FilmView.InProgress)?.replay ?: replayRequested, interruptions, false,
    )

    constructor(
        visit: FilmVisit,
        durationMs: Long?,
        interruptions: Set<FilmInterruption> = emptySet(),
    ) : this(visit.view, durationMs, visit.replay, interruptions, visit.delivered)

    /** One UI-thread owner per title. Only the current gate and its latest snapshot can transfer control. */
    class Host(private val initial: FilmView) {
        private var current: FilmGate? = null

        fun begin(
            durationMs: Long?,
            replayRequested: Boolean = false,
            interruptions: Set<FilmInterruption> = emptySet(),
        ): FilmGate? {
            val old = current
            if (old != null && !old.delivered) return null
            val saved = old?.view ?: initial
            if (replayRequested && saved != FilmView.Closed) return null
            val next = FilmGate(saved, durationMs, replayRequested, interruptions)
            return if (current === old) install(next) else null
        }

        fun restore(
            saved: FilmVisit,
            durationMs: Long?,
            interruptions: Set<FilmInterruption>? = null,
        ): FilmGate? {
            val old = current ?: return null
            fun fresh() = current === old && saved === old.latest &&
                saved.view == old.view && saved.delivered == old.delivered
            if (!fresh()) return null
            // Reading a host-supplied set can run callbacks, including delivery of the pending exit.
            val next = FilmGate(saved, durationMs, interruptions ?: old.blockers)
            return if (fresh()) install(next) else null
        }

        private fun install(next: FilmGate): FilmGate {
            current?.retired = true
            current = next
            return next
        }
    }

    private var retired = false
    private var latest: FilmVisit? = null
    private val lastMs = (durationMs?.takeIf { it in 1L..120_000L } ?: 0L) - 1L
    private val blockers = interruptions.toMutableSet()
    private var playing = saved !is FilmView.InProgress && blockers.isEmpty()

    var view: FilmView = when {
        lastMs < 0 || saved == FilmView.Closed -> FilmView.Closed
        saved is FilmView.InProgress -> saved.copy(positionMs = saved.positionMs.coerceIn(0L, lastMs))
        else -> FilmView.InProgress(0, replay)
    }
        private set

    fun checkpoint() = FilmVisit(view, replay, delivered).also { latest = it }

    val phase: FilmPhase
        get() = when {
            retired || view == FilmView.Closed -> FilmPhase.CLOSED
            blockers.isNotEmpty() -> FilmPhase.INTERRUPTED
            playing -> FilmPhase.PLAYING
            else -> FilmPhase.OFFER
        }

    val canSkip get() = phase == FilmPhase.PLAYING || phase == FilmPhase.OFFER
    val wordsOn get() = !retired && view is FilmView.InProgress

    fun interrupt(reason: FilmInterruption, active: Boolean) {
        if (retired) return
        if (active) {
            if (blockers.add(reason)) latest = null
            playing = false
        } else if (blockers.remove(reason)) {
            latest = null
        }
    }

    fun resume() {
        if (phase == FilmPhase.OFFER) {
            playing = true
            latest = null
        }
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
        if (!retired) view = FilmView.Closed
    }

    fun takeExit(): FilmExit? {
        if (retired || view != FilmView.Closed || blockers.isNotEmpty() || delivered) return null
        delivered = true
        return if (replay) FilmExit.RETURN_TO_TITLE else FilmExit.BEGIN_EPISODE
    }
}
