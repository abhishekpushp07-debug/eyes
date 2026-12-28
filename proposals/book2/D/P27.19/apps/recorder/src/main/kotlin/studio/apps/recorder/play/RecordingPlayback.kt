package studio.apps.recorder.play

import java.util.IdentityHashMap

/**
 * One recording, one resolved path. A reveal callback selects live mode.
 * Only the director starts and completes live lines. Playback time never
 * publishes a row or gives access to a future line.
 */
internal class RecordingPlayback(
    track: Track,
    clip: Selection.Occurrence? = null,
    soundOn: Boolean = true,
    private val reveal: ((Caption) -> Unit)? = null,
) : Playback {
    data class Caption(val markMs: Long, val text: String)

    /** Bound to one asset on the voice bus. Play stops at the exclusive end.
     * Seek preserves pause. Fade cuts only the current play request. */
    interface VoiceClip {
        val positionMs: Long
        fun play(fromMs: Long, untilMs: Long)
        fun pause()
        fun seek(toMs: Long)
        fun fadeOut(durationMs: Long)
        fun release()
    }

    /** A host-created identity. Even equal recordings can have different media. */
    class Track(captions: List<Caption>, val durationMs: Long) {
        val lines = buildList { addAll(captions) }
    }

    private val lines = track.lines
    private val durationMs = track.durationMs
    private val cursor = Scrubber(durationMs, lines.map { it.markMs })
    private var closed = false
    private var visible = true
    private var focused = true
    private var next = 0
    private var active: Int? = null
    private var start = 0L
    private var end = durationMs

    init {
        require(lines.all { it.text.isNotBlank() })
        if (soundOn && clip != null) {
            require(lines.isNotEmpty() && lines.last().markMs < durationMs)
            require(lines.zipWithNext().all { (a, b) -> a.markMs < b.markMs })
        }
    }

    /** One serialized host retains the selection outside both restorable copies. */
    class Selection {
        private val issued = IdentityHashMap<VoiceClip, Unit>()
        private var current: Occurrence? = null
        private var retire: (() -> Unit)? = null

        fun select(track: Track, clip: VoiceClip): Occurrence {
            check(issued.put(clip, Unit) == null)
            val next = Occurrence(track, clip)
            val previous = retire
            current = next
            retire = clip::release
            previous?.invoke()
            return next
        }

        fun withdraw() {
            val previous = retire
            current = null
            retire = null
            previous?.invoke()
        }

        inner class Occurrence(private val track: Track, private val clip: VoiceClip) {
            private var claimed = false

            fun claim(request: Track, owner: RecordingPlayback): VoiceClip {
                check(current === this && request === track && !claimed)
                claimed = true
                retire = owner::close
                return clip
            }
        }
    }

    private val voice = if (soundOn) clip?.claim(track, this) else null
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
        if (closed || playing || !visible || !focused) return
        if (reveal != null && (active == null || positionMs >= end)) return
        cursor.play()
        if (playing) voice?.play(positionMs, end)
    }

    override fun advanceBy(elapsedMs: Long) {
        require(elapsedMs >= 0)
        if (!playing) return
        if (voice != null) {
            val sample = voice.positionMs
            if (closed) return
            cursor.seek(sample.coerceIn(start, end))
        } else cursor.advanceBy(minOf(elapsedMs, end - positionMs))
        if (positionMs == end) cursor.pause()
    }

    override fun pause() {
        if (!playing) return
        advanceBy(0)
        if (!playing) return
        cursor.pause()
        voice?.pause()
    }

    fun focus(hasFocus: Boolean) {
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
        if (closed) return
        check(reveal == null)
        val target = offsetMs.coerceIn(0L, end)
        if (target == end) pause()
        if (closed) return
        cursor.seek(target)
        voice?.seek(target)
    }

    override fun close() {
        if (closed) return
        closed = true
        active = null
        val wasPlaying = playing
        cursor.close()
        try {
            if (wasPlaying) voice?.pause()
        } finally {
            voice?.release()
        }
    }

    fun beginLine(index: Int) {
        if (closed) return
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
        val owner = active
        // Each index can start only once within this playback instance.
        return { if (owner != null && owner == active) hurry() }
    }

    private fun complete(index: Int, hurried: Boolean) {
        // Consume the line before sampling. The clip can call back synchronously.
        active = null
        advanceBy(0)
        if (closed) return
        val cut = playing
        cursor.pause()
        if (cut && voice != null) {
            if (hurried) voice.fadeOut(40) else voice.pause()
        }
        if (closed) return
        next++
        checkNotNull(reveal)(lines[index])
    }
}
