package studio.ui.phone.notify

internal enum class NoticeAction { OPEN_CHAT, OPEN_APP, DISMISS }

internal data class NoticeLabels(
    val opensChat: String,
    val dismiss: String,
    val opensApp: String = "",
    val newMessageFrom: (String) -> String,
)

internal class NotifyA11y(
    private val labels: NoticeLabels,
) {
    fun banner(row: Arrival<*>): String = listOf(row.sender, row.preview).filterNot { it.isBlank() }.joinToString(", ")

    fun lock(
        row: Arrival<*>,
        action: NoticeAction,
    ): String {
        val verb =
            when (action) {
                NoticeAction.OPEN_CHAT -> labels.opensChat
                NoticeAction.OPEN_APP -> labels.opensApp
                NoticeAction.DISMISS -> labels.dismiss
            }
        return "${banner(row)}, $verb"
    }

    fun pill(row: Arrival<*>): String = labels.newMessageFrom(row.sender)
}

/** Recomposition and changes in unrelated badge counts are never new announcements. */
internal data class Announcement(
    val lastSequence: Long? = null,
) {
    fun announce(row: Arrival<*>): Announcement =
        if (lastSequence == null || row.seq > lastSequence) Announcement(row.seq) else this
}
