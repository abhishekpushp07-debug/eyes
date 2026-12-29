package studio.services.core.config

import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class Feature { Scene3d, Video }
enum class DeviceRule { Everyone, SampleModel }
enum class NoticeKey { SampleMaintenance }
@JvmInline value class EpisodeKey(val value: String)

data class Config(
    val minVersion: Int,
    val off: Map<Feature, DeviceRule>,
    val sampling: Float,
    val release: Map<EpisodeKey, Long>,
    val notice: NoticeKey?
) {
    fun remaining(enabledLocally: Set<Feature>, model: String): Set<Feature> = enabledLocally.filterTo(mutableSetOf()) {
        when (off[it]) {
            DeviceRule.Everyone -> false
            DeviceRule.SampleModel -> model != "SampleModel"
            null -> true
        }
    }

    fun delayed(episode: EpisodeKey, localRelease: Long?): Long? =
        localRelease?.let { maxOf(it, release[episode] ?: it) }

    internal fun preserves(old: Config): Boolean =
        minVersion >= old.minVersion &&
            old.off.all { (key, rule) -> off[key] == rule || off[key] == DeviceRule.Everyone } &&
            old.release.all { (key, tick) -> (release[key] ?: Long.MIN_VALUE) >= tick }
}

enum class ConfigResult { Skipped, Unavailable, Rejected, Applied }

interface RemoteConfig {
    val current: StateFlow<Config>
    suspend fun refresh(): ConfigResult
}

// One in-memory writer for every handle. Reverify on restoration from a saved envelope.
internal class ConfigCache(
    private val verify: ConfigVerify,
    envelope: String? = null,
    lastAttempt: Long? = null
) {
    private val writer = Mutex()
    private val state = MutableStateFlow(envelope?.let(verify::read) ?: verify.defaults)
    val current = state.asStateFlow()
    var envelope = envelope
        private set
    var lastAttempt = lastAttempt
        private set

    suspend fun refresh(nowMillis: () -> Long, fixture: suspend (String) -> String?): ConfigResult = writer.withLock {
        val now = nowMillis()
        val last = lastAttempt
        if (now < 0 || last != null && (last < 0 || now - last < 86_400_000L)) {
            return ConfigResult.Skipped
        }
        lastAttempt = now
        val bytes = try {
            fixture("/config.json")
        } catch (_: IOException) {
            null
        } ?: return ConfigResult.Unavailable
        val candidate = verify.read(bytes) ?: return ConfigResult.Rejected
        if (!candidate.preserves(state.value)) return ConfigResult.Rejected
        envelope = bytes
        state.value = candidate
        ConfigResult.Applied
    }
}

internal class CachedConfig(
    private val cache: ConfigCache,
    private val nowMillis: () -> Long,
    private val fixture: suspend (String) -> String?
) : RemoteConfig {
    override val current = cache.current
    override suspend fun refresh(): ConfigResult = cache.refresh(nowMillis, fixture)
}
