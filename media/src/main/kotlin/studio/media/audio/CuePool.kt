package studio.media.audio

import kotlin.random.Random

internal data class CueAsset(
    val id: String,
    val file: String,
    val decodedBytes: Long,
    val gain: Float = UNITY,
)

internal enum class CueIssue { DECODE_LIMIT, LOAD_FAILED, NOT_READY }

internal interface CueOutput {
    fun load(file: String): Int

    fun play(
        sample: Int,
        gain: Float,
        rate: Float,
    ): Boolean

    fun release()
}

/** Preload on the pack worker. SoundPool completions may arrive on a different thread. */
internal class CuePool(
    private val output: CueOutput,
    private val report: (CueIssue, String) -> Unit,
    private val pitch: () -> Float = { Random.Default.nextFloat() },
) {
    private class Entry(
        val asset: CueAsset,
        val sample: Int,
    ) {
        var ready = false
        var warned = false
        var playing = false
        var lastPlay: Long? = null
    }

    private val entries = mutableMapOf<String, Entry>()
    private var bytes = NO_BYTES
    private var closed = false

    @Synchronized
    fun preload(asset: CueAsset) {
        if (closed || asset.id in entries) return
        if (asset.decodedBytes <= NO_BYTES || asset.decodedBytes > CAP_BYTES - bytes) {
            report(CueIssue.DECODE_LIMIT, asset.file)
            return
        }
        val sample = output.load(asset.file)
        if (sample <= INVALID) {
            report(CueIssue.LOAD_FAILED, asset.file)
            return
        }
        entries[asset.id] = Entry(asset, sample)
        bytes += asset.decodedBytes
    }

    @Synchronized
    fun completed(
        sample: Int,
        succeeded: Boolean,
    ) {
        val entry = entries.values.firstOrNull { it.sample == sample } ?: return
        if (succeeded) {
            entry.ready = true
        } else {
            entries.remove(entry.asset.id)
            bytes -= entry.asset.decodedBytes
            report(CueIssue.LOAD_FAILED, entry.asset.file)
        }
    }

    @Synchronized
    fun play(
        id: String,
        nowMs: Long,
        gain: Float = UNITY,
    ): Boolean {
        val entry = entries[id] ?: return false
        if (!entry.ready) {
            if (entry.warned) return false
            entry.warned = true
            report(CueIssue.NOT_READY, entry.asset.file)
            return false
        }
        val previous = entry.lastPlay
        if (previous != null && nowMs - previous < INTERVAL_MS) return false
        val level = gain.normalizedGain() * entry.asset.gain.normalizedGain()
        if (level == SILENT || entry.playing) return false
        return dispatch(entry, level, nowMs)
    }

    private fun dispatch(
        entry: Entry,
        level: Float,
        nowMs: Long,
    ): Boolean {
        entry.playing = true
        try {
            val rate = MIN_RATE + SPREAD * pitch().normalizedGain()
            if (entries[entry.asset.id] !== entry || !output.play(entry.sample, level, rate)) return false
            entry.lastPlay = nowMs
            return true
        } finally {
            entry.playing = false
        }
    }

    @Synchronized
    fun release() {
        if (closed) return
        closed = true
        entries.clear()
        output.release()
    }

    private companion object {
        const val NO_BYTES = 0L
        const val CAP_BYTES = 1_500_000L
        const val INVALID = 0
        const val INTERVAL_MS = 60L
        const val MIN_RATE = 0.98f
        const val SPREAD = 0.04f
    }
}
