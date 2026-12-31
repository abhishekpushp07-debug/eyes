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

/** Immutable facts from one verified installation. A missing film has no edition. */
internal data class FilmEdition(
    val version: String,
    val asset: String,
    val words: String,
    val seen: String,
    val durationMs: Long,
) {
    init {
        require(version.isNotBlank() && asset.isNotBlank() && words.isNotBlank() && seen.isNotBlank())
        require(asset != words && asset != seen && words != seen)
        require(durationMs in 1L..120_000L)
    }
}

internal data class FilmSave(val title: String, val edition: FilmEdition?, val visit: FilmVisit)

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
    class Host private constructor(
        private val initial: FilmView,
        private val title: String?,
        private val saved: FilmSave?,
    ) {
        constructor(initial: FilmView) : this(initial, null, null)

        constructor(title: String, saved: FilmSave? = null) : this(FilmView.New, title, saved) {
            require(title.isNotBlank())
        }

        private var current: FilmGate? = null
        private var edition: FilmEdition? = null

        /** Only the current gate can supply a title save. Never let a late callback relabel an old visit. */
        fun save(gate: FilmGate): FilmSave? {
            if (title == null || current !== gate) return null
            return FilmSave(title, edition, gate.checkpoint())
        }

        fun open(
            film: FilmEdition?,
            replayRequested: Boolean = false,
            interruptions: Set<FilmInterruption> = emptySet(),
        ): FilmGate? {
            if (title == null) return null
            return start(film?.durationMs, film, replayRequested, interruptions)
        }

        fun begin(
            durationMs: Long?,
            replayRequested: Boolean = false,
            interruptions: Set<FilmInterruption> = emptySet(),
        ): FilmGate? {
            if (title != null) return null
            return start(durationMs, null, replayRequested, interruptions)
        }

        private fun start(
            durationMs: Long?,
            film: FilmEdition?,
            replayRequested: Boolean,
            interruptions: Set<FilmInterruption>,
        ): FilmGate? {
            val old = current
            if (old != null && !old.delivered) return null
            val record = if (old == null) saved else null
            if (record != null && record.title != title) return null
            if (title != null && old != null && !replayRequested) return null
            val view = record?.visit?.view ?: old?.view ?: initial
            if (replayRequested && (view != FilmView.Closed || record?.visit?.delivered == false)) return null
            val next = if (record == null || replayRequested) {
                FilmGate(view, durationMs, replayRequested, interruptions)
            } else {
                // Changed or absent media consumes the visit without transferring the old position.
                FilmGate(record.visit, durationMs.takeIf { film == record.edition }, interruptions)
            }
            return if (current === old) install(next, film) else null
        }

        fun restore(
            saved: FilmVisit,
            durationMs: Long?,
            interruptions: Set<FilmInterruption>? = null,
        ): FilmGate? {
            if (title != null) return null
            return replace(saved, durationMs, null, interruptions)
        }

        fun replaceFilm(
            saved: FilmVisit,
            film: FilmEdition?,
            interruptions: Set<FilmInterruption>? = null,
        ): FilmGate? {
            if (title == null) return null
            return replace(saved, film?.takeIf { it == edition }?.durationMs, film, interruptions)
        }

        private fun replace(
            saved: FilmVisit,
            durationMs: Long?,
            film: FilmEdition?,
            interruptions: Set<FilmInterruption>?,
        ): FilmGate? {
            val old = current ?: return null
            fun fresh() = current === old && saved === old.latest &&
                saved.view == old.view && saved.delivered == old.delivered
            if (!fresh()) return null
            // Reading a host-supplied set can run callbacks, including delivery of the pending exit.
            val next = FilmGate(saved, durationMs, interruptions ?: old.blockers)
            return if (fresh()) install(next, film) else null
        }

        private fun install(next: FilmGate, film: FilmEdition?): FilmGate {
            current?.retired = true
            current = next
            edition = film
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
