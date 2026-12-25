package studio.apps.chat.timeline

import androidx.compose.runtime.Immutable

private const val NONE = 0
internal const val FOLLOW_LATEST_DP = 120f

internal sealed interface ScrollRequest {
    data object Stay : ScrollRequest

    data object SpringToBottom : ScrollRequest

    data class FirstNew(
        val key: Long,
    ) : ScrollRequest
}

internal enum class ArrivalKind { INCOMING, SENT, TYPING }

@Immutable
internal data class NewRows(
    val first: Long,
    val count: Int,
)

/** Hoist alongside the list state. Distances include any active typing bubble. */
internal class AutoScroll(
    initial: NewRows? = null,
) {
    var chip: NewRows? = initial
        private set
    private var touching = false
    private var sentDuringTouch = false
    private var arrivedDuringTouch = false

    fun touchDown() {
        touching = true
    }

    fun release(distanceDp: Float): ScrollRequest {
        touching = false
        val follow = sentDuringTouch || (arrivedDuringTouch && distanceDp <= FOLLOW_LATEST_DP)
        sentDuringTouch = false
        arrivedDuringTouch = false
        return if (follow) ScrollRequest.SpringToBottom else ScrollRequest.Stay
    }

    fun reveal(
        key: Long,
        kind: ArrivalKind,
        distanceDp: Float,
    ): ScrollRequest {
        if (!touching && (kind == ArrivalKind.SENT || distanceDp <= FOLLOW_LATEST_DP)) {
            return ScrollRequest.SpringToBottom
        }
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
        val first = chip?.first ?: return ScrollRequest.SpringToBottom
        return ScrollRequest.FirstNew(first)
    }

    fun reachedBottom() {
        chip = null
    }
}
