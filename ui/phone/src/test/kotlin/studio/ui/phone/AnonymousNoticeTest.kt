package studio.ui.phone

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.director.RevealedWorld
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.DirectorNotices
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.plugin.maskedNumber
import studio.ui.phone.shell.shadeGroups
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // One synthetic delivery, its occurrence and the initial clock.
internal class AnonymousNoticeTest {
    private val program = NoticeProgram(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Hello"))), false)

    @Test
    fun onlyAnAlreadyMaskedLabelWithAtMostFourDigitsCanPassThrough() {
        listOf("•• 0123", "+00••", "***", "(••) ١٢-٣٤").forEach { value -> assertTrue(maskedNumber(value) == value) }
        val invalid = listOf("", "+001234567", "Guest ••", "•• 01234", "•• ١٢٣٤٥", "••\n0123")
        val hidden = listOf("••𝟚", "••²", "••\u202E0123", "••\u20660123", "••\u200D0123")
        (invalid + hidden).forEach { value ->
            assertTrue(maskedNumber(value) == "••••")
        }
    }

    @Test
    fun anonymousArrivalKeepsItsRouteAndCountsWithoutExposingAnIdentity() {
        val raw = "+001234567"
        val original = program.title.cast
        val thread = ThreadDef(chat.id, raw, ThreadKind.UNKNOWN_NUMBER, raw, app, original.contacts.map { it.id })
        val title = program.title.copy(cast = Cast(original.contacts, listOf(thread)))
        val source = DirectorNotices(title)
        val world = Vm.run(program.episode, World.start(title, program.episode)).world
        val prefix = source.prefix(RevealedWorld(world, 1))
        val notice = Notice(chat, sender, "Hello", NoticeKind.MESSAGE, seq = 1)
        val state = DirectorState(revealed = 1, notices = persistentListOf(notice))
        val center = NotificationCenter<NoticeTarget>()
        val lock = center.advance(source.select(state, prefix), 0L)
        assertTrue(
            lock.lockStack
                .single()
                .newest.sender == "••••",
        )
        val selection = source.select(state.copy(locked = false), prefix)
        val visible = center.advance(selection, 0L)
        assertEquals(1, visible.badges.apps[app])
        assertEquals(1, visible.badges.threads[chat.id])
        val banner = checkNotNull(visible.banner)
        assertTrue(banner.sender == "••••")
        assertTrue(banner.context == NoticeTarget.Open(chat))
        val shade = shadeGroups(selection.notices, selection.focus, { it.seq }, { it.context })
        assertTrue(shade.single().single().sender == "••••")
        val grouped = checkNotNull(source.arrival(notice.copy(kind = NoticeKind.GROUP), 1))
        assertTrue(grouped.sender == "••••" && grouped.preview == "Hello")
    }
}
