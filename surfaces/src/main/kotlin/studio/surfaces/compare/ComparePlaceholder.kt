package studio.surfaces.compare

/** Gate access to labels before requesting the data, including on the non-tapped placeholder. */
internal enum class ComparePlaceholder { IMAGES, REVIEW, OPTIONS }

internal fun presentation(
    placeholder: Boolean,
    developmentPack: Boolean,
    debuggable: Boolean,
): ComparePlaceholder =
    when {
        !placeholder -> ComparePlaceholder.IMAGES
        developmentPack && debuggable -> ComparePlaceholder.REVIEW
        else -> ComparePlaceholder.OPTIONS
    }

internal fun <R> ComparePlaceholder.reviewOutlines(
    tappedLayer: Boolean,
    load: () -> List<R>,
): List<R> = if (this == ComparePlaceholder.REVIEW && tappedLayer) load() else emptyList()
