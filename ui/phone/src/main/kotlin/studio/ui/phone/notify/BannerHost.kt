package studio.ui.phone.notify

internal data class PhoneColumn(
    val leftPx: Int,
    val widthPx: Int,
    val statusBottomPx: Int,
    val composerTopPx: Int,
) {
    fun contains(
        x: Int,
        y: Int,
        bannerHeightPx: Int,
    ): Boolean =
        x in leftPx until leftPx + widthPx &&
            y in statusBottomPx until minOf(composerTopPx, statusBottomPx + bannerHeightPx)
}

internal enum class BannerGesture {
    TAP,
    SWIPE_UP,
    SWIPE_SIDEWAYS,
    SWIPE_DOWN,
}

internal sealed interface BannerAction<out C> {
    data class Open<C>(
        val context: C,
    ) : BannerAction<C>

    data class DismissOverlay(
        val seq: Long,
    ) : BannerAction<Nothing>
}

/** The exiting row stays tappable until its own animation completes. */
internal data class BannerHost<C : Any>(
    val visible: Arrival<C>? = null,
    val exiting: Arrival<C>? = null,
) {
    fun present(next: Arrival<C>?): BannerHost<C> =
        when {
            next != null -> BannerHost(next)
            visible != null -> BannerHost(exiting = visible)
            else -> this
        }

    fun animationEnded(seq: Long): BannerHost<C> = if (exiting?.seq == seq) copy(exiting = null) else this

    fun gesture(
        seq: Long,
        gesture: BannerGesture,
    ): BannerAction<C>? {
        val row = visible ?: exiting ?: return null
        if (seq != row.seq) return null
        return when (gesture) {
            BannerGesture.TAP -> BannerAction.Open(row.context)
            BannerGesture.SWIPE_UP, BannerGesture.SWIPE_SIDEWAYS -> BannerAction.DismissOverlay(seq)
            BannerGesture.SWIPE_DOWN -> null
        }
    }
}
