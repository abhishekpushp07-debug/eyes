package studio.surfaces.compare

import studio.engine.query.ComparisonFeedback
import studio.engine.session.SessionState
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost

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

/** Resolve a chosen label through its live grant. The hidden prompt has no numbered rows on the phone. */
internal fun ComparisonFeedback.forMissingArt(
    frame: SessionState,
    host: SurfaceHost<Target>,
): SurfaceHost<Target> =
    object : SurfaceHost<Target> by host {
        override fun choose(optionIndex: Int) {
            val option = options(frame).getOrNull(optionIndex) ?: return
            confirm(frame, option, host::submit)
        }
    }
