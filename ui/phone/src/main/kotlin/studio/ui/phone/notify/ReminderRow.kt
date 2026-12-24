package studio.ui.phone.notify

import androidx.compose.runtime.Immutable
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.ThreadId

/** Keep the original thread reference even after the notification leaves the shade. */
@Immutable
internal data class ReminderRow(
    val seq: Long,
    val label: String,
    val time: StoryClock,
    val openThread: ThreadId?,
    val dismissed: Boolean = false,
) {
    val quoted: String get() = "“$label”"
    val clock: String get() = time.format()

    fun pill(thread: ThreadId): String? = if (thread == openThread) "$quoted · $clock" else null

    fun tap(): ReminderRow = copy(dismissed = true)
}

/** Format the record that stays in the owning thread after its notification is dismissed. */
public fun Item.Pill.reminderLabel(thread: ThreadId): String? = reminderRow(thread)?.pill(thread)

internal fun Item.Pill.reminderRow(thread: ThreadId?): ReminderRow? {
    if (event.kind != "reminder") return null
    val label = event.fields["label"] ?: return null
    val time = at?.clock ?: return null
    return ReminderRow(seq.toLong(), label, time, thread)
}
