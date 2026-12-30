package studio.ui.phone

import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.NoticeControls
import studio.ui.phone.notify.NoticeFrame
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.PlaybackNotices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Shade, badges and recap of each phone hold what came to this phone. */
@Suppress("MagicNumber") // Minutes of the story and hours of the player.
internal class PhonesNoticesTest {
    private val nine = StoryInstant(540)
    private val alarm = Op.Sys(SysEvent("reminder", mapOf("label" to "Tea")), nine)

    private fun line(
        text: String,
        minute: Long,
    ) = Op.Say(sender, Body.Text(text), nine + minute)

    private fun take(
        phone: String,
        minute: Long,
    ) = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to phone, "holder" to sender.value)), nine + minute)

    private fun played(
        ops: List<Op>,
        check: (List<Pair<SessionState, NoticeFrame>>, () -> Unit, (Long) -> NoticeFrame) -> Unit,
    ) {
        val program = NoticeProgram(ops, follow = false, opening = nine)
        val devices =
            listOf("ash" to chat, "kit" to group).map { (id, own) ->
                Device(PhoneId(id), sender, listOf(own.id))
            }
        val title =
            program.title.copy(
                tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
            )
        val turns = PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("ash"), sender))
        val episode = program.episode.withTables(mapOf(PhoneTurns.TABLE.name to turns))
        program.session(episode, title).use { time ->
            val session = time.director
            val notices = PlaybackNotices(title, session.state.value.playback)
            val seen = mutableListOf<Pair<SessionState, NoticeFrame>>()

            fun look(state: SessionState) = notices.advance(state, NoticeControls(state.playback), time.nowMs)
            time.observe(session.state) { seen += it to look(it) }
            check(
                seen,
                {
                    session.intent(Intent.Unlock())
                    time.advanceUntilIdle()
                },
                { away ->
                    session.intent(Intent.Pause)
                    time.advance(away)
                    session.intent(Intent.Resume)
                    time.advance(0)
                    look(session.state.value)
                },
            )
        }
    }

    private fun NoticeFrame.told() = shade.flatten().map { it.context }

    @Test
    fun aReminderStaysOnItsPhone() {
        val away = listOf(take("kit", 5), Op.Enter(group), line("Here", 6))
        val back = listOf(take("ash", 10), Op.Enter(chat), line("Again", 11))
        for (place in listOf(chat, OpContext.InApp(NoticePlayback.app))) {
            played(listOf(Op.Enter(place), alarm, Op.Enter(chat), line("Look", 1)) + away + back) { seen, unlock, _ ->
                val counts = mutableListOf<Pair<Int, Int>>()
                repeat(3) {
                    unlock()
                    val told = seen.last().second.told()
                    counts += told.count { it is NoticeTarget.Reminder } to told.count { it is NoticeTarget.Open }
                }
                // On the last phone the reminder is there again, with the message from before and the new one.
                assertEquals(listOf(0 to 0, 1 to 1, 1 to 2), counts, "$place")
                val kit = seen.filter { Phones.inHand(it.first)?.phone?.value == "kit" }.flatMap { it.second.told() }
                assertEquals(setOf<NoticeTarget>(NoticeTarget.Open(group)), kit.toSet(), "$place")
            }
        }
    }

    /** Hours later he is told what he missed on the phone in his hand and not what he had seen on the other one. */
    @Test
    fun theRecapBelongsToThePhoneInHand() {
        val ops = listOf(Op.Enter(chat), line("Look", 1), take("kit", 5), Op.Enter(group), line("Here", 6))
        played(ops) { _, unlock, leave ->
            unlock()
            unlock()
            val recap = assertNotNull(leave(7 * 3_600_000L).recap)
            assertEquals(setOf<Any>(NoticeTarget.Open(group)), recap.rows.map { it.row.context }.toSet())
        }
    }
}
