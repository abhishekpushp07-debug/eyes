package studio.platform

import studio.kernel.TitleId

/**
 * The live implementation is deferred. It must enforce one delivery per title and device-local day,
 * never before 07:00 or from 22:00 onward. Only a reviewed lock line or a neutral reminder is eligible.
 * Do not log message bodies or schedule promotional or unrevealed story text.
 */
internal interface SystemNotifier {
    fun schedule(
        titleId: TitleId,
        atEpochMs: Long,
        text: String,
    )

    fun cancel(titleId: TitleId)
}

/** Optional observers are for tests. The default instance retains no text and touches no device service. */
internal class NoOpSystemNotifier(
    private val scheduled: (TitleId, Long, String) -> Unit = { _, _, _ -> },
    private val cancelled: (TitleId) -> Unit = {},
) : SystemNotifier {
    override fun schedule(
        titleId: TitleId,
        atEpochMs: Long,
        text: String,
    ) = scheduled(titleId, atEpochMs, text)

    override fun cancel(titleId: TitleId) = cancelled(titleId)
}
