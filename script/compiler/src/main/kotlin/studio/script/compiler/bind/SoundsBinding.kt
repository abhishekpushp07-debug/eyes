package studio.script.compiler.bind

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.longOrNull
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

internal data class SoundAsset(
    val file: String,
    val gain: Float,
    val startMs: Long = START_MS,
    val endMs: Long = START_MS,
    val overlapMs: Long = START_MS,
)

internal data class SoundMap(
    val cues: Map<String, SoundAsset>,
    val beds: Map<String, SoundAsset>,
    val tension: SoundAsset?,
    val contacts: Map<String, String>,
    val overrides: JsonObject? = null,
)

internal object SoundsBinding {
    private const val NAME = "sounds.toml"
    private val defaults =
        listOf(
            "send",
            "receive",
            "receive.other",
            "notify",
            "pin",
            "right",
            "wrong",
            "lock",
            "unlock",
            "card",
            "removed",
            "reminder",
            "call",
        ).associate { "ui.$it" to SoundAsset("cues/ui.$it.ogg", MAX_GAIN) }
    private val studioBeds =
        mapOf(
            "room-tone" to SoundAsset("beds/room-tone.ogg", ROOM_GAIN, START_MS, END_MS, CROSS_MS),
            "crowd" to SoundAsset("beds/crowd.ogg", CROWD_GAIN, START_MS, END_MS, CROSS_MS),
        )
    private val aliases = setOf("none", "sting.removed", "fx.glitch", "fx.shake")

    /** Stage keys name policies and registered sounds. Only title overrides own files here. */
    fun titleFiles(
        title: Path,
        stages: List<BindingBlock>,
        problems: MutableList<Problem>,
    ): Set<String> {
        val result = read(title, stages.mapNotNull { it["cue"] })
        problems.addAll(result.problemsOrEmpty())
        val sounds = result.getOrNull() ?: return emptySet()
        for (id in stages.mapNotNull { it["ambient"] }.distinct()) {
            if (id != "none" && id !in sounds.beds) {
                problems +=
                    Problem(ProblemCode.BIND_CUE_UNKNOWN, Severity.ERROR, "Unknown bed $id", SourceRef(NAME, ONE))
            }
        }
        val overrides = sounds.overrides ?: return emptySet()
        return buildSet {
            for (key in (overrides["cue"] as? JsonObject)?.keys.orEmpty()) {
                add(
                    "assets/${sounds.cues.getValue(key).file}",
                )
            }
            for (key in (overrides["bed"] as? JsonObject)?.keys.orEmpty()) {
                add(
                    "assets/${sounds.beds.getValue(key).file}",
                )
            }
            sounds.tension?.let { add("assets/${it.file}") }
        }
    }

    fun read(
        title: Path,
        used: Iterable<String> = emptyList(),
    ): Outcome<SoundMap> {
        val path = title.resolve(NAME)
        val source = if (Files.notExists(path, NOFOLLOW_LINKS)) null else TomlSource.read(path)
        if (source is Outcome.Err) return source
        val data = source?.getOrNull()?.data ?: JsonObject(emptyMap())
        val reader = SoundReader(title.resolve("assets"))
        val bound = reader.load(data, defaults)
        val map =
            bound.copy(
                beds = studioBeds + bound.beds,
                overrides = data.takeIf { it.isNotEmpty() },
            )
        val errors = reader.problems.toMutableList()
        for (id in (used + map.contacts.values).distinct()) {
            if (id !in map.cues && id !in aliases) {
                errors += Problem(ProblemCode.BIND_CUE_UNKNOWN, Severity.ERROR, "Unknown cue $id", SourceRef(NAME, ONE))
            }
        }
        return if (errors.isEmpty()) Outcome.Ok(map) else Outcome.Err(errors)
    }
}

private enum class Channel(
    val limit: Long,
) {
    CUE(CUE_MAX),
    BED(BED_MAX),
    TENSION(LAYER_MAX),
}

private class SoundReader(
    private val assets: Path,
) {
    val problems = mutableListOf<Problem>()

    fun load(
        data: JsonObject,
        defaults: Map<String, SoundAsset>,
    ): SoundMap {
        val keys = setOf("cue", "bed", "tension", "contact", "heartbeat")
        for (key in data.keys - keys) reject("Unknown sounds table $key")
        if ("heartbeat" in data) {
            val pulse = table(data, "heartbeat")
            val mode = pulse["mode"] as? JsonPrimitive
            if (pulse.size != ONE || mode?.isString != true || mode.content !in setOf("auto", "bound", "off")) {
                reject("Expected [heartbeat] mode = auto, bound or off")
            }
        }
        val cues = defaults + entries(data, "cue", Channel.CUE)
        val beds = entries(data, "bed", Channel.BED)
        val tension = data["tension"]?.let { pressure(table(data, "tension")) }
        val contacts =
            table(data, "contact").mapValues { (_, v) ->
                val name = v as? JsonPrimitive
                if (name?.isString != true) reject("A contact requires a cue identifier")
                name?.content.orEmpty()
            }
        return SoundMap(cues, beds, tension, contacts)
    }

    private fun pressure(row: JsonObject): SoundAsset? {
        if ("rampMs" in row) {
            val value = row["rampMs"] as? JsonPrimitive
            val duration = value?.longOrNull
            if (value?.isString != false || duration == null || duration !in START_MS..Int.MAX_VALUE.toLong()) {
                reject("Expected a non-negative integer for tension rampMs")
            }
            if (row.size == ONE) return null
        }
        return asset(row, Channel.TENSION)
    }

    private fun table(
        root: JsonObject,
        key: String,
    ): JsonObject {
        if (key in root && root[key] !is JsonObject) reject("Expected table $key")
        return root[key] as? JsonObject ?: JsonObject(emptyMap())
    }

    private fun entries(
        data: JsonObject,
        key: String,
        channel: Channel,
    ): Map<String, SoundAsset> {
        val root = table(data, key)
        return root.keys.associateWith { id -> asset(table(root, id), channel) }
    }

    private fun asset(
        row: JsonObject,
        channel: Channel,
    ): SoundAsset {
        val name = (row["file"] as? JsonPrimitive)?.content.orEmpty()
        val volume = if ("gain" in row) (row["gain"] as? JsonPrimitive)?.floatOrNull else MAX_GAIN
        if (volume == null || volume !in MIN_GAIN..MAX_GAIN) reject("Invalid gain for $name")
        val value =
            SoundAsset(
                name,
                volume ?: MAX_GAIN,
                number(row, "loopStartMs", START_MS),
                number(row, "loopEndMs", START_MS),
                number(row, "overlapMs", DEFAULT_OVERLAP),
            )
        if (channel == Channel.BED && !validLoop(value)) reject("Invalid loop for $name")
        checkFile(name, channel)
        return value
    }

    private fun number(
        row: JsonObject,
        field: String,
        default: Long,
    ): Long = if (field !in row) default else (row[field] as? JsonPrimitive)?.longOrNull ?: INVALID

    private fun validLoop(sound: SoundAsset): Boolean =
        sound.startMs >= ZERO && sound.endMs > sound.startMs &&
            sound.overlapMs in MIN_OVERLAP..(sound.endMs - sound.startMs) / HALF

    private fun validName(name: String): Boolean =
        PATH.matches(name) && name.split('/').none { it == "." || it == ".." || it.isBlank() }

    private fun checkFile(
        name: String,
        channel: Channel,
    ) {
        if (!validName(name)) {
            reject("Invalid audio path")
            return
        }
        val path = assets.resolve(name)
        try {
            when {
                !Files.isRegularFile(path, NOFOLLOW_LINKS) || Files.isSymbolicLink(assets) ||
                    !path.toRealPath().startsWith(
                        assets.toRealPath(),
                    ) -> reject("Missing audio $name", ProblemCode.ASSET_MISSING)

                Files.size(path) > channel.limit -> reject("Audio too large $name", ProblemCode.ASSET_AUDIO_TOO_LARGE)

                !validHeader(path, channel) -> reject("Invalid Ogg audio $name")
            }
        } catch (_: IOException) {
            reject("Cannot read audio $name", ProblemCode.ASSET_MISSING)
        }
    }

    private fun validHeader(
        path: Path,
        channel: Channel,
    ): Boolean {
        val bytes = Files.newInputStream(path).use { it.readNBytes(HEADER_LIMIT) }
        if (bytes.size < FIXED || bytes.decodeToString(ZERO, SIGNATURE) != "OggS" ||
            bytes[SIGNATURE].toInt() != ZERO
        ) {
            return false
        }
        val offset = FIXED + (bytes[FIXED - ONE].toInt() and BYTE_MASK)
        if (offset <= FIXED || bytes.size < offset + MIN_PACKET) return false
        return if (channel == Channel.CUE) {
            bytes.decodeToString(offset, offset + VORBIS.length) == VORBIS && bytes[offset + CHANNELS].toInt() == ONE
        } else {
            bytes.decodeToString(offset, offset + OPUS.length) == OPUS
        }
    }

    private fun reject(
        message: String,
        code: ProblemCode = ProblemCode.ASSET_INVALID,
    ) {
        problems += Problem(code, Severity.ERROR, message, SourceRef("sounds.toml", ONE))
    }

    private companion object {
        val PATH = Regex("[A-Za-z0-9._/-]+")
        const val DEFAULT_OVERLAP = 2000L
        const val HEADER_LIMIT = 512
        const val FIXED = 27
        const val BYTE_MASK = 255
        const val CHANNELS = 11
        const val MIN_PACKET = 19
        const val VORBIS = "\u0001vorbis"
        const val OPUS = "OpusHead"
    }
}

private const val CROWD_GAIN = 0.28f
private const val ROOM_GAIN = 0.85f
private const val MIN_GAIN = 0f
private const val MAX_GAIN = 1f
private const val START_MS = 0L
private const val END_MS = 15_750L
private const val CROSS_MS = 2_000L
private const val BED_MAX = 700_000L
private const val CUE_MAX = 60_000L
private const val LAYER_MAX = 500_000L
private const val INVALID = -1L
private const val ZERO = 0
private const val ONE = 1
private const val HALF = 2
private const val SIGNATURE = 4
private const val MIN_OVERLAP = 1L
