package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.chat.info.PersonPage.Call
import studio.apps.chat.info.PersonPage.Media
import studio.apps.chat.info.PersonPage.Person
import studio.apps.chat.info.PersonPage.Route
import studio.apps.chat.info.PersonPage.Thread
import studio.apps.chat.info.PersonPage.Visible
import studio.apps.chat.skin.SenderKind
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.Identity

class PersonPageTest {
    private val me = ContactId("me")
    private val peer = ContactId("peer")
    private val other = ContactId("other")
    private val chat = AppId("chat-skin")
    private val messages = AppId("second-skin")
    private val calls = AppId("phone-skin")
    private val first = ThreadId("first")
    private val second = ThreadId("second")
    private val group = ThreadId("group")
    private val person = Person(Identity(displayName = "P"), SenderKind.PERSON)
    private val self = Person(Identity(displayName = "O", kind = ContactKind.ME), SenderKind.PERSON)
    private val people = mapOf(me to self, peer to person, other to person)
    private val direct = mapOf(first to Thread(chat, "A", peer), second to Thread(messages, "B", peer))
    private val log = listOf(Call(peer, "two", "C"), Call(other, "skip", "other"), Call(peer, "one", "D"))

    @Test fun twoMessengersAndTwoCallsKeepTheirActualHostsAndIndividualKeys() {
        val page = assertNotNull(Visible(people, direct, calls, log).page(peer) { it.masked })
        val sent = mutableListOf<Route>()
        for (row in page.rows) page.open(row, sent::add)
        assertEquals(listOf("A", "B", "C", "D"), page.rows.map { it.label })
        assertEquals(
            listOf<Route>(
                Route.Conversation(chat, first), Route.Conversation(messages, second),
                Route.LogRow(calls, "two"), Route.LogRow(calls, "one"),
            ),
            sent,
        )
    }

    @Test fun mediaNeedsARevealedSourceAndGroupsRequireBothMembers() {
        val hidden = ThreadId("hidden")
        val threads = direct + mapOf(
            group to Thread(messages, "G", null, setOf(me, peer)),
            ThreadId("unshared") to Thread(chat, "X", null, setOf(peer, other)),
            ThreadId("another") to Thread(chat, "Y", other),
        )
        val item = Media(peer, group, 4, 7, "M", opened = true)
        val media = listOf(item, item.copy(opened = false), item.copy(sender = other), item.copy(thread = hidden))
        val page = assertNotNull(Visible(people, threads, calls = log, media = media).page(peer) { it.masked })
        assertEquals(listOf("A", "B", "M", "G"), page.rows.map { it.label })
        assertEquals(Route.Media(messages, group, 4, 7), page.rows[2].route)
        assertEquals(Route.Conversation(messages, group), page.rows[3].route)
    }

    @Test fun rewindDropsRowsAndRejectsStaleTapsEvenAtTheSamePosition() {
        val old = assertNotNull(Visible(people, direct, calls, log).page(peer) { it.masked })
        val current = assertNotNull(Visible(people, direct - first).page(peer) { it.masked })
        for (row in old.rows) current.open(row) { error("stale") }
        assertEquals(listOf("B"), current.rows.map { it.label })
        assertNull(Visible(people - peer, direct, calls, log).page(peer) { it.masked })
    }

    @Test fun reusingProfileCollectionsCannotRetargetARetainedView() {
        val cast = people.toMutableMap()
        val members = mutableSetOf(me, peer)
        val rooms = mutableMapOf(first to direct.getValue(first), group to Thread(chat, "G", null, members))
        val history = mutableListOf(log.first())
        val items = mutableListOf(Media(peer, group, 4, 7, "M", opened = true))
        val retained = Visible(cast, rooms, calls, history, items)

        cast.remove(peer)
        members.remove(peer)
        members.add(other)
        rooms[first] = rooms.getValue(first).copy(peer = other)
        history[0] = history[0].copy(peer = other)
        items[0] = items[0].copy(sender = other)
        items.add(Media(peer, group, 4, 8, "later", opened = true))
        val current = Visible(cast, rooms, calls, history, items)

        val before = assertNotNull(retained.page(peer) { it.masked })
        val after = assertNotNull(current.page(other) { it.masked })
        assertEquals(peer, before.contact)
        assertEquals(other, after.contact)
        assertEquals(before.heading, after.heading)
        assertEquals(listOf("A", "C", "M", "G"), before.rows.map { it.label })
        assertEquals(listOf("A", "C", "M", "G"), after.rows.map { it.label })
        assertTrue(assertNotNull(retained.page(other) { it.masked }).rows.isEmpty())
        assertNull(current.page(peer) { it.masked })
        for (row in before.rows) after.open(row) { error("same destination, different contact") }
    }

    @Test fun ownerIsTheUniqueCastPlayerAndAServiceHasNoPage() {
        val visible = Visible(people + (peer to person.copy(kind = SenderKind.SERVICE)))
        assertNull(visible.page(peer) { it.masked })
        assertEquals("O", visible.owner { it.masked }?.heading)
        assertTrue(assertNotNull(visible.page(me) { it.masked }).rows.isEmpty())
        assertNull(Visible(people - me).owner { it.masked })
        assertNull(Visible(people + (other to self)).owner { it.masked })
    }

    @Test fun ambiguousKeysCannotOpenTheWrongCallOrMedia() {
        val duplicated = log + Call(other, "one", "collision")
        val item = Media(peer, first, 1, 0, "M", opened = true)
        val items = listOf(item, item.copy(label = "collision"), item.copy(episode = 2), item.copy(thread = second))
        val page = assertNotNull(Visible(people, direct, calls, duplicated, items).page(peer) { it.masked })
        assertEquals(listOf<Route>(
            Route.Conversation(chat, first), Route.Conversation(messages, second),
            Route.LogRow(calls, "two"), Route.Media(chat, first, 2, 0), Route.Media(messages, second, 1, 0),
        ), page.rows.map { it.route })
    }
}
