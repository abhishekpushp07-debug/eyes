package studio.ui.phone.notify

internal sealed interface BannerAction<out C> {
    data class Open<C>(
        val context: C,
    ) : BannerAction<C>

    data class DismissOverlay(
        val seq: Long,
    ) : BannerAction<Nothing>
}
