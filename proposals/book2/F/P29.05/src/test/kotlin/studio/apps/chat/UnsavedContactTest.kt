package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.chat.info.UnsavedContact
import studio.apps.chat.info.UnsavedContact.Message
import studio.apps.chat.skin.Sender
import studio.apps.chat.skin.SenderKind
import studio.apps.chat.skin.SenderThread

internal class UnsavedContactTest {
    private val member = Sender("peer", "Guest", SenderKind.UNKNOWN)
    private val groups = mutableListOf("Room", "Club")
    private val page = checkNotNull(UnsavedContact.fromGroup(member, false, "+X ** 07", "~ ", groups))
    private val threads = listOf(SenderThread("room"), SenderThread("dm", "peer"), SenderThread("other", "peer2"))

    @Test fun samePageChecksCurrentRowsAtTapTime() {
        val visible = mutableSetOf("room", "other")
        val line = Message.Line("unavailable")
        assertEquals(line, page.message(threads, visible) { "unavailable" })
        visible += "dm"
        assertEquals(Message.Open("dm"), page.message(threads, visible) { error("unexpected lookup") })
        visible -= "dm"
        assertEquals(line, page.message(threads, visible) { "unavailable" })
    }

    @Test fun neverRoutesByDisplayNameOrByGroupId() {
        val rooms = listOf(SenderThread("peer"), SenderThread("other", "Guest"))
        for (breakChar in "\n\r\u0085\u2028\u2029") {
            assertEquals(Message.Line("none"), page.message(rooms, setOf("peer", "other")) { "none${breakChar}extra" })
        }
    }

    @Test fun ambiguousVisibleDestinationsDoNotChooseAnArbitraryThread() {
        val rooms = threads + SenderThread("duplicate", "peer")
        assertEquals(Message.Line("none"), page.message(rooms, setOf("dm", "duplicate")) { "none" })
        assertEquals(Message.Open("dm"), page.message(rooms, setOf("dm")) { error("unexpected lookup") })
    }

    @Test fun pageKeepsTitleFormattingAndShowsOnlySuppliedFields() {
        groups.clear()
        assertEquals("~ Guest", page.groupName)
        assertEquals("+X ** 07", page.maskedNumber)
        assertEquals(listOf("Room", "Club"), page.groupsInCommon)
        assertNull(page.lastSeen)
        assertNull(page.photo)
        assertNull(page.about)
        val supplied = checkNotNull(
            UnsavedContact.fromGroup(Sender("a", "A"), false, "**0", "~", groups, "t", "asset", "bio"),
        )
        assertEquals(listOf("t", "asset", "bio"), listOf(supplied.lastSeen, supplied.photo, supplied.about))
    }

    @Test fun savedMembersServicesAndMissingIdentitiesHaveNoUnsavedPage() {
        fun open(sender: Sender, saved: Boolean = false, number: String? = "**0") =
            UnsavedContact.fromGroup(sender, saved, number, "~", groups)
        assertNull(open(member, saved = true))
        assertNull(open(member.copy(kind = SenderKind.SERVICE)))
        assertNull(open(member.copy(id = "")))
        assertNull(open(member, number = null))
        assertNull(open(member, number = " "))
    }

    @Test fun callDelegatesOnceToTheUnwrittenCallHandlerForTheResolvedPeer() {
        val calls = mutableListOf<String>()
        page.call { calls += it }
        assertEquals(listOf("peer"), calls)
    }
}
