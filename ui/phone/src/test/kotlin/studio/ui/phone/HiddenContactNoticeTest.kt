package studio.ui.phone

import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.DirectorNotices
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // First notice before any delivered items.
internal class HiddenContactNoticeTest {
    private val caller = Contact(sender, "Hidden", kind = ContactKind.UNKNOWN_NUMBER)
    private val me = Contact(player, "Player", kind = ContactKind.ME)
    private val base = NoticeProgram(emptyList(), false).title

    private fun source(
        kind: ThreadKind,
        title: String,
    ): DirectorNotices {
        val thread = ThreadDef(chat.id, title, kind, title, app, listOf(me.id, caller.id))
        return DirectorNotices(base.copy(cast = Cast(listOf(me, caller), listOf(thread))))
    }

    @Test
    fun noIdentityIsAddedToGroupPreviewsOrAccessibilityLabels() {
        val notices = source(ThreadKind.GROUP, "Team")
        val input = Notice(chat, sender, "Visible", NoticeKind.GROUP, seq = 1)
        val row = checkNotNull(notices.arrival(input, 0))
        assertTrue(row.sender == "Team" && row.preview == "Visible")
    }

    @Test
    fun waitingInputShowsOnlyTheResolvedDestination() {
        val composing = Notice(chat, null, "+000000000", NoticeKind.MESSAGE)
        val notices = source(ThreadKind.SMS, "+000000000")
        val hidden = checkNotNull(notices.arrival(composing, 0))
        assertTrue(hidden.sender == "••••" && hidden.preview.isEmpty())
        val team = source(ThreadKind.GROUP, "Team")
        val visible = checkNotNull(team.arrival(composing.copy(preview = "Team"), 0))
        assertTrue(visible.sender == "Team" && visible.preview.isEmpty())
        assertNull(notices.arrival(composing.copy(sender = sender), 0))
        assertNull(notices.arrival(composing.copy(kind = NoticeKind.SYSTEM), 0))
        assertNull(notices.arrival(composing.copy(part = 1), 0))
    }

    @Test
    fun anAnonymousCallerCanUseAnOrdinaryDirectThread() {
        val input = Notice(chat, sender, "Visible", NoticeKind.MESSAGE, seq = 1)
        for (kind in listOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.ARCHIVE)) {
            val notices = source(kind, "+000000000")
            val row = checkNotNull(notices.arrival(input, 0))
            assertTrue(row.sender == "••••" && row.preview == "Visible")
            val composing = input.copy(sender = null, seq = null, preview = "")
            assertTrue(notices.arrival(composing, 0)?.sender == "••••")
        }
    }
}
