package studio.surfaces.compare

/** A picture tap only moves the ring. Resolution is deferred until the separate confirm action. */
internal class CompareAnswer<A, T : Any>(
    private val tapOn: A,
    private val hit: (A, ImagePoint) -> T?,
) {
    var ring: ImagePoint? = null
        private set

    fun place(
        framePoint: ImagePoint,
        transform: SharedTransform,
    ) {
        ring = transform.image(framePoint)
    }

    fun confirm(
        selected: ImagePoint,
        submit: (T) -> Unit,
        miss: () -> Unit,
    ): Boolean {
        if (selected !== ring) return false
        ring = null
        val target = hit(tapOn, selected)
        if (target == null) miss() else submit(target)
        return true
    }
}
