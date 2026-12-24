package studio.surfaces.compare

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy

/** A picture tap only moves the ring. Resolution is deferred until the separate confirm action. */
internal class CompareAnswer<A, T : Any>(
    private val tapOn: A,
    private val hit: (A, ImagePoint) -> T?,
) {
    // Even the same coordinates tapped twice retire the previous confirmation action.
    private val current = mutableStateOf<ImagePoint?>(null, referentialEqualityPolicy())
    val selection: State<ImagePoint?> get() = current
    val ring: ImagePoint? get() = current.value

    fun select(point: ImagePoint) {
        current.value = point.copy()
    }

    fun place(
        framePoint: ImagePoint,
        transform: SharedTransform,
    ) {
        current.value = transform.image(framePoint)
    }

    fun confirm(
        selected: ImagePoint,
        submit: (T) -> Unit,
        miss: () -> Unit,
    ): Boolean {
        if (selected !== ring) return false
        current.value = null
        val target = hit(tapOn, selected)
        if (target == null) miss() else submit(target)
        return true
    }
}
