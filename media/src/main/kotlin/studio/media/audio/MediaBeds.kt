package studio.media.audio

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

internal data class Layer(
    val path: String,
    val gain: Float,
    val loop: Bed,
)

/** A track owns just one decoder. The envelope and the bus are independent multipliers. */
internal class MediaBeds(
    private val context: Context,
    private val layers: Map<String, Layer>,
) {
    private val tracks = mutableSetOf<Track>()
    private val beds = BedPlayer { Track().also { tracks += it } }
    private var gain = UNITY
    private var paused = false
    private var lastTick = START_MS
    private var time = START_MS

    private inner class Track : BedTrack {
        private val player = ExoPlayer.Builder(context).build()
        private var assetGain = UNITY
        private var started = false
        override val positionMs: Long get() = player.currentPosition
        override var volume = SILENT
            set(value) {
                field = value
                refresh()
            }

        override fun start(
            bed: Bed,
            atMs: Long,
        ) {
            val asset = layers.getValue(bed.id)
            assetGain = asset.gain
            refresh()
            player.setMediaItem(MediaItem.fromUri(asset.path), atMs)
            player.prepare()
            started = true
            playIfActive()
        }

        fun refresh() {
            player.volume = (volume * assetGain * gain).normalizedGain()
        }

        fun playIfActive() {
            player.playWhenReady = started && !paused
        }

        override fun stop() {
            started = false
            player.stop()
        }

        override fun release() {
            player.release()
            tracks -= this
        }
    }

    val level: Float get() = gain
    val live: Boolean get() = tracks.isNotEmpty()

    fun change(
        id: String?,
        fadeMs: Int,
        now: Long,
    ) {
        tick(now)
        val layer = if (id == null) null else layers[id] ?: return
        beds.change(layer?.loop, fadeMs.toLong(), time)
    }

    fun setVolume(level: Float) {
        if (level == gain) return
        gain = level
        tracks.forEach { it.refresh() }
    }

    fun pause(
        value: Boolean,
        now: Long,
    ) {
        if (value == paused) return
        tick(now)
        paused = value
        tracks.forEach { it.playIfActive() }
    }

    fun tick(now: Long) {
        if (!paused) {
            time += (now - lastTick).coerceAtLeast(START_MS)
            beds.tick(time)
        }
        lastTick = now
    }

    fun release() = beds.release()
}

internal fun studioBeds(): Map<String, Layer> =
    buildMap {
        fun add(
            name: String,
            gain: Float,
        ) {
            put(name, Layer("asset:///beds/$name.ogg", gain, Bed(name, START_MS, LOOP_END)))
        }
        add("room-tone", ROOM)
        add("crowd", CROWD)
        put(PRESSURE, Layer("asset:///beds/pressure.ogg", WIND, Bed(PRESSURE, START_MS, PRESSURE_END)))
    }

private const val LOOP_END = 15_750L
private const val ROOM = 0.85f
private const val CROWD = 0.28f

private const val START_MS = 0L

internal const val PRESSURE = "pressure"
private const val PRESSURE_END = 7_750L
private const val WIND = 0.40f
