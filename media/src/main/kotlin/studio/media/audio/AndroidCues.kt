package studio.media.audio

import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import android.util.SparseArray
import java.io.IOException

/** Construct on the title loader. Never open an asset on the UI thread. */
internal class AndroidCues(
    private val assets: AssetManager,
    report: (CueIssue, String) -> Unit,
) : CueOutput {
    private val pool =
        SoundPool
            .Builder()
            .setMaxStreams(STREAMS)
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            ).build()
    private val cues = CuePool(this, report)
    private val samples = SparseArray<Recent>()
    private var interrupted = false

    init {
        pool.setOnLoadCompleteListener { _, id, status ->
            cues.completed(id, status == SUCCESS)
            if (status != SUCCESS) synchronized(this) { samples.remove(id) }
        }
    }

    fun preload(overrides: Map<String, SoundFile>) {
        for ((id, file) in overrides) {
            cues.preload(CueAsset(id, file.file.absolutePath, file.decodedBytes, file.gain))
        }
        for (key in assets.list(ROOT).orEmpty().sorted()) {
            if (!key.endsWith(".ogg")) continue
            val file = "$ROOT/$key"
            cues.preload(CueAsset(key.removeSuffix(".ogg"), file, MAX_DECODED))
        }
    }

    fun cue(
        id: String,
        gain: Float,
    ) {
        cues.play(id, SystemClock.elapsedRealtime(), gain)
    }

    @Synchronized
    fun pause(transient: Boolean = false) {
        pool.autoPause()
        interrupted = transient
        if (transient) return
        repeat(samples.size()) { index ->
            val ids = samples.valueAt(index).ids
            for (id in ids) if (id != INVALID_ID) pool.stop(id)
            ids.fill(INVALID_ID)
        }
    }

    @Synchronized
    fun resume() {
        // Auto-resume could resurrect an old tap after a mute or a trip to the launcher.
        if (!interrupted) return
        interrupted = false
        repeat(samples.size()) { index ->
            for (id in samples.valueAt(index).ids) if (id != INVALID_ID) pool.resume(id)
        }
    }

    fun close() = cues.release()

    override fun load(file: String): Int {
        val sample = loadSample(file)
        if (sample != INVALID_ID) synchronized(this) { samples.put(sample, Recent()) }
        return sample
    }

    private fun loadSample(file: String): Int =
        try {
            if (file.startsWith('/')) {
                pool.load(file, PRIORITY)
            } else {
                assets.openFd(file).use { pool.load(it, PRIORITY) }
            }
        } catch (_: IOException) {
            INVALID_ID
        }

    @Synchronized
    override fun play(
        sample: Int,
        gain: Float,
        rate: Float,
    ): Boolean {
        val recent = samples[sample] ?: return false
        val stream = pool.play(sample, gain, gain, PRIORITY, PLAY_ONCE, rate)
        if (stream == INVALID_ID) return false
        recent.ids[recent.next] = stream
        recent.next = recent.next.inc() % STREAMS
        return true
    }

    @Synchronized
    override fun release() {
        pool.setOnLoadCompleteListener(null)
        samples.clear()
        pool.release()
    }

    // A long tap can outlive many other samples while only two streams overlap.
    private class Recent {
        val ids = IntArray(STREAMS)
        var next = ids.indices.first
    }

    private companion object {
        const val STREAMS = 6
        const val ROOT = "cues"

        // Safe upper bound for 400 ms at 24 kHz and two bytes per mono sample.
        const val MAX_DECODED = 19_200L
    }
}

private const val SUCCESS = 0
private const val PRIORITY = 1
private const val INVALID_ID = 0
private const val PLAY_ONCE = 0
