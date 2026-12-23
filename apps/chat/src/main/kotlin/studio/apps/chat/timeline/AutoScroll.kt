package studio.apps.chat.timeline

private const val NONE = 0

internal sealed interface ScrollRequest {
    data object Stay : ScrollRequest

    data object SpringToBottom : ScrollRequest

    data class FirstNew(
        val key: Long,
    ) : ScrollRequest
}

internal enum class ArrivalKind { INCOMING, SENT, TYPING }

internal data class NewRows(
    val first: Long,
    val count: Int,
)

/** Hoist alongside the list state. Distances include any active typing bubble. */
internal class AutoScroll {
    var chip: NewRows? = null
        private set
    private var touching = false
    private var sentDuringTouch = false
    private var arrivedDuringTouch = false

    fun touchDown() {
        touching = true
    }

    fun release(distanceDp: Float): ScrollRequest {
        touching = false
        val follow = sentDuringTouch || (arrivedDuringTouch && distanceDp <= FOLLOW_DP)
        sentDuringTouch = false
        arrivedDuringTouch = false
        return if (follow) bottom() else ScrollRequest.Stay
    }

    fun reveal(
        key: Long,
        kind: ArrivalKind,
        distanceDp: Float,
    ): ScrollRequest {
        if (!touching && (kind == ArrivalKind.SENT || distanceDp <= FOLLOW_DP)) return bottom()
        if (touching) {
            arrivedDuringTouch = true
            if (kind == ArrivalKind.SENT) sentDuringTouch = true
        }
        if (kind == ArrivalKind.INCOMING) {
            val old = chip
            chip = NewRows(old?.first ?: key, (old?.count ?: NONE).inc())
        }
        return ScrollRequest.Stay
    }

    fun tapChip(): ScrollRequest {
        if (touching) return ScrollRequest.Stay
        val first = chip?.first ?: return ScrollRequest.Stay
        chip = null
        return ScrollRequest.FirstNew(first)
    }

    fun reachedBottom() {
        chip = null
    }

    private fun bottom(): ScrollRequest {
        reachedBottom()
        return ScrollRequest.SpringToBottom
    }

    private companion object {
        const val FOLLOW_DP = 120f
    }
}
