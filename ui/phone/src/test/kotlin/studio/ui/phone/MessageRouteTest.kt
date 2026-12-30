package studio.ui.phone

import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.Edit
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.shell.InstalledRoutes
import studio.ui.phone.shell.messageRoute
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
