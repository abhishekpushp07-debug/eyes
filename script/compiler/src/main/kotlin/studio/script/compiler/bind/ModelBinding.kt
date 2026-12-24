package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.compiler.assets.Inspection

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

internal data class CameraBinding(
    val yaw: Double,
    val pitch: Double,
    val distance: Double,
    val zoomRange: ClosedFloatingPointRange<Double>,
    val pitchRange: ClosedFloatingPointRange<Double> = BOTTOM..TOP,
) {
    fun valid(): Boolean =
        yaw.isFinite() && pitchRange.start > -POLE && pitchRange.endInclusive < POLE && pitch in pitchRange &&
            zoomRange.start > MIN_LENGTH && zoomRange.endInclusive.isFinite() && distance in zoomRange
}

internal data class ModelPart<R : Any>(
    val node: String,
    val region: R,
    val radiusMm: Double,
    val altLabel: String,
)

internal data class ModelSource(
    val pin: PinId,
    val asset: AssetId,
    val rig: String,
)

internal data class ModelBinding<R : Any>(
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
