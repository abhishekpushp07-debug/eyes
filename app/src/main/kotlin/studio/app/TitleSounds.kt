package studio.app

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.media.audio.SoundFile
import studio.media.audio.SoundSet
import studio.media.tension.Band
import studio.media.tension.TensionState
import studio.platform.AssetPackSource
import studio.script.model.pack.TitlePack
import studio.ui.phone.notify.DirectedNotices
import studio.ui.phone.shell.ShellCueOverrides
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The phone and its live arrivals use one verified copy of the title settings. */
internal class TitleCues(
    val sounds: SoundSet = SoundSet(),
    val shell: ShellCueOverrides = ShellCueOverrides(),
    var notices: DirectedNotices? = null,
    overrides: JsonObject? = null,
) {
    val heartbeat = heartbeatMode(overrides)
    private val ramp = ((overrides?.get("tension") as? JsonObject)?.get("rampMs") as? JsonPrimitive)?.intOrNull

    fun target(
        state: TensionState,
        level: Float,
    ) = state.target(level, ramp)
}

internal enum class HeartbeatMode {
    AUTO,
    BOUND,
    OFF,
    ;

    fun sustained(band: Band): Band = if (this == AUTO) band else Band.CALM

    fun allows(id: String): Boolean = this != OFF || id != "heartbeat"
}

private fun heartbeatMode(data: JsonObject?): HeartbeatMode {
    val row = data?.get("heartbeat") ?: return HeartbeatMode.AUTO
    return when ((row as? JsonObject)?.text("mode")) {
        "auto" -> HeartbeatMode.AUTO
        "bound" -> HeartbeatMode.BOUND
        else -> HeartbeatMode.OFF
    }
}

internal suspend fun loadTitleCues(
    context: Context,
    host: RootHost,
    session: TitleSession,
): TitleCues {
    val title = host.title.value ?: return TitleCues()
    val shell = host.graph.packs.shellOverrides(title)
    val overrides =
        host.graph.cache
            .find(session.state.value.episode, title)
            ?.direction
            ?.get("sounds")
    val sounds = if (overrides == null) SoundSet() else loadSounds(context, host, overrides, title)
    return TitleCues(sounds, shell, DirectedNotices(title, shell), overrides)
}

/** Resolve only the edition that was verified at boot. No author path reaches a decoder. */
private fun loadSounds(
    context: Context,
    host: RootHost,
    overrides: JsonObject,
    title: TitlePack,
): SoundSet {
    val source = host.graph.packs as? AssetPackSource ?: return SoundSet()
    val cache = File(context.cacheDir, "title-audio")
    return resolveSounds(overrides) { name ->
        val id = name.substringAfterLast('/').substringBeforeLast('.')
        materialize(title, id, cache, source)
    }
}

private fun materialize(
    title: TitlePack,
    id: String,
    cache: File,
    source: AssetPackSource,
): File? {
    val asset = AssetId.of(id).getOrNull() ?: return null
    val digest = title.assets[id]?.let(::ContentHash) ?: return null
    val input = source.openAsset(title.manifest.id, asset, digest).getOrNull() ?: return null
    return try {
        input.use { cacheSound(it, cache, digest) }
    } catch (_: IOException) {
        null
    }
}

private fun cacheSound(
    input: java.io.InputStream,
    cache: File,
    digest: ContentHash,
): File? {
    if (!cache.isDirectory && !cache.mkdirs()) return null
    val file = File(cache, digest.hex)
    val temp = File.createTempFile("sound-", ".tmp", cache)
    return try {
        temp.outputStream().use { output -> input.copyTo(output) }
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        file
    } finally {
        temp.delete()
    }
}

internal fun resolveSounds(
    data: JsonObject,
    size: (File) -> Long = ::decodedSize,
    open: (String) -> File?,
): SoundSet {
    fun table(key: String) = data[key] as? JsonObject ?: JsonObject(emptyMap())

    fun tracks(
        key: String,
        short: Boolean,
    ) = table(key)
        .mapNotNull { (id, entry) ->
            val row = entry as? JsonObject ?: return@mapNotNull null
            val file = row.text("file")?.let(open) ?: return@mapNotNull null
            id to row.track(file, if (short) size(file) else NO_BYTES)
        }.toMap()
    val pressure = table("tension")
    val wind = pressure.text("file")?.let(open)?.let { pressure.track(it, NO_BYTES) }
    val contact = table("contact")
    val tones = contact.keys.mapNotNull { id -> contact.text(id)?.let { id to it } }.toMap()
    return SoundSet(tracks("cue", true), tracks("bed", false), wind, tones)
}

private fun JsonObject.text(name: String) = (get(name) as? JsonPrimitive)?.content

private fun JsonObject.track(
    file: File,
    size: Long,
): SoundFile =
    SoundFile(
        file,
        (get("gain") as? JsonPrimitive)?.floatOrNull ?: UNITY,
        (get("loopStartMs") as? JsonPrimitive)?.longOrNull ?: START,
        (get("loopEndMs") as? JsonPrimitive)?.longOrNull ?: if (size > NO_BYTES) START else duration(file),
        (get("overlapMs") as? JsonPrimitive)?.longOrNull ?: OVERLAP,
        size,
    )

private fun <T> metadata(
    file: File,
    fallback: T,
    read: (MediaFormat) -> T,
): T {
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(file.absolutePath)
        read(extractor.getTrackFormat(FIRST))
    } catch (_: IOException) {
        fallback
    } catch (_: IllegalArgumentException) {
        fallback
    } finally {
        extractor.release()
    }
}

private fun duration(file: File): Long =
    metadata(file, START) {
        if (it.containsKey(MediaFormat.KEY_DURATION)) it.getLong(MediaFormat.KEY_DURATION) / MICROS else START
    }

private fun decodedSize(file: File): Long =
    metadata(file, NO_BYTES) {
        val rate = it.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val duration = if (it.containsKey(MediaFormat.KEY_DURATION)) it.getLong(MediaFormat.KEY_DURATION) else START
        val samples = kotlin.math.ceil(rate * (duration.toDouble() / SECOND_MICROS))
        (samples * BYTES_PER_SAMPLE).toLong()
    }

private const val NO_BYTES = 0L
private const val FIRST = 0
private const val START = 0L
private const val MICROS = 1000L
private const val SECOND_MICROS = 1_000_000L
private const val BYTES_PER_SAMPLE = 2
private const val OVERLAP = 2000L
private const val UNITY = 1f
