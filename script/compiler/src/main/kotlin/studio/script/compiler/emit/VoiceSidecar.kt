package studio.script.compiler.emit

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.model.ir.VoicePeaks
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

private const val MAX_BYTES = 2048
private const val FIRST = 1
private const val BINS = 64

/** Sidecars are compiler inputs. Only the validated envelope is emitted in the matching voice reference. */
internal fun attachWaveform(
    asset: AssetFile,
    sidecar: Path,
    problems: MutableList<Problem>,
): AssetFile {
    val waveform = readPeaks(sidecar, asset.facts.durationMs)
    if (waveform != null) return asset.copy(facts = asset.facts.copy(waveform = waveform))
    val name = asset.path.removeSuffix(".ogg") + ".peaks.json"
    problems.add(Problem(ProblemCode.ASSET_INVALID, Severity.WARNING, "Invalid voice peaks", SourceRef(name, FIRST)))
    return asset
}

private fun readPeaks(
    sidecar: Path,
    clipMs: Long,
): VoicePeaks? =
    try {
        val bytes = Files.newInputStream(sidecar, NOFOLLOW_LINKS).use { it.readNBytes(MAX_BYTES.inc()) }
        if (bytes.size > MAX_BYTES) null else parsePeaks(bytes.decodeToString(throwOnInvalidSequence = true), clipMs)
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: SecurityException) {
        null
    }

private fun parsePeaks(
    raw: String,
    clipMs: Long,
): VoicePeaks? {
    val fields = Json.parseToJsonElement(raw) as? JsonObject ?: return null
    if (fields.keys != setOf("peaks", "durationMs")) return null
    val stamp = fields["durationMs"] as? JsonPrimitive ?: return null
    val duration = stamp.takeUnless { it.isString }?.longOrNull ?: return null
    // Ogg granule positions truncate to milliseconds in AssetHeaders. The extraction tool rounds.
    if (duration != clipMs && duration != clipMs.inc()) return null
    val bins = fields["peaks"] as? JsonArray ?: return null
    return envelope(duration, bins)
}

private fun envelope(
    duration: Long,
    bins: JsonArray,
): VoicePeaks? {
    if (bins.size != BINS) return null
    val peaks =
        bins.map { element ->
            val value = element as? JsonPrimitive ?: return null
            value.takeUnless { it.isString }?.intOrNull ?: return null
        }
    return VoicePeaks(duration, peaks).takeIf { it.valid() }
}
