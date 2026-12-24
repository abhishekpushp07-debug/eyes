package studio.apps.evidence.objectviewer

/** Capture once per open. A future policy change applies on the next open. */
internal data class ObjectPolicy(
    val enabled: Boolean,
    val eligibleTier: Boolean,
    val governorAllows: Boolean,
    val available: Boolean,
) {
    val use3d: Boolean get() = enabled && eligibleTier && governorAllows && available
}

/** The photo viewer owns swiping, pinch transforms and 2D hit testing. Keep the model as the answer's asset. */
internal class StillsViewer<A : Any, R : Any, Q : Any>(
    images: Map<A, Set<R>>,
    private val state: ObjectViewerState<A, R, Q>,
) {
    private val images = images.mapValues { (_, regions) -> regions.toSet() }
    private var active: A? = null

    fun visibleImage(id: A) {
        val next = id.takeIf { it in images }
        if (active != next && state.phase == ViewerPhase.STILLS) state.dismissAnswer()
        active = next
    }

    fun tapped(
        image: A,
        region: R,
    ) {
        if (state.phase == ViewerPhase.STILLS && active == image && images[image]?.contains(region) == true) {
            state.select(region)
        }
    }
}
