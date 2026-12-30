package studio.media.audio

import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind

internal class VisibleAudio(
    val title: String,
    val app: String,
    cues: List<CueAsset>,
    val bed: String? = null,
    val voice: String? = null,
) {
    val cues = cues.toList()
}

internal enum class StreamBus { BED, VOICE }

/** Each non-null handle owns one release. Post completions asynchronously to the serial owner. */
internal interface BudgetPlayers : AutoCloseable {
    fun load(title: String, cue: CueAsset): AutoCloseable?
    fun play(sample: AutoCloseable, finished: () -> Unit): AutoCloseable?
    fun stream(title: String, bus: StreamBus, id: String): AutoCloseable?
}

/** One owner per process. Call expire on a timer, even if the screen hasn't changed. */
internal class AudioBudget(
    tier: DeviceTier,
    private val memory: MemoryBudget,
    private val nowMs: () -> Long,
    private val create: () -> BudgetPlayers,
    private val report: (CueIssue, String) -> Unit,
) : Pool {
    private data class Key(val title: String, val id: String)
    private class Sample(val cue: CueAsset, val handle: AutoCloseable, var leftMs: Long? = null) {
        fun expired(now: Long) = leftMs?.let { now - it >= 600_000L } ?: false
    }
    private val samples = linkedMapOf<Key, Sample>()
    private val playing = mutableMapOf<Any, AutoCloseable>()
    private val streams = mutableMapOf<StreamBus, AutoCloseable>()
    private var visible: VisibleAudio? = null
    private var players: BudgetPlayers? = null
    private var used = 0L
    private val limit = when (tier) {
        DeviceTier.Lite -> 4
        DeviceTier.Floor, DeviceTier.Mid, DeviceTier.Reference -> 6
    }

    override val name = PoolKind.LOADED_CUES.id
    override fun bytes() = used

    init {
        memory.register(this)
    }

    fun open(screen: VisibleAudio) {
        refundBackground()
        val now = nowMs()
        val old = visible
        val engine = players ?: create().also { players = it }
        if (old?.title != screen.title || old.app != screen.app || old.cues != screen.cues) stopCues()
        visible = screen
        // Switch ownership before a failed cold refund can leave the previous voice active.
        for (bus in StreamBus.entries) {
            val id = screen.id(bus)
            // Beds can follow a title. A voice grant belongs to the listening app, even for the same file.
            if (bus in streams && old?.title == screen.title && old.id(bus) == id &&
                (bus == StreamBus.BED || old.app == screen.app)) continue
            streams.remove(bus)?.close()
            if (id != null) engine.stream(screen.title, bus, id)?.let { streams[bus] = it }
        }
        for (sample in samples.values) if (sample.leftMs == null) sample.leftMs = now
        // Pin shared samples before admitting any new cue that could evict them.
        for (cue in screen.cues) {
            val key = Key(screen.title, cue.id)
            val hit = samples[key] ?: continue
            if (hit.cue != cue || hit.expired(now)) continue
            hit.leftMs = null
            samples.remove(key)
            samples[key] = hit
        }
        expire(now)
        for (cue in screen.cues) {
            val key = Key(screen.title, cue.id)
            val hit = samples[key]
            if (hit != null) {
                if (hit.leftMs == null) continue
                drop(key, hit)
            }
            load(key, cue, engine)
        }
    }

    private fun VisibleAudio.id(bus: StreamBus) = if (bus == StreamBus.BED) bed else voice

    private fun load(key: Key, cue: CueAsset, engine: BudgetPlayers) {
        val size = cue.decodedBytes
        if (size !in 1L..TITLE_BYTES) return report(CueIssue.DECODE_LIMIT, cue.file)
        val titleBytes = samples.entries.sumOf { if (it.key.title == key.title) it.value.cue.decodedBytes else 0L }
        var excess = titleBytes - (TITLE_BYTES - size)
        if (excess > 0) {
            for ((other, sample) in samples.toList()) {
                if (other.title != key.title || sample.leftMs == null) continue
                drop(other, sample)
                excess -= sample.cue.decodedBytes
                if (excess <= 0) break
            }
            if (excess > 0) return report(CueIssue.DECODE_LIMIT, cue.file)
        }
        trim(POOL_BYTES - size)
        if (used > POOL_BYTES - size) return report(CueIssue.DECODE_LIMIT, cue.file)
        val admitted = memory.tryGrow(this, size) {
            used += size
            try {
                engine.load(key.title, cue)?.let { samples[key] = Sample(cue, it) }
            } finally {
                if (key !in samples) used -= size
            }
        }
        if (!admitted) report(CueIssue.DECODE_LIMIT, cue.file)
        else if (key !in samples) report(CueIssue.LOAD_FAILED, cue.file)
    }

    fun play(screen: VisibleAudio, id: String): Boolean {
        if (screen !== visible || playing.size >= limit) return false
        val sample = samples[Key(screen.title, id)] ?: return false
        if (sample.leftMs != null) return false
        val token = Any()
        val player = players?.play(sample.handle) { playing.remove(token)?.close() } ?: return false
        playing[token] = player
        return true
    }

    private fun stopCues() {
        for (player in playing.values) player.close()
        playing.clear()
    }

    fun expire() = expire(nowMs())

    private fun expire(now: Long) {
        for ((key, sample) in samples.toList()) {
            if (sample.expired(now)) drop(key, sample)
        }
    }

    override fun trim(toBytes: Long) {
        require(toBytes >= 0)
        if (used <= toBytes) return
        for ((key, sample) in samples.toList()) {
            if (sample.leftMs != null) drop(key, sample)
            if (used <= toBytes) break
        }
    }

    private fun drop(key: Key, sample: Sample) {
        memory.sampleBeforeRefund()
        sample.handle.close()
        samples.remove(key)
        used -= sample.cue.decodedBytes
    }

    fun background() {
        visible = null
        stopCues()
        for (stream in streams.values) stream.close()
        streams.clear()
        // Finish physical cleanup even when another pool cannot report its bytes.
        for (sample in samples.values) sample.handle.close()
        samples.clear()
        players?.close()
        players = null
        refundBackground()
    }

    private fun refundBackground() {
        if (players != null || used == 0L) return
        // A failed sample keeps the full charge until the next background or open.
        memory.sampleBeforeRefund()
        used = 0L
    }

    private companion object {
        const val TITLE_BYTES = 1_500_000L
        const val POOL_BYTES = 6_000_000L
    }
}
