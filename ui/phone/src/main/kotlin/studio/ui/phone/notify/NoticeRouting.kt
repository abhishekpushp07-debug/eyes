package studio.ui.phone.notify

/** The host supplies plugin availability and a closed, content-free warning event. */
internal fun <C> BannerAction.Open<C>.route(
    hasPlugin: Boolean,
    open: (C) -> Unit,
    home: () -> Unit,
    warnMissingPlugin: () -> Unit,
) {
    if (hasPlugin) {
        open(context)
    } else {
        warnMissingPlugin()
        home()
    }
}
