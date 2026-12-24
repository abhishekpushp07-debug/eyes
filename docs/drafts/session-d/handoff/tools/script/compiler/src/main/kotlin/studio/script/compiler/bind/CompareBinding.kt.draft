package studio.script.compiler.bind

import studio.kernel.AssetId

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
