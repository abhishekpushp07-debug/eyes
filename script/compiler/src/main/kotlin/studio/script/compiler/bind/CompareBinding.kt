package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.model.ir.Target
import studio.script.model.story.PaperTable

internal data class OverlayImage(
    val id: AssetId,
    val width: Int,
    val height: Int,
    val regions: Set<String>,
)

internal data class OverlayChoice(
    val earlier: AssetId,
    val later: AssetId,
    val tapOn: AssetId,
    /** Grouped by option because a single option can accept more than one region. */
    val options: List<Set<Pair<AssetId, String>>>,
)

internal enum class CompareIssue {
    MISSING_IMAGE,
    BIND_COMPARE_ASPECT,
    BIND_COMPARE_WRONG_IMAGE,
    MISSING_REGION,
    INSUFFICIENT_REGIONS,
    DISALLOWED_KIND,
}

private const val MIN_DIMENSION = 1

internal fun validateOverlay(
    choice: OverlayChoice,
    images: Map<AssetId, OverlayImage>,
): CompareIssue? {
    val earlier = images[choice.earlier] ?: return CompareIssue.MISSING_IMAGE
    val later = images[choice.later] ?: return CompareIssue.MISSING_IMAGE
    if (!sameAspect(earlier, later)) return CompareIssue.BIND_COMPARE_ASPECT
    val selected =
        when (choice.tapOn) {
            earlier.id -> earlier
            later.id -> later
            else -> return CompareIssue.BIND_COMPARE_WRONG_IMAGE
        }
    val hotspots = choice.options.flatten()
    if (hotspots.any { it.first != selected.id }) return CompareIssue.BIND_COMPARE_WRONG_IMAGE
    if (hotspots.any { it.second !in selected.regions }) return CompareIssue.MISSING_REGION
    if (selected.regions.size < choice.options.count { it.isNotEmpty() }) return CompareIssue.INSUFFICIENT_REGIONS
    return null
}

private fun sameAspect(
    earlier: OverlayImage,
    later: OverlayImage,
): Boolean =
    minOf(earlier.width, earlier.height, later.width, later.height) >= MIN_DIMENSION &&
        earlier.width.toLong() * later.height == later.width.toLong() * earlier.height

/** The target resolver returns null for targets other than file and pin. */
internal fun <T, K : Any> validatePick(
    targets: List<T>,
    allowed: Set<K>,
    fileOrPinKind: (T) -> K?,
): CompareIssue? = if (targets.all { fileOrPinKind(it) in allowed }) null else CompareIssue.DISALLOWED_KIND

internal fun BindingBlock.wrongImage(raw: String): Boolean =
    this["form"] == "overlay" && raw.startsWith("hotspot(") &&
        raw.substringAfter('(').substringBefore(',').trim() != this["tapOn"]

internal fun BindingBlock.checkComparison(
    targets: Map<Int, List<Target>>,
    file: BindingFile,
    anchors: Anchors,
): Problem? {
    val issue =
        when (this["form"]) {
            "overlay" -> overlayIssue(targets, file)
            "pick" -> pickIssue(targets, anchors)
            in PaperTable.FORMS -> null
            else -> return invalid(ref, "Expected overlay or pick")
        } ?: return null
    val code =
        when (issue) {
            CompareIssue.BIND_COMPARE_ASPECT -> ProblemCode.BIND_COMPARE_ASPECT
            CompareIssue.BIND_COMPARE_WRONG_IMAGE -> ProblemCode.BIND_COMPARE_WRONG_IMAGE
            else -> ProblemCode.BIND_INVALID
        }
    return invalid(ref, "Check comparison: " + issue.name, code)
}

private fun BindingBlock.overlayIssue(
    targets: Map<Int, List<Target>>,
    file: BindingFile,
): CompareIssue? {
    val earlier = this["earlier"]?.let(::AssetId) ?: return CompareIssue.MISSING_IMAGE
    val later = this["later"]?.let(::AssetId) ?: return CompareIssue.MISSING_IMAGE
    val tapped = this["tapOn"]?.let(::AssetId) ?: return CompareIssue.BIND_COMPARE_WRONG_IMAGE
    if (earlier == later) return CompareIssue.MISSING_IMAGE
    val regions =
        targets.values.map { items ->
            items
                .map { item ->
                    if (item !is Target.Hotspot) return CompareIssue.DISALLOWED_KIND
                    item.asset to item.region
                }.toSet()
        }
    val images =
        file
            .blocks("art")
            .flatMap { block ->
                val ratio = block["aspect"] ?: "4:3"
                val width = ratio.substringBefore(':').toIntOrNull() ?: return CompareIssue.BIND_COMPARE_ASPECT
                val height = ratio.substringAfter(':').toIntOrNull() ?: return CompareIssue.BIND_COMPARE_ASPECT
                val labels = block.children("regions").mapNotNull { it["id"] }.toSet()
                block.strings("assets").map { OverlayImage(AssetId(it), width, height, labels) }
            }.associateBy { it.id }
    return validateOverlay(OverlayChoice(earlier, later, tapped, regions), images)
}

private fun BindingBlock.pickIssue(
    targets: Map<Int, List<Target>>,
    anchors: Anchors,
): CompareIssue? {
    if (this["reference"].isNullOrBlank()) return CompareIssue.MISSING_IMAGE
    val allowed = strings("kinds").toSet()
    if (allowed.isEmpty() || !PICK_KINDS.containsAll(allowed)) return CompareIssue.DISALLOWED_KIND
    return validatePick(targets.values.flatten(), allowed) { target ->
        when (target) {
            is Target.Pin -> {
                "pin"
            }

            is Target.File -> {
                if ("file" in allowed) {
                    "file"
                } else {
                    anchors.directory
                        ?.byId
                        ?.get(target.id)
                        ?.link
                        ?.kind()
                }
            }

            else -> {
                null
            }
        }
    }
}

private fun FileLink.kind(): String =
    when (key) {
        "doc" -> "document"
        "thread" -> "old-chat"
        else -> key
    }

private val PICK_KINDS = setOf("file", "pin", "document", "image", "old-chat", "log")
