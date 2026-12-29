package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.chat.info.UnsavedContact
import studio.apps.chat.info.UnsavedContact.Message
import studio.apps.chat.skin.Sender
import studio.apps.chat.skin.SenderKind
import studio.apps.chat.skin.SenderThread
import studio.apps.chat.skin.SenderThreadKind

internal class UnsavedContactTest {
    private val player = Sender("self", "Player", SenderKind.ME)
    private val member = Sender("peer", "Guest", SenderKind.UNKNOWN)
    private val groups = mutableListOf("Room", "Club")
    private val page = checkNotNull(UnsavedContact.fromGroup(player, member, false, "+X ** 07", "~ ", groups))
    private val threads = listOf(
        SenderThread("room", SenderThreadKind.GROUP, listOf("self", "peer")),
        SenderThread("dm", SenderThreadKind.UNKNOWN_NUMBER, listOf("peer", "self")),
        SenderThread("other", SenderThreadKind.CHAT, listOf("peer2")),
    )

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
        val rooms = listOf(
            SenderThread("peer", SenderThreadKind.GROUP, listOf("peer")),
            SenderThread("other", SenderThreadKind.CHAT, listOf("Guest")),
        )
        for (breakChar in "\n\r\u000B\u000C\u0085\u2028\u2029") {
            assertEquals(Message.Line("none"), page.message(rooms, setOf("peer", "other")) { "none${breakChar}extra" })
        }
    }

    @Test fun onlyTheResolvedPeerCanShareADirectThreadWithThePlayer() {
        for (kind in listOf(SenderThreadKind.CHAT, SenderThreadKind.SMS, SenderThreadKind.UNKNOWN_NUMBER)) {
            fun press(vararg members: String) =
                page.message(listOf(SenderThread("dm", kind, members.toList())), setOf("dm")) { "none" }
            assertEquals(Message.Open("dm"), press("peer"))
            assertEquals(Message.Open("dm"), press("self", "peer"))
            assertEquals(Message.Line("none"), press())
            assertEquals(Message.Line("none"), press("self"))
            assertEquals(Message.Line("none"), press("peer", "peer2"))
            assertEquals(Message.Line("none"), press("peer2", "self", "peer"))
        }
    }

    @Test fun ambiguousVisibleDestinationsDoNotChooseAnArbitraryThread() {
        val rooms = threads + SenderThread("duplicate", SenderThreadKind.CHAT, listOf("peer"))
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
            UnsavedContact.fromGroup(player, Sender("a", "A"), false, "**0", "~", groups, "t", "asset", "bio"),
        )
        assertEquals(listOf("t", "asset", "bio"), listOf(supplied.lastSeen, supplied.photo, supplied.about))
    }

    @Test fun savedMembersServicesAndMissingIdentitiesHaveNoUnsavedPage() {
        fun open(sender: Sender, saved: Boolean = false, number: String? = "**0") =
            UnsavedContact.fromGroup(player, sender, saved, number, "~", groups)
        assertNull(open(member, saved = true))
        assertNull(open(member.copy(kind = SenderKind.ME)))
        assertNull(open(member.copy(kind = SenderKind.SYSTEM)))
        assertNull(open(member.copy(kind = SenderKind.SERVICE)))
        assertNull(open(member.copy(id = player.id)))
        assertNull(UnsavedContact.fromGroup(Sender("a", "A"), member, false, "**0", "~", groups))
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
