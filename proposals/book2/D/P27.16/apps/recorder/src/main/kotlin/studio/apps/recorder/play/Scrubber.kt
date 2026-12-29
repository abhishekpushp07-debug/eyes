package studio.apps.recorder.play

/** A single transport owns both playback and the cursor that drives highlighting. */
internal interface Playback {
    val lengthMs: Long
    val ticksMs: List<Long>
    val positionMs: Long
    val activeTick: Int?
    val playing: Boolean
    val hasSound: Boolean
    val isClosed: Boolean get() = false
    fun attach(rows: List<RecordingView.Entry>) = Unit
    fun play()
    fun pause()
    fun seek(offsetMs: Long)
    fun advanceBy(elapsedMs: Long)
    fun close()
}

/** A silent recording advances one millisecond per millisecond of host playback time. */
internal class Scrubber(override val lengthMs: Long, offsets: List<Long>) : Playback {
    override val hasSound = false
    override var isClosed = false
        private set
    override fun attach(rows: List<RecordingView.Entry>) = check(!isClosed)
    override val ticksMs = buildList { addAll(offsets) }

    init {
        require(lengthMs >= 0)
        var previous = 0L
        for (offset in ticksMs) {
            require(offset in previous..lengthMs)
            previous = offset
        }
    }

    override var positionMs = 0L
        private set
    override var playing = false
        private set

    // Last line at or before the cursor. Keep coincident ticks in reveal order.
    override val activeTick: Int?
        get() {
            var low = 0
            var high = ticksMs.size
            while (low < high) {
                val mid = low + (high - low) / 2
                if (ticksMs[mid] <= positionMs) low = mid + 1 else high = mid
            }
            return if (low == 0) null else low - 1
        }

    override fun play() {
        if (isClosed) return
        if (positionMs == lengthMs) positionMs = 0
        playing = lengthMs > 0
    }

    override fun pause() {
        playing = false
    }

    override fun seek(offsetMs: Long) {
        if (isClosed) return
        positionMs = offsetMs.coerceIn(0L, lengthMs)
        if (positionMs == lengthMs) pause()
    }

    override fun advanceBy(elapsedMs: Long) {
        require(elapsedMs >= 0)
        if (playing) seek(positionMs + minOf(elapsedMs, lengthMs - positionMs))
    }

    override fun close() {
        isClosed = true
        pause()
    }
}
