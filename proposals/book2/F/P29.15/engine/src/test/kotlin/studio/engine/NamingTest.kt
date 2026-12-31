package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.engine.query.ThreadBirth
import studio.engine.world.searchInbox
import studio.engine.world.searchDirect
import studio.kernel.AppId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.engine.world.Naming
import studio.engine.world.RevealedInbox
import studio.engine.world.SenderStamp
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Identity
import studio.script.model.NumberId
import studio.script.model.ir.SysEvent

internal class NamingTest {
    private val id = ContactId("member")
    private val thread = ThreadId("direct")
    private val visible = mapOf(thread to id)
    private val label = "7•• 12"
    private val identity = Identity(NumberId(label), "Member", false)
    private val start = assertNotNull(Naming.start(mapOf(id to identity)))
    private fun event(vararg fields: Pair<String, String>) =
        SysEvent("contact.named", mapOf("number" to label, "name" to "Blue", *fields))
    private fun SenderStamp.text(group: Boolean = false) = label(group, "~ ") { "+0 " + it.masked }

    @Test fun unsavedRevealChangesCurrentSurfacesWithoutRewritingOldRows() {
        val earlier = assertNotNull(start[id])
        val after = start.reveal(event())
        val current = assertNotNull(after[id])
        assertEquals("+0 7•• 12", earlier.text())
        assertEquals("~ Member", earlier.text(true))
        assertEquals("Blue", current.text())
        assertEquals("~ Blue", current.text(true))
        assertFalse(current.identity.saved)
        assertSame(after, after.reveal(event()))
    }

    @Test fun searchUsesOnlyVisibleThreadsAndRevealedNames() {
        assertTrue(start.search("Member", visible).isEmpty())
        assertTrue(start.search("Blue", visible).isEmpty())
        val after = start.reveal(event())
        for (query in listOf("bLuE", label, "•• 12")) assertEquals(listOf(thread), after.search(query, visible))
        assertTrue(after.search("Blue", emptyMap()).isEmpty())
        assertTrue(after.search("700 12", visible).isEmpty())
        assertTrue(after.search("", visible).isEmpty())
    }

    @Test fun visibleDigitsCanCrossFormattingButNeverAMask() {
        val number = "7•• 12-34 56"
        val before = assertNotNull(Naming.start(mapOf(id to identity.copy(number = NumberId(number)))))
        val after = before.reveal(event("number" to number))
        for (view in listOf(before, after)) {
            assertEquals(listOf(thread), view.search("123456", visible))
            assertTrue(view.search("712", visible).isEmpty())
            assertTrue(view.search("123456", emptyMap()).isEmpty())
        }
        assertEquals(listOf(thread), after.search("Blue", visible))
        assertSame(before, before.reveal(event("number" to "7••123456")))
    }

    @Test fun repeatedNamingPreservesEachNoticeAndExplicitSavedState() {
        val first = start.reveal(event("saved" to "true"))
        val second = first.reveal(event("name" to "Green"))
        val third = second.reveal(event("saved" to "false"))
        assertEquals("Blue", first[id]?.text(true))
        assertEquals("Green", second[id]?.text(true))
        assertEquals("~ Blue", third[id]?.text(true))
        assertTrue(second.search("Blue", visible).isEmpty())
    }

    @Test fun invalidEventsNeverGuessOrPartiallyApply() {
        for (bad in listOf(event("number" to "12"), event("number" to "7••12"), event("name" to " "),
            event("name" to "A\nB"), event("saved" to "yes"), SysEvent("other", event().fields))) {
            assertSame(start, start.reveal(bad))
        }
        assertNull(Naming.start(mapOf(id to identity, ContactId("duplicate") to identity)))
    }

    private val me = ContactId("self")
    private fun row(key: String, kind: ThreadKind, members: List<ContactId> = listOf(id)) =
        ThreadDef(ThreadId(key), "Blue", kind, "Blue", AppId("chat"), members)

    @Test fun directSearchUsesRevealedIdentityAndNeverAGroupTitleOrMember() {
        val rows = listOf(
            row("group", ThreadKind.GROUP), row("archive", ThreadKind.ARCHIVE),
            row("app", ThreadKind.APP), row("unknown", ThreadKind.UNKNOWN_NUMBER),
            row("direct", ThreadKind.CHAT, listOf(me, id)), row("text", ThreadKind.SMS),
        )
        val expected = rows.takeLast(3).map { it.id }
        assertTrue(start.searchDirect("Blue", rows, me).isEmpty())
        val named = start.reveal(event())
        assertEquals(expected, named.searchDirect("Blue", rows, me))
        assertEquals(expected, named.searchDirect(label, rows, me))
        assertTrue(named.searchDirect("Blue", rows.take(3), me).isEmpty())
    }

    @Test fun ambiguousRoutesNeverBorrowAVisibleContact() {
        val rows = listOf(
            row("many", ThreadKind.CHAT, listOf(id, ContactId("other"))),
            row("self", ThreadKind.SMS, listOf(me)),
            row("collision", ThreadKind.CHAT), row("collision", ThreadKind.GROUP),
            row("collision", ThreadKind.CHAT),
        )
        assertTrue(start.searchDirect(label, rows, me).isEmpty())
    }

    @Test fun redirectAndRewindUseOnlySettledDestinations() {
        val empty = assertNotNull(ThreadBirth.resume().getOrNull())
        val item = ThreadBirth.Reveal(ThreadBirth.Position(1, 3), ThreadId("source"), thread)
        val delivered = assertNotNull(empty.reveal(item).getOrNull()).next
        val restored = assertNotNull(ThreadBirth.resume(listOf(item)).getOrNull())
        val named = start.reveal(event())
        for (snapshot in listOf(delivered, restored)) {
            for (query in listOf("Blue", "12")) {
                assertEquals(listOf(thread), named.searchInbox(query, snapshot, me) {
                    row(it.id.value, ThreadKind.CHAT)
                })
            }
            assertTrue(start.searchInbox("Blue", snapshot, me) { row("direct", ThreadKind.CHAT) }.isEmpty())
        }
        assertTrue(named.searchInbox(label, empty, me) { error("Unrevealed row") }.isEmpty())
    }

    @Test fun aLostOrReplacedParticipantCannotRetainTheOldLookup() {
        val item = ThreadBirth.Reveal(ThreadBirth.Position(1, 3), thread)
        val inbox = assertNotNull(ThreadBirth.resume(listOf(item)).getOrNull())
        val other = ContactId("other")
        val named = assertNotNull(Naming.start(mapOf(id to identity, other to Identity(displayName = "Green"))))
            .reveal(event())
        val replacement = row("direct", ThreadKind.CHAT, listOf(me, other))
        for (projection in listOf(null, row("direct", ThreadKind.CHAT, listOf(me)),
            row("different", ThreadKind.CHAT), replacement)) {
            for (query in listOf(label, "Blue")) {
                assertTrue(named.searchInbox(query, inbox, me) { projection }.isEmpty())
            }
        }
        assertEquals(listOf(thread), named.searchInbox("Green", inbox, me) { replacement })
    }

    @Test fun removalRenameAndRejoinShareOneSearchPrefix() {
        val direct = row("direct", ThreadKind.CHAT)
        fun item(seq: Int) = ThreadBirth.Reveal(ThreadBirth.Position(1, seq), ThreadId("group"), thread)
        val initial = assertNotNull(RevealedInbox.start(start))
        val joined = assertNotNull(initial.advance(item(1), direct))
        val gone = assertNotNull(joined.advance(item(2), null))
        val rename = ThreadBirth.Reveal(ThreadBirth.Position(1, 3))
        val renamed = assertNotNull(gone.advance(rename, null, event()))
        val back = assertNotNull(renamed.advance(item(4), direct))
        for (query in listOf("Blue", "12")) {
            assertTrue(gone.search(query, me).isEmpty())
            assertTrue(renamed.search(query, me).isEmpty())
            assertEquals(listOf(thread), back.search(query, me))
        }
        assertEquals(listOf(thread), joined.search("12", me))
        assertTrue(joined.search("Blue", me).isEmpty())
        assertEquals("~ Member", joined.naming[id]?.text(true))
        assertEquals("~ Blue", back.naming[id]?.text(true))
    }

    @Test fun invalidDestinationAndStaleRevealsCannotApplyAName() {
        val direct = row("direct", ThreadKind.UNKNOWN_NUMBER)
        val item = ThreadBirth.Reveal(ThreadBirth.Position(1, 2), thread)
        val initial = assertNotNull(RevealedInbox.start(start))
        assertNull(initial.advance(item, row("other", ThreadKind.CHAT), event()))
        val current = assertNotNull(initial.advance(item, direct))
        assertNull(current.advance(item, null, event()))
        assertNull(current.advance(ThreadBirth.Reveal(ThreadBirth.Position(1, 1)), null, event()))
        assertTrue(current.search("Blue", me).isEmpty())
        assertEquals(listOf(thread), current.search(label, me))
    }

    @Test fun groupedSeedsAndThreadlessNamesRestoreOnlyTheRequestedPrefix() {
        val direct = row("direct", ThreadKind.CHAT)
        fun delivered(seq: Int) = ThreadBirth.Reveal(ThreadBirth.Position(1, seq), ThreadId("group"), thread)
        val seed = RevealedInbox.Step(delivered(-2), direct, event("name" to "Red", "saved" to "true"))
        val rename = RevealedInbox.Step(ThreadBirth.Reveal(ThreadBirth.Position(1, -1)), null, event())
        val gone = RevealedInbox.Step(delivered(0), null)
        val back = RevealedInbox.Step(delivered(1), direct)
        val rewind = assertNotNull(RevealedInbox.resume(start, listOf(seed)))
        val named = assertNotNull(RevealedInbox.resume(start, listOf(rename, seed)))
        val absent = assertNotNull(RevealedInbox.resume(start, listOf(gone, seed, rename)))
        val restored = assertNotNull(RevealedInbox.resume(start, listOf(back, gone, seed, rename)))
        val live = assertNotNull(absent.advance(back.item, direct))
        for (query in listOf("Blue", "12")) {
            assertEquals(listOf(thread), named.search(query, me))
            assertTrue(absent.search(query, me).isEmpty())
            assertEquals(listOf(thread), restored.search(query, me))
            assertEquals(restored.search(query, me), live.search(query, me))
        }
        assertEquals("Red", rewind.naming[id]?.text())
        assertEquals("Blue", named.naming[id]?.text())
        assertTrue(assertNotNull(named.naming[id]).identity.saved)
        assertTrue(named.search("Red", me).isEmpty())
        assertTrue(rewind.search("Blue", me).isEmpty())
        assertEquals(listOf(thread), rewind.search("12", me))
        assertNull(named.advance(seed.item, direct))
        assertNull(restored.advance(gone.item, null))
    }

    @Test fun invalidHistoryCannotReturnAPartiallyNamedInbox() {
        val item = ThreadBirth.Reveal(ThreadBirth.Position(1, 0), thread)
        val seed = RevealedInbox.Step(item, row("direct", ThreadKind.CHAT), event())
        val duplicate = seed.copy(item = ThreadBirth.Reveal(item.at), destination = null)
        assertNull(RevealedInbox.resume(start, listOf(seed, duplicate)))
        assertNull(RevealedInbox.resume(start, listOf(seed.copy(destination = row("wrong", ThreadKind.CHAT)))))
        assertNull(RevealedInbox.resume(start, listOf(seed.copy(item = ThreadBirth.Reveal(item.at)))))
        assertTrue(start.search("Blue", visible).isEmpty())
    }

    @Test fun replacingThePeerAndRewindingKeepHeadersAndSearchAtTheSameCursor() {
        val other = ContactId("second")
        val mask = "8•• 34"
        val cast = assertNotNull(Naming.start(mapOf(id to identity, other to Identity(NumberId(mask), saved = false))))
        fun step(seq: Int, peer: ContactId, name: SysEvent) = RevealedInbox.Step(
            ThreadBirth.Reveal(ThreadBirth.Position(1, seq), thread),
            row("direct", ThreadKind.CHAT, listOf(me, peer)), name,
        )
        val first = step(1, id, event("saved" to "true"))
        val second = step(2, other, event("number" to mask, "name" to "Green", "saved" to "false"))
        val before = assertNotNull(RevealedInbox.resume(cast, listOf(first)))
        val notice = assertNotNull(before.directStamp(thread, me))
        val live = assertNotNull(before.advance(second.item, second.destination, second.event))
        val replay = assertNotNull(RevealedInbox.resume(cast, listOf(second, first)))
        val rewind = assertNotNull(RevealedInbox.resume(cast, listOf(first)))
        for (snapshot in listOf(before, rewind, live, replay)) {
            val switched = snapshot === live || snapshot === replay
            val stamp = assertNotNull(snapshot.directStamp(thread, me))
            assertEquals(if (switched) "Green" else "Blue", stamp.text())
            assertEquals(!switched, stamp.identity.saved)
            for (query in listOf("Blue", label, "12", "Green", mask, "34")) {
                val matches = switched == (query in listOf("Green", mask, "34"))
                assertEquals(if (matches) listOf(thread) else emptyList(), snapshot.search(query, me), query)
            }
        }
        assertEquals("Blue", notice.text(true))
        assertNull(assertNotNull(live.advance(ThreadBirth.Reveal(ThreadBirth.Position(1, 3), thread), null))
            .directStamp(thread, me))
    }

    @Test fun retainedPersonFollowsRenameButCannotRenderAnotherPeerOnTheSameRoute() {
        val other = ContactId("second")
        val second = Identity(NumberId("8•• 34"), "Member", false)
        val cast = assertNotNull(Naming.start(mapOf(id to identity, other to second)))
        val initial = assertNotNull(RevealedInbox.start(cast))
        fun delivery(seq: Int) = ThreadBirth.Reveal(ThreadBirth.Position(1, seq), thread)
        val first = row("direct", ThreadKind.CHAT, listOf(me, id))
        val shown = assertNotNull(initial.advance(delivery(1), first))
        val notice = assertNotNull(shown.personStamp(thread, me, id))
        val rename = ThreadBirth.Reveal(ThreadBirth.Position(1, 2))
        val named = assertNotNull(shown.advance(rename, null, event()))
        assertEquals("Blue", named.personStamp(thread, me, id)?.text())
        val replacement = row("direct", ThreadKind.CHAT, listOf(me, other))
        val live = assertNotNull(named.advance(delivery(3), replacement))
        assertNull(live.personStamp(thread, me, id))
        assertEquals("+0 8•• 34", live.personStamp(thread, me, other)?.text())
        assertNull(named.personStamp(thread, me, other))
        val gone = assertNotNull(live.advance(delivery(4), null))
        assertNull(gone.personStamp(thread, me, other))
        assertEquals("+0 7•• 12", notice.text())
    }

    @Test fun equalPeerNamesKeepSeparateHostDestinationsAcrossRenameAndReplay() {
        val other = ContactId("second")
        val mask = "8•• 34"
        val cast = assertNotNull(Naming.start(mapOf(id to identity, other to Identity(NumberId(mask), saved = false))))
        val a = ThreadId("chat-one")
        val b = ThreadId("chat-two")
        val c = ThreadId("chat-three")
        fun delivery(seq: Int, route: ThreadId, host: String, peer: ContactId, name: SysEvent?) =
            RevealedInbox.Step(
                ThreadBirth.Reveal(ThreadBirth.Position(1, seq), route),
                ThreadDef(route, "same", ThreadKind.CHAT, "same", AppId(host), listOf(me, peer)),
                name,
            )
        val prefix = listOf(
            delivery(1, a, "alpha", id, event()),
            delivery(2, b, "beta", id, null),
            delivery(3, c, "alpha", other, event("number" to mask)),
        )
        val before = assertNotNull(RevealedInbox.resume(cast, prefix))
        val notice = assertNotNull(before.directStamp(b, me))
        val rename = ThreadBirth.Reveal(ThreadBirth.Position(1, 4))
        val change = event("name" to "Blue Sky")
        val live = assertNotNull(before.advance(rename, null, change))
        val history = prefix.reversed() + RevealedInbox.Step(rename, null, change)
        val replay = assertNotNull(RevealedInbox.resume(cast, history))
        val renamed = setOf(a, b)
        for ((state, sky) in listOf(before to emptySet(), live to renamed, replay to renamed)) {
            fun routes(query: String, expected: Set<ThreadId>) {
                val hits = state.search(query, me)
                assertEquals(expected.size, hits.size)
                assertEquals(expected, hits.toSet())
            }
            routes("Blue", setOf(a, b, c))
            routes("12", setOf(a, b))
            routes("34", setOf(c))
            routes("Sky", sky)
            assertEquals("Blue", assertNotNull(state.directStamp(c, me)).text())
        }
        assertEquals("Blue", notice.text())
    }
}
