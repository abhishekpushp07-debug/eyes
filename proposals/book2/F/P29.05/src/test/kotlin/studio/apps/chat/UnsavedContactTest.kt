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
import studio.engine.query.ThreadBirth
import studio.engine.query.ThreadBirth.Position
import studio.engine.query.ThreadBirth.Reveal
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Identity
import studio.script.model.NumberDirectory
import studio.script.model.NumberId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind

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

    private val mask = NumberId("7•• 12")
    private val identity = Identity(mask, "Guest", saved = false, kind = ContactKind.UNKNOWN_NUMBER)
    private val directory = checkNotNull(
        NumberDirectory.fromCast(
            listOf(
                Contact(ContactId("self"), "Player", kind = ContactKind.ME),
                Contact(ContactId("peer"), "Guest", listOf("7…12"), kind = ContactKind.UNKNOWN_NUMBER),
                Contact(ContactId("peer2"), "Other"),
            ),
            mapOf(ContactId("peer") to identity, ContactId("peer2") to Identity(NumberId("8•• 12"))),
        ),
    )

    private val app = AppId("primary")
    private val other = AppId("secondary")
    private val room = ThreadId("room")
    private val host = UnsavedContact.Host()
    private fun thread(id: String, kind: ThreadKind, owner: AppId = app, peer: String = member.id) =
        ThreadDef(ThreadId(id), id, kind, id, owner, listOf(ContactId(player.id), ContactId(peer)))

    private val table = listOf(
        thread("room", ThreadKind.GROUP),
        thread("dm", ThreadKind.UNKNOWN_NUMBER),
        thread("foreign", ThreadKind.SMS, other),
        thread("archive", ThreadKind.ARCHIVE),
        thread("app", ThreadKind.APP),
        thread("another", ThreadKind.CHAT, peer = "peer2"),
    )

    @Test fun hostReadsBothListsButOpensOnlyTheGroupMessengersDirectRow() {
        val before = table.filter { it.id != ThreadId("dm") }.mapIndexed { i, def -> Reveal(Position(1, i), def.id) }
        var state = checkNotNull(ThreadBirth.resume(before).getOrNull())
        val declarations = table.toMutableList()
        val binding = checkNotNull(host.bind(page, app, room, declarations) {
            state.rows.mapTo(mutableSetOf()) { it.id }
        })
        declarations.clear()
        assertEquals(Message.Line("none"), binding.message { "none\nnext" })
        val arrival = Reveal(Position(1, before.size), room, ThreadId("dm"))
        state = checkNotNull(state.reveal(arrival).getOrNull()).next
        assertEquals(Message.Open("dm"), binding.message { error("unexpected lookup") })
        state = checkNotNull(ThreadBirth.resume(before).getOrNull())
        assertEquals(Message.Line("none"), binding.message { "none" })
        val calls = mutableListOf<String>()
        binding.call { calls += it }
        assertEquals(listOf("peer"), calls)
    }

    @Test fun invalidSourceOrReusedThreadIdCannotSelectADestination() {
        val ids = table.mapTo(mutableSetOf()) { it.id }
        assertNull(host.bind(page, other, room, table) { ids })
        assertNull(host.bind(page, app, ThreadId("dm"), table) { ids })
        assertNull(host.bind(page, app, room, listOf(thread("room", ThreadKind.GROUP, peer = "peer2"))) { ids })
        assertNull(host.bind(page, app, room, table + thread("dm", ThreadKind.SMS, other)) { ids })
        val twin = thread("twin", ThreadKind.CHAT)
        val binding = checkNotNull(host.bind(page, app, room, table + twin) { ids + twin.id })
        assertEquals(Message.Line("none"), binding.message { "none" })
    }

    @Test fun staleOrMissingGroupSuppressesBothActions() {
        var rows: Set<ThreadId>? = null
        val binding = checkNotNull(host.bind(page, app, room, table) { rows })
        fun silent() {
            assertNull(binding.message { error("stale lookup") })
            binding.call { error("stale call") }
        }
        silent()
        rows = setOf(ThreadId("dm"))
        silent()
        rows = setOf(room, ThreadId("dm"))
        assertEquals(Message.Open("dm"), binding.message { error("unexpected lookup") })
        assertNull(host.bind(page, other, room, table) { rows })
        silent()
    }

    @Test fun replacingOrClosingThePageRevokesRetainedAndInFlightActions() {
        val visible = setOf(room, ThreadId("dm"))
        val old = checkNotNull(host.bind(page, app, room, table) { error("old rows read") })
        val next = checkNotNull(host.bind(page, app, room, table) {
            host.clear()
            visible
        })
        assertNull(old.message { error("stale lookup") })
        old.call { error("stale call") }
        assertNull(next.message { error("stale lookup") })
        next.call { error("stale call") }
        val last = checkNotNull(host.bind(page, app, room, table) { setOf(room) })
        assertNull(last.message {
            host.clear()
            "none"
        })
        last.call { error("stale call") }
    }

    @Test fun castAliasAndFullNumberFollowTheSamePrivateRowAcrossRestore() {
        val speaker = member.copy(id = checkNotNull(directory.resolve("7…12")).value, name = "7…12")
        val contact = checkNotNull(
            UnsavedContact.fromCast(player, speaker, directory, identity, "~ ", groups) { "+0 " + it.masked },
        )
        assertEquals("~ Guest", contact.groupName)
        assertEquals("+0 7•• 12", contact.maskedNumber)
        val peer = checkNotNull(directory.resolve(mask)).value
        val dm = SenderThread("private", SenderThreadKind.UNKNOWN_NUMBER, listOf(player.id, peer))
        val declared = listOf(threads.first(), threads.last(), dm)
        val room = ThreadId("room")
        val earlier = listOf(Reveal(Position(1, 0), room), Reveal(Position(1, 1), ThreadId("other")))
        val arrival = Reveal(Position(1, 2), room, ThreadId(dm.id))
        var current = checkNotNull(ThreadBirth.resume(earlier).getOrNull())
        fun tap() = contact.message(declared, current.rows.mapTo(mutableSetOf()) { it.id.value }) { "none" }

        assertEquals(Message.Line("none"), tap())
        val emission = checkNotNull(current.reveal(arrival).getOrNull())
        current = emission.next
        assertEquals(Message.Open(dm.id), tap())
        current = checkNotNull(ThreadBirth.resume(earlier + arrival).getOrNull())
        assertEquals(Message.Open(dm.id), tap())
        current = checkNotNull(ThreadBirth.resume(earlier).getOrNull())
        assertEquals(Message.Line("none"), tap())
        contact.call { assertEquals(peer, it) }
    }

    @Test fun aDifferentOrUnresolvedNumberCannotBeMadeToMatchByFormatting() {
        fun rejected(record: Identity) {
            assertNull(UnsavedContact.fromCast(player, member, directory, record, "~", groups) {
                error("invalid identity reached formatting")
            })
        }
        rejected(identity.copy(number = NumberId("8•• 12")))
        rejected(identity.copy(number = NumberId("7…12")))
        rejected(identity.copy(number = NumberId("7••12")))
        rejected(identity.copy(number = null))
        rejected(identity.copy(saved = true))
        rejected(identity.copy(kind = ContactKind.SYSTEM))
        rejected(identity.copy(kind = ContactKind.ME))
    }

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
