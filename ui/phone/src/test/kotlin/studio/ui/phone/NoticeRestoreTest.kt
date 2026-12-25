package studio.ui.phone

import studio.engine.session.Intent
import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.notify.ArrivalCues
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Fixed timeline and sequence boundaries for the restore fixture.
internal class NoticeRestoreTest {
    private val external = SysEvent("app.notice", mapOf("app" to "Journal", "text" to "Desk"))
    private val reminder = SysEvent("reminder", mapOf("label" to "Break"))
    private val rows =
        listOf(
            Op.Enter(chat),
            Op.Sys(external, StoryInstant(START)),
            Op.Sys(
                reminder,
                StoryInstant(START + 1),
            ),
        )
    private val program = NoticeProgram(rows, follow = true)

    @Test
    fun dismissedAppStaysGoneAndEarlierReminderReturnsOnlyInTheShade() {
        OpeningSlot(program.title, program.episode).use { slot ->
            dismissFirstApp(slot)
            val time = slot.timer
            val next = slot.open()
            val restored = SessionNotices(next, program.title, time.clock, time.scope)
            time.advance(NOW)
            val frame = restored.state.value
            assertIs<NoticeTarget.Reminder>(
                frame.shade
                    .flatten()
                    .single()
                    .context,
            )
            assertNull(frame.center.banner)
            assertTrue(
                frame.center.queue.pending
                    .isEmpty(),
            )
            assertNull(ArrivalCues(program.title).visible(frame))

            next.intent(Intent.Route("title", null, frame.playback))
            next.intent(Intent.RestartEpisode)
            next.intent(Intent.Unlock())
            time.advance(NOW)
            assertEquals(0, next.state.value.restoredThrough)
            assertTrue(
                next.state.value.viewState.player.dismissedNotices
                    .isEmpty(),
            )
            val deadline = time.nowMs + TIMEOUT
            while (restored.state.value.center.banner == null && time.nowMs < deadline) time.advance(TICK)
            assertIs<NoticeTarget.External>(assertNotNull(restored.state.value.center.banner).context)
            slot.release(next)
        }
    }

    private fun dismissFirstApp(slot: OpeningSlot) {
        val time = slot.timer
        val first = slot.open()
        val feed = SessionNotices(first, program.title, time.clock, time.scope)
        first.intent(Intent.Unlock())
        time.advanceUntilIdle()
        val before = feed.state.value
        val app = before.shade.flatten().single { it.context is NoticeTarget.External }
        feed.tap(before.playback, app.context) { error("Passive rows cannot navigate") }
        slot.flush(first)
        slot.release(first)
    }

    private companion object {
        const val START = 360L
        const val NOW = 0L
        const val TIMEOUT = 10_000L
        const val TICK = 10L
    }
}
