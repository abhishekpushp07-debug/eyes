package studio.ui.phone

import studio.engine.world.Item
import studio.script.model.ir.OpContext
import studio.ui.phone.notify.Announcement
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.NoticeHaptic
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NoticeSound
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.NotifyCues
import studio.ui.phone.notify.ReminderRow
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import kotlin.test.Test

internal class ReminderNoticeProbeTest {
    @Test
    fun theReplayedReminderDoesNotRepeatOrOpenTheOriginatingThread() {
        val (first, replayed) = AttemptEpisode(1).firstReminder()
        check(first == replayed)
        val item = first.item as Item.Pill
        val thread = (first.context as OpContext.InThread).id
        val label = item.event.fields.getValue("label")
        val clock = checkNotNull(item.at).clock
        val reminder = ReminderRow(item.seq.toLong(), label, clock, thread)
        check(reminder.quoted == "“$label”" && reminder.clock == clock.format())
        val row = Arrival(reminder.seq, reminder, reminder.quoted, reminder.clock)
        val visible = NoticeSelection(listOf(row), BadgeCounts())
        val unlocked = NotificationCenter<ReminderRow>().advance(visible, 0L)
        check(unlocked.banner == row && unlocked.badges.threads.isEmpty())
        val cue = NotifyCues().resolve(NoticeKind.REMINDER, Situation.ELSEWHERE, Ringer.NORMAL)
        check(cue.sound == NoticeSound.CHIME && cue.haptic == NoticeHaptic.PAIR)
        val spoken = Announcement().announce(row)
        val repeated = visible.copy(notices = listOf(row, row.copy(seq = replayed.item.seq.toLong())))
        val before = unlocked.advance(repeated, 3999L)
        check(before == unlocked && spoken.announce(repeated.notices.last()) === spoken)
        val shade = before.advance(repeated, 4000L)
        check(shade.banner == null && shade.lockStack.single().count == 1)
        val locked = shade.advance(repeated.copy(locked = true), 5000L)
        check(locked.lockStack == shade.lockStack && locked.advance(visible, 5100L).banner == null)
        val dismissed =
            locked.lockStack
                .single()
                .newest.context
                .tap()
        check(dismissed.dismissed && dismissed.tap() == dismissed)
        check(dismissed.pill(thread) == reminder.pill(thread) && dismissed.pill(thread) != null)
    }
}
