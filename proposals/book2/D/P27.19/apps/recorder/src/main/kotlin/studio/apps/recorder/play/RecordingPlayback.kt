package studio.apps.recorder.play

import java.util.IdentityHashMap

/**
 * One recording, one resolved path. A reveal callback selects live mode.
 * Only the director starts and completes live lines. Playback time never
 * publishes a row or gives access to a future line.
 */
internal class RecordingPlayback private constructor(
    private val track: Track,
    clip: Selection.Occurrence?,
    soundOn: Boolean,
    private val reveal: ((Caption) -> Unit)?,
    private val clockMs: (() -> Long)?,
) : Playback {
    constructor(
        track: Track,
        clip: Selection.Occurrence? = null,
        soundOn: Boolean = true,
        reveal: ((Caption) -> Unit)? = null,
    ) : this(track, clip, soundOn, reveal, null)

    /** Muted playback accepts a clock instead of a media grant or host deltas. */
    constructor(track: Track, clockMs: () -> Long, reveal: ((Caption) -> Unit)? = null) :
        this(track, null, false, reveal, clockMs)

    data class Caption(val markMs: Long, val text: String)

    /** Retain one host-approved identity per bound path, including across screen replacement. */
    class VoicePath(
        val thread: String,
        val branch: String,
        val asset: String,
        val written: Track? = null,
    ) {
        init {
            require(thread.isNotBlank() && branch.isNotBlank() && asset.isNotBlank())
        }
    }

    /** Bound to one asset on the voice bus. Play stops at the exclusive end.
     * Seek preserves pause. Fade cuts only the current play request. */
    interface VoiceClip {
        /** Immutable host metadata. Plain clips cannot claim a branch-bound track. */
        val voicePath: VoicePath? get() = null
        val positionMs: Long
        fun play(fromMs: Long, untilMs: Long)
        fun pause()
        fun seek(toMs: Long)
        fun fadeOut(durationMs: Long)
        /** True only when this handle's output has stopped, including any fade. */
        fun confirmSilence(): Boolean
        fun release()
    }

    /** A host-created identity. Even equal recordings can have different media. */
    class Track private constructor(
        captions: List<Caption>,
        val durationMs: Long,
        val rows: List<RecordingView.Entry>?,
        val voicePath: VoicePath?,
    ) {
        constructor(captions: List<Caption>, durationMs: Long, voicePath: VoicePath? = null) :
            this(captions, durationMs, null, voicePath)

        companion object {
            fun finished(
                entries: List<RecordingView.Entry>,
                durationMs: Long,
                voicePath: VoicePath? = null,
            ): Track {
                val rows = buildList { addAll(entries) }
                val lines = rows.filter { it.selectable }.map { Caption(it.offsetMs, it.text) }
                return Track(lines, durationMs, rows, voicePath)
            }
        }

        val lines = buildList { addAll(captions) }
        val hasVoiceMarks = lines.isNotEmpty() && lines.first().markMs >= 0 && lines.last().markMs < durationMs &&
            (1 until lines.size).all { lines[it - 1].markMs < lines[it].markMs }
    }

    private val lines = track.lines
    private val durationMs = track.durationMs
    private val cursor = Scrubber(durationMs, lines.map { it.markMs }, clockMs)
    override var isClosed = false
        private set
    private var attached = false

    override fun attach(rows: List<RecordingView.Entry>) {
        check(!isClosed && !attached && reveal == null)
        // Entry identity binds the resolved target, caption and marker to this opening.
        require(rows == track.rows)
        attached = true
    }

    private var seeking = false
    private var starting = false
    private var pausing = false
    private var hasStarted = false
    private var resumeAllowed = false
    private var completing = false
    private var samplingEnd = false
    private var pauseAfterStart = false
    private var completionAfterStart: (() -> Unit)? = null
    private var visible = true
    private var focused = !soundOn || clip == null
    private var next = 0
    private var active: Int? = null
    private var pressWindow: Any? = null
    private var sampleRevision = 0L
    private var confirmSeek: (() -> Boolean)? = null
    private var confirmSample: (() -> Boolean)? = null
    private var start = 0L
    private var end = durationMs

    init {
        require(lines.all { it.text.isNotBlank() })
        if (soundOn && clip != null) require(track.hasVoiceMarks)
    }

    /** One serialized host retains the selection outside both restorable copies. */
    class Selection {
        private val issued = IdentityHashMap<VoiceClip, Unit>()
        private var current: Occurrence? = null
        private var retire: (() -> Unit)? = null
        private var focused = false
        private var player: RecordingPlayback? = null
        private var busy = 0
        private var pendingStop: (() -> Unit)? = null
        private var uncertain = false

        fun focus(hasFocus: Boolean) {
            if (focused == hasFocus) return
            focused = hasFocus
            player?.focus(hasFocus)
        }

        fun select(track: Track, clip: VoiceClip): Occurrence {
            // A foreign path must neither spend this handle nor retire the current grant.
            check(!uncertain)
            require(clip.voicePath === track.voicePath)
            // Reserve during a seek or final live sample. Claim only after the old stop succeeds.
            val replacing = busy == 1 && pendingStop == null && player?.let { it.seeking || it.samplingEnd } == true
            check(!uncertain && (busy == 0 || replacing) && issued.put(clip, Unit) == null)
            val next = Occurrence(track, clip)
            val previous = retire
            current = next
            player = null
            retire = { release(clip, false) }
            try {
                previous?.invoke()
            } finally {
                if (uncertain) withdraw()
            }
            return next
        }

        fun withdraw() {
            val previous = retire
            current = null
            player = null
            retire = null
            previous?.invoke()
        }

        /** Retain one host-approved finished track and its checkpoint outside screen copies. */
        inner class Finished(
            occurrence: String,
            val track: Track,
            openQuestion: () -> RecordingView.Question?,
            submit: (RecordingView.Request) -> Unit,
            private val isSelected: () -> Boolean,
        ) {
            constructor(
                occurrence: String,
                track: Track,
                openQuestion: () -> RecordingView.Question?,
                submit: (RecordingView.Request) -> Unit,
            ) : this(occurrence, track, openQuestion, submit, { true })

            private val screens = RecordingView.Selection(
                occurrence, requireNotNull(track.rows), track.durationMs,
                { checked(openQuestion) }, { if (selected()) submit(it) },
            )
            private var saving = false

            private fun selected(): Boolean {
                var valid = false
                try {
                    valid = isSelected()
                    return valid
                } finally {
                    if (!valid) screens.withdraw()
                }
            }

            // Question resolution and clip callbacks can change the selected history synchronously.
            private inline fun <T> checked(read: () -> T): T? {
                if (!selected()) return null
                val result = read()
                return if (selected()) result else null
            }

            fun replace(grant: Occurrence, copy: RecordingView.Selection.Saved? = null): RecordingView? {
                if (current !== grant || !grant.availableFor(track) || !track.hasVoiceMarks) return null
                return checked {
                    screens.replacePlayback(copy) {
                        RecordingPlayback(track, grant).apply {
                            confirmSeek = ::selected
                            confirmSample = { !saving || selected() }
                        }
                    }
                }
            }

            /** After withdrawing voice, restore the same checkpoint on the silent cursor. */
            fun replaceMuted(
                copy: RecordingView.Selection.Saved? = null,
                clockMs: () -> Long,
            ): RecordingView? {
                if (current != null || uncertain || busy != 0) return null
                return checked { screens.replace(copy, clockMs) }
            }

            fun save(view: RecordingView): RecordingView.Selection.Saved? {
                if (busy != 0 || uncertain || saving) return null
                saving = true
                try {
                    return checked { screens.save(view) }
                } catch (failure: Throwable) {
                    // A failed final sample can hide a changed hit. Retire before stop calls back.
                    try {
                        screens.withdraw()
                    } catch (stop: Throwable) {
                        if (stop !== failure) failure.addSuppressed(stop)
                    }
                    throw failure
                } finally {
                    saving = false
                }
            }

            fun withdraw() = screens.withdraw()
        }

        inner class Occurrence(private val track: Track, private val clip: VoiceClip) {
            private var claimed = false

            fun availableFor(request: Track) =
                !uncertain && busy == 0 && current === this && request === track && !claimed

            fun claim(request: Track, owner: RecordingPlayback): VoiceClip {
                check(availableFor(request) && owner.claiming === this)
                owner.claiming = null
                claimed = true
                player = owner
                owner.focused = focused
                owner.output = ::output
                owner.stopping = { command -> stopping(owner, command) }
                owner.release = { pause ->
                    if (busy == 0) release(clip, pause) else pendingStop = { release(clip, pause) }
                }
                retire = owner::close
                return clip
            }
        }

        private fun stopping(owner: RecordingPlayback, command: () -> Unit) = output {
            owner.pausing = true
            try {
                command()
            } catch (failure: Throwable) {
                // A lost pause or silence reply invalidates both a queued stop and a later close.
                uncertain = true
                pendingStop = null
                owner.release = null
                owner.close()
                throw failure
            } finally {
                owner.pausing = false
            }
        }

        // A withdrawn clip can still commit a command before returning to the writer.
        private fun output(command: () -> Unit) {
            busy++
            val result = runCatching(command)
            busy--
            if (busy == 0) {
                val stop = pendingStop
                pendingStop = null
                try {
                    stop?.invoke()
                } catch (failure: Throwable) {
                    val original = result.exceptionOrNull() ?: throw failure
                    if (failure !== original) original.addSuppressed(failure)
                }
            }
            result.getOrThrow()
        }

        private fun release(clip: VoiceClip, pause: Boolean) {
            busy++
            var released = false
            try {
                if (pause) clip.pause()
                // A paused cursor, an end mark or a requested fade cannot prove silence.
                check(clip.confirmSilence()) { "Voice stop unconfirmed" }
                clip.release()
                released = true
            } finally {
                if (!released) uncertain = true
                busy--
            }
        }
    }

    private lateinit var output: (() -> Unit) -> Unit
    private lateinit var stopping: (() -> Unit) -> Unit
    private var release: ((Boolean) -> Unit)? = null
    private var claiming = if (soundOn) clip else null
    private val voice = claiming?.claim(track, this)
    override val lengthMs get() = cursor.lengthMs
    override val ticksMs: List<Long>
        get() {
            check(reveal == null)
            return cursor.ticksMs
        }
    override val activeTick get() = if (reveal == null) cursor.activeTick else null
    override val playing get() = cursor.playing
    override val positionMs get() = cursor.positionMs
    override val hasSound get() = voice != null
    val highlighted: Caption?
        get() = if (reveal == null) cursor.activeTick?.let(lines::get) else null

    override fun play() {
        if (isClosed || seeking || starting || pausing || playing || !visible || !focused) return
        if (reveal != null && (active == null || positionMs >= end)) return
        if (voice != null && hasStarted) {
            // The previous span may still be draining, even at its exclusive end.
            var silent = false
            resumeAllowed = true
            stopping { silent = voice.confirmSilence() }
            if (!silent || !resumeAllowed || isClosed) return
        }
        cursor.play()
        if (playing && active != null) pressWindow = Any()
        if (playing && voice != null) output {
            starting = true
            hasStarted = true
            try {
                voice.play(positionMs, end)
            } catch (failure: Throwable) {
                // A lost start reply can follow committed sound. Retire before the deferred stop.
                close()
                throw failure
            } finally {
                starting = false
                if (pauseAfterStart) {
                    pauseAfterStart = false
                    if (!isClosed) stopping(voice::pause)
                }
            }
        }
        val finish = completionAfterStart
        completionAfterStart = null
        finish?.invoke()
    }

    override fun advanceBy(elapsedMs: Long) {
        require(elapsedMs >= 0)
        check(clockMs == null)
        if (!playing) return
        if (voice != null) {
            // Reading the transport can synchronously seek, finish a line or sample a newer frame.
            val revision = ++sampleRevision
            val sample = voice.positionMs
            // A release callback can restore the old history before save returns.
            if (confirmSample?.invoke() == false) return
            if (!playing || revision != sampleRevision) return
            cursor.seek(sample.coerceIn(start, end))
        } else cursor.advanceBy(minOf(elapsedMs, end - positionMs))
        if (positionMs == end) cursor.pause()
    }

    override fun frame() {
        if (clockMs == null) advanceBy(0) else sampleClock(stop = false)
    }

    private fun sampleClock(stop: Boolean) {
        if (!playing) return
        if (stop) cursor.pause() else cursor.frame()
        // A delayed frame can span several lines. The director owns the next one.
        if (positionMs >= end && end < lengthMs) {
            cursor.pause()
            cursor.seek(end)
        }
    }

    override fun pause() {
        pressWindow = null
        resumeAllowed = false
        if (!playing || samplingEnd) return
        // Focus can leave before the transport has installed this start. Its old position is stale.
        if (starting) {
            cursor.pause()
            pauseAfterStart = true
            return
        }
        sampleBeforeStop()
        if (!playing) return
        cursor.pause()
        if (voice != null) stopping(voice::pause)
    }

    private fun sampleBeforeStop() {
        when {
            clockMs != null -> sampleClock(stop = true)
            voice == null -> advanceBy(0)
            else -> output {
                samplingEnd = true
                try {
                    advanceBy(0)
                } catch (failure: Throwable) {
                    // Retire before draining the stop. A failed stop must not mask this read.
                    close()
                    throw failure
                } finally {
                    samplingEnd = false
                }
            }
        }
    }

    private fun focus(hasFocus: Boolean) {
        if (voice == null) return
        focused = hasFocus
        if (!hasFocus) pause()
    }

    fun visible(onScreen: Boolean) {
        visible = onScreen
        if (!onScreen) pause()
    }

    fun seekLine(index: Int) = seek(lines[index].markMs)

    override fun seek(offsetMs: Long) {
        if (isClosed || seeking || pausing) return
        check(reveal == null)
        if (confirmSeek?.invoke() == false) return
        val target = offsetMs.coerceIn(0L, end)
        if (target == end) pause()
        if (isClosed) return
        sampleRevision++
        cursor.seek(target)
        if (voice == null) return
        var interrupted: Throwable? = null
        try {
            output {
                seeking = true
                try {
                    voice.seek(target)
                    // A direct row tap does not pass through Finished.replace.
                    if (confirmSeek?.invoke() == false) close()
                } catch (failure: Throwable) {
                    // Close the cursor now, then drain its stop once the seek has unwound.
                    interrupted = failure
                    close()
                } finally {
                    seeking = false
                }
            }
        } catch (stopFailure: Throwable) {
            val failure = interrupted ?: throw stopFailure
            if (stopFailure !== failure) failure.addSuppressed(stopFailure)
        }
        interrupted?.let { throw it }
    }

    override fun close() {
        if (isClosed) return
        isClosed = true
        completionAfterStart = null
        active = null
        pressWindow = null
        val wasPlaying = playing || starting || pauseAfterStart
        cursor.close()
        release?.invoke(wasPlaying)
    }

    fun beginLine(index: Int) {
        if (isClosed || pausing || completing) return
        check(reveal != null && active == null)
        require(index == next && index in lines.indices)
        active = index
        start = lines[index].markMs
        end = lines.getOrNull(index + 1)?.markMs ?: cursor.lengthMs
        cursor.seek(start)
        play()
    }

    fun finishLine(index: Int) {
        if (active == index) complete(index, false)
    }

    /** Immediate input only. Queued controls must capture their owning line. */
    fun hurry() {
        active?.let { complete(it, true) }
    }

    fun hurryAction(): () -> Unit {
        // Focus can return on the same line. A queued press belongs to just one play interval.
        val window = pressWindow
        return { if (window != null && window === pressWindow) active?.let { complete(it, true, window) } }
    }

    private fun complete(index: Int, hurried: Boolean, queued: Any? = null) {
        if (pausing) return
        if (starting) {
            // A synchronous line end is valid only once its start has returned.
            if (queued == null || completionAfterStart == null) completionAfterStart = {
                if (queued == null || queued === pressWindow) complete(index, hurried, queued)
            }
            return
        }
        // A sample can rebind this line. Keep a failed cut reserved until the handle retires.
        completing = true
        active = null
        if (queued == null) pressWindow = null
        sampleBeforeStop()
        if (isClosed) return
        val cut = playing
        cursor.pause()
        if (cut && voice != null) {
            if (hurried && (queued == null || pressWindow === queued)) output { voice.fadeOut(40) }
            else stopping(voice::pause)
        }
        completing = false
        if (isClosed) return
        // Focus can leave and return inside the cut. Keep that line paused for its director.
        if (queued != null && pressWindow !== queued) {
            active = index
            return
        }
        pressWindow = null
        next++
        checkNotNull(reveal)(lines[index])
    }
}
