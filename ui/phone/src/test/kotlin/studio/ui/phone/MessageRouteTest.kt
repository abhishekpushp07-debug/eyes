package studio.ui.phone

import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.kernel.PhoneId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.Device
import studio.script.model.story.Edit
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.shell.InstalledRoutes
import studio.ui.phone.shell.messageRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** Where a kept line or a result opens the chat. */
@Suppress("MagicNumber")
internal class MessageRouteTest {
    private val edited = SysEvent(Edit.EDITED, mapOf("who" to "Jo Carter", "text" to "Bring the rope"))
    private val strange = SysEvent(Edit.EDITED, mapOf("who" to "Nobody", "text" to "Bring nobody"))
    private val lines = listOf(Op.Say(sender, Body.Text("Bring the lamp")), Op.Sys(edited, null), Op.Sys(strange, null))

    @Test
    fun aLineThatChangedAMessageOpensTheMessageWhereItStands() {
        val program = NoticeProgram(listOf(Op.Enter(chat)) + lines, follow = false)
        val apps = program.title.cast.threads
        val routes = InstalledRoutes(apps.map { it.host }.toSet(), apps.associate { it.id to it.host })
        program.session().use { time ->
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            time.advanceUntilIdle()
            val call = owner.state.value.director.notices
            owner.intent(Intent.Unlock(call.first()))
            time.advanceUntilIdle()
            val frame = owner.state.value
            val rows = frame.view.items(chat).map { it.seq }
            assertEquals(listOf(1, 2, 3), rows)
            val opened = rows.map { owner.messageRoute(frame, program.title, routes, chat.id, it)?.at }
            assertEquals(listOf(1L, 1L, null), opened)
        }
    }

    /** A kept line of the phone that was laid down leads nowhere while another one is in the hand. */
    @Test
    fun aMessageOnAnotherPhoneOpensNothingHere() {
        val turn = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "kit", "holder" to sender.value))
        val ops = lines.take(1) + Op.Sys(turn, null) + Op.Enter(group) + lines.take(1)
        val program = NoticeProgram(listOf(Op.Enter(chat)) + ops, follow = false)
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
        val apps = title.cast.threads
        val routes = InstalledRoutes(apps.map { it.host }.toSet(), apps.associate { it.id to it.host })
        program.session(episode, title).use { time ->
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            repeat(2) {
                owner.intent(Intent.Unlock())
                time.advanceUntilIdle()
            }
            val frame = owner.state.value
            assertFalse(frame.director.locked)
            val (old, new) =
                listOf(chat, group).map {
                    frame.view
                        .items(it)
                        .first()
                        .seq
                }
            assertNull(owner.messageRoute(frame, title, routes, chat.id, old))
            assertEquals(new.toLong(), owner.messageRoute(frame, title, routes, group.id, new)?.at)
        }
    }
}
