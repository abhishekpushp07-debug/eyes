package studio.platform

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.kernel.TitleId

public enum class Quality { AUTO, LOW, HIGH }

private const val FULL = 1f
private const val MUTED = 0f
private const val DEFAULT_STEP = 0

@Suppress("LongParameterList")
public data class Settings(
    val pace: Pace = Pace.NORMAL,
    val autoSend: Boolean = false,
    val haptics: Boolean = true,
    val interfaceVolume: Float = FULL,
    val voiceVolume: Float = FULL,
    val ambienceVolume: Float = FULL,
    val reduceMotion: Boolean = false,
    val textSizeStep: Int = DEFAULT_STEP,
    val quality: Quality = Quality.AUTO,
    val lastTitle: TitleId? = null,
    val soundEnabled: Boolean = true,
    val lightHaptics: Boolean = false,
    val objects3d: Boolean = true,
    /** Sounds that a title lets the player take apart stand there in words too, or not. Null: he never said. */
    val soundWords: Boolean? = null,
    /** The player knows how a voice note is pulled open. */
    val knowsPull: Boolean = false,
    /** He has moved a fader of a recording, or has seen that one moves. */
    val knowsFaders: Boolean = false,
    /** He has turned the head at a recording. */
    val knowsHead: Boolean = false,
    val timePolicy: TimePolicy? = null,
    val countdownsMet: Set<TitleId> = emptySet(),
) {
    init {
        require(interfaceVolume in MUTED..FULL && voiceVolume in MUTED..FULL && ambienceVolume in MUTED..FULL)
        require(lastTitle == null || TitleId.of(lastTitle.value).getOrNull() != null)
    }

    internal fun json(): JsonObject =
        buildJsonObject {
            put("pace", pace.name)
            put("autoSend", autoSend)
            put("haptics", haptics)
            put("soundEnabled", soundEnabled)
            put("lightHaptics", lightHaptics)
            put("objects3d", objects3d)
            put("interfaceVolume", interfaceVolume)
            put("voiceVolume", voiceVolume)
            put("ambienceVolume", ambienceVolume)
            put("reduceMotion", reduceMotion)
            put("textSizeStep", textSizeStep)
            put("quality", quality.name)
            put("knowsPull", knowsPull)
            put("knowsFaders", knowsFaders)
            put("knowsHead", knowsHead)
            soundWords?.let { put("soundWords", it) }
            lastTitle?.let { put("lastTitle", it.value) }
            timePolicy?.let { put(CLOCKS, it.name) }
            if (countdownsMet.isNotEmpty()) {
                putJsonArray("countdownsMet") { countdownsMet.map { it.value }.sorted().forEach(::add) }
            }
        }
}

/** As Book 2 calls it, so that its settings take over what somebody chose here. */
private const val CLOCKS = "clockTiming"

internal fun JsonObject.settings(): Settings =
    Settings(
        pace = Pace.valueOf(value("pace").content),
        autoSend = requireNotNull(value("autoSend").booleanOrNull),
        haptics = requireNotNull(value("haptics").booleanOrNull),
        soundEnabled = optionalFlag("soundEnabled", true),
        lightHaptics = optionalFlag("lightHaptics", false),
        objects3d = optionalFlag("objects3d", true),
        soundWords = get("soundWords")?.let { requireNotNull(it.jsonPrimitive.booleanOrNull) },
        knowsPull = optionalFlag("knowsPull", false),
        knowsFaders = optionalFlag("knowsFaders", false),
        knowsHead = optionalFlag("knowsHead", false),
        interfaceVolume = value("interfaceVolume").float,
        voiceVolume = value("voiceVolume").float,
        ambienceVolume = value("ambienceVolume").float,
        reduceMotion = requireNotNull(value("reduceMotion").booleanOrNull),
        textSizeStep = value("textSizeStep").int,
        quality = Quality.valueOf(value("quality").content),
        lastTitle = get("lastTitle")?.let { TitleId(it.jsonPrimitive.content) },
        timePolicy = get(CLOCKS)?.let { TimePolicy.valueOf(it.jsonPrimitive.content) },
        countdownsMet =
            get(
                "countdownsMet",
            )?.jsonArray?.mapTo(mutableSetOf()) { TitleId(it.jsonPrimitive.content) }.orEmpty(),
    )

private fun JsonObject.value(name: String): JsonPrimitive = requireNotNull(get(name)).jsonPrimitive

private fun JsonObject.optionalFlag(
    name: String,
    default: Boolean,
): Boolean = get(name)?.let { requireNotNull(it.jsonPrimitive.booleanOrNull) } ?: default
