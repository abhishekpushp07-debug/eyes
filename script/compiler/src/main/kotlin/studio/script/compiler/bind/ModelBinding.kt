package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.assets.GlbInspector
import studio.script.compiler.assets.Inspection
import studio.script.compiler.emit.AssetHeaders
import studio.script.compiler.read.TitleWalker
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path

private const val BOTTOM = -10.0
private const val TOP = 80.0
private const val POLE = 90.0
private const val MIN_LENGTH = 0.0
private const val UNIQUE = 1
private const val REQUIRED_STILLS = 2
private const val MAX_TRIANGLES = 20_000L
private const val MAX_MATERIALS = 3
private const val MAX_BYTES = 700_000
private const val MAX_SIDE = 1024

public data class CameraBinding(
    val yaw: Double,
    val pitch: Double,
    val distance: Double,
    val zoomRange: ClosedFloatingPointRange<Double>,
    val pitchRange: ClosedFloatingPointRange<Double> = BOTTOM..TOP,
) {
    internal fun valid(): Boolean =
        yaw.isFinite() && pitchRange.start > -POLE && pitchRange.endInclusive < POLE && pitch in pitchRange &&
            zoomRange.start > MIN_LENGTH && zoomRange.endInclusive.isFinite() && distance in zoomRange
}

public data class ModelPart<R : Any>(
    val node: String,
    val region: R,
    val radiusMm: Double,
    val altLabel: String,
)

public data class ModelSource(
    val pin: PinId,
    val asset: AssetId,
    val rig: String,
)

public data class ModelBinding<R : Any>(
    val source: ModelSource,
    val camera: CameraBinding,
    val parts: List<ModelPart<R>>,
    val stills: List<AssetId>,
    val idleTurn: Boolean = false,
)

internal enum class ModelIssue {
    ASSET_MODEL_INVALID,
    ASSET_MODEL_BUDGET,
    ASSET_MODEL_EXTENSION,
    BIND_MODEL_NODE_MISSING,
    BIND_MODEL_NO_STILLS,
    BIND_MODEL_REGION_MISSING,
    BIND_MODEL_PART_INVALID,
    BIND_MODEL_CAMERA_INVALID,
    BIND_MODEL_RIG_INVALID,
}

/** Pass only regions from resolved image assets. A missing image is distinct from one with no parts. */
internal fun <R : Any> ModelBinding<R>.validate(
    inspection: Inspection,
    imageRegions: Map<AssetId, Set<R>>,
    supported: Set<String>,
): Set<ModelIssue> =
    buildSet {
        val resolved = stills.toSet().intersect(imageRegions.keys)
        if (resolved.size < REQUIRED_STILLS || resolved.size != stills.size) add(ModelIssue.BIND_MODEL_NO_STILLS)
        if (!camera.valid()) add(ModelIssue.BIND_MODEL_CAMERA_INVALID)
        if (source.rig.isBlank()) add(ModelIssue.BIND_MODEL_RIG_INVALID)
        if (inspection !is Inspection.Model) {
            add(ModelIssue.ASSET_MODEL_INVALID)
            return@buildSet
        }
        if (inspection.unsupported(supported).isNotEmpty()) add(ModelIssue.ASSET_MODEL_EXTENSION)
        if (inspection.surface.textures.any { it.mimeType != "image/ktx2" || it.hasVkFormat }) {
            add(ModelIssue.ASSET_MODEL_INVALID)
        }
        if (inspection.exceedsBudget()) add(ModelIssue.ASSET_MODEL_BUDGET)
        val names =
            inspection.nodes.names
                .groupingBy { it }
                .eachCount()
        val coverage = resolved.flatMapTo(mutableSetOf()) { imageRegions.getValue(it) }
        addAll(partIssues(names, coverage))
    }

private fun <R : Any> ModelBinding<R>.partIssues(
    names: Map<String?, Int>,
    coverage: Set<R>,
): Set<ModelIssue> =
    buildSet {
        for (part in parts) {
            if (names[part.node] != UNIQUE || part.node.isBlank()) add(ModelIssue.BIND_MODEL_NODE_MISSING)
            if (part.region !in coverage) add(ModelIssue.BIND_MODEL_REGION_MISSING)
            if (!part.radiusMm.isFinite() || part.radiusMm <= MIN_LENGTH || part.altLabel.isBlank()) {
                add(ModelIssue.BIND_MODEL_PART_INVALID)
            }
        }
    }

// Apply both the title-wide triangle ceiling and the viewer-specific byte ceiling.
private fun Inspection.Model.exceedsBudget(): Boolean =
    mesh.triangles > MAX_TRIANGLES || surface.materials > MAX_MATERIALS || size.bytes > MAX_BYTES ||
        surface.textures.any { maxOf(it.width, it.height) > MAX_SIDE }

public data class BoundModel(
    val binding: ModelBinding<String>,
    val regions: Map<AssetId, List<Region>>,
    val block: BindingBlock,
)

private val extensions = setOf("KHR_texture_basisu", "KHR_mesh_quantization", "EXT_meshopt_compression")
private const val MAX_STILL = 450 * 1024
private const val FILE_START = 0
private const val ZERO_ANGLE = 0.0

/** Access only files selected by the title walker. Never follow a binding into another directory. */
internal class ModelFiles(
    private val root: Path,
) {
    private val files by lazy { TitleWalker.files(root).toSet() }

    fun overBudget(id: AssetId): Boolean {
        val path = root.resolve("assets/model/$id.glb")
        return path in files && Files.size(path) > MAX_BYTES
    }

    fun inspect(id: AssetId): Inspection {
        val path = root.resolve("assets/model/$id.glb")
        return if (path !in files) {
            Inspection.Invalid(FILE_START, "Missing model")
        } else {
            GlbInspector.inspect(Files.newInputStream(path).use { it.readNBytes(MAX_BYTES.inc()) })
        }
    }

    fun still(
        episode: Int,
        id: AssetId,
    ): Boolean {
        val path = root.resolve("assets/img/e$episode/$id.webp")
        if (path !in files || Files.size(path) > MAX_STILL) return false
        return Files.newInputStream(path).use { it.readNBytes(MAX_STILL) }.hasWebpFrame()
    }
}

@Suppress("MagicNumber") // RIFF offsets, even-byte padding and WebP frame signatures.
private fun ByteArray.hasWebpFrame(): Boolean {
    val data = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)
    var offset = 12
    var frames = 0
    var valid = size >= 12 && data.getInt(4) == size - 8
    while (valid && size - offset >= 8) {
        val length = data.getInt(offset + 4)
        val payload = offset + 8
        if (length !in 0..(size - payload)) return false
        when (val chunk = String(this, offset, 4, Charsets.US_ASCII)) {
            "VP8X" -> {
                valid = offset == 12 && length == 10
            }

            "VP8 ", "VP8L" -> {
                frames++
                valid = data.matchesFrame(payload, length, chunk == "VP8L")
            }
        }
        offset = payload + length + length % 2
    }
    return valid && frames == 1 && offset == size
}

@Suppress("MagicNumber") // VP8 and VP8L pack their 14-bit dimensions differently.
private fun ByteBuffer.matchesFrame(
    payload: Int,
    length: Int,
    lossless: Boolean,
): Boolean {
    if (lossless) {
        if (length <= 5 || get(payload).toInt() != 0x2f) return false
        val bits = getInt(payload + 1)
        val canvas = AssetHeaders.inspect("image", array())
        return bits ushr 29 == 0 &&
            canvas.width == (bits and 0x3fff) + 1 && canvas.height == ((bits ushr 14) and 0x3fff) + 1
    }
    if (length <= 10 || getInt(payload + 3) and 0xffffff != 0x2a019d) return false
    if (!(getInt(payload) and 0xffffff).isStillTag(length)) return false
    val canvas = AssetHeaders.inspect("image", array())
    return canvas.width == getShort(payload + 6).toInt() and 0x3fff &&
        canvas.height == getShort(payload + 8).toInt() and 0x3fff
}

@Suppress("MagicNumber") // Visible VP8 key frame, profile 0..3, nonempty first partition and room for the next.
private fun Int.isStillTag(length: Int): Boolean = this and 0x19 == 0x10 && (this ushr 5) in 1 until (length - 10)

internal fun ModelIssue.diagnostic(inspection: Inspection): String {
    if (this != ModelIssue.ASSET_MODEL_EXTENSION || inspection !is Inspection.Model) return name
    val missing = inspection.unsupported(extensions).filter { it.matches(Regex("[A-Za-z0-9_]+")) }
    return if (missing.isEmpty()) name else "$name (${missing.joinToString()})"
}

internal fun bindModel(
    anchors: Anchors,
    block: BindingBlock,
    files: ModelFiles?,
): Outcome<Pair<SourceRef, BoundModel>> {
    val source = block.source() ?: return Outcome.Err(listOf(invalid(block.ref, "Expected pin and model asset")))
    val found = anchors.resolve(AnchorRef.Pin(source.pin), block.ref)
    val item = found.getOrNull() ?: return Outcome.Err(found.problemsOrEmpty())
    return try {
        val model = block.model(source)
        val regions = block.stills(files, anchors.episode.number)
        if (files?.overBudget(source.asset) == true) {
            return Outcome.Err(listOf(invalid(block.ref, ModelIssue.ASSET_MODEL_BUDGET.name)))
        }
        val inspection = files?.inspect(source.asset) ?: Inspection.Invalid(FILE_START, "Missing model")
        val coverage = regions.mapValues { it.value.map(Region::id).toSet() }
        val issues = model.validate(inspection, coverage, extensions)
        if (issues.isEmpty()) {
            Outcome.Ok(item.ref to BoundModel(model, regions, block))
        } else {
            Outcome.Err(issues.map { invalid(block.ref, it.diagnostic(inspection)) })
        }
    } catch (_: IOException) {
        Outcome.Err(listOf(invalid(block.ref, ModelIssue.ASSET_MODEL_INVALID.name)))
    } catch (_: IllegalArgumentException) {
        Outcome.Err(listOf(invalid(block.ref, ModelIssue.BIND_MODEL_NO_STILLS.name)))
    } catch (_: IndexOutOfBoundsException) {
        Outcome.Err(listOf(invalid(block.ref, ModelIssue.BIND_MODEL_NO_STILLS.name)))
    }
}

private fun BindingBlock.source(): ModelSource? {
    val pin = PinId.of(this["pin"].orEmpty()).getOrNull() ?: return null
    val asset = AssetId.of(this["asset"].orEmpty()).getOrNull() ?: return null
    return ModelSource(pin, asset, this["rig"] ?: "desk")
}

private fun BindingBlock.model(source: ModelSource): ModelBinding<String> {
    val camera =
        CameraBinding(
            number("yaw", ZERO_ANGLE),
            number("pitch", ZERO_ANGLE),
            number("distance"),
            number("nearest")..number("farthest"),
            number("bottom", BOTTOM)..number("top", TOP),
        )
    val parts =
        children("hotspots").map {
            ModelPart(it["node"].orEmpty(), it["region"].orEmpty(), it.number("radiusMm"), it["altLabel"].orEmpty())
        }
    return ModelBinding(
        source,
        camera,
        parts,
        children("stills").map { AssetId(it["asset"].orEmpty()) },
        this["idleTurn"].toBoolean(),
    )
}

private fun BindingBlock.number(
    key: String,
    default: Double = Double.NaN,
): Double = this[key]?.toDoubleOrNull() ?: default

private fun BindingBlock.stills(
    files: ModelFiles?,
    episode: Int,
): Map<AssetId, List<Region>> =
    children("stills")
        .mapNotNull { still ->
            val id = AssetId.of(still["asset"].orEmpty()).getOrNull() ?: return@mapNotNull null
            if (files?.still(episode, id) != true) return@mapNotNull null
            val regions =
                still.children("regions").map {
                    Region(
                        it["id"].orEmpty(),
                        it["shape"] ?: "rect",
                        it.strings("coords").map(String::toDouble),
                        it["altLabel"],
                    )
                }
            require(Geometry.validate(regions) == null)
            id to regions
        }.toMap()
