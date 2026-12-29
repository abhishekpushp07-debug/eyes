package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.log.CallLogScreen
import studio.apps.calls.log.CallLogScreen.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector

internal class CallLogScreenTest {
    private val app = App("label", "icon")
    private val selected = CallSelector()
    private val a = Missed("a", "x", 1)
    private val b = Missed("b", "y", 2, 3)
    private fun screen(identity: App? = app, label: (String) -> String? = { "alias" }) =
        CallLogScreen(selected, identity, { (it.storyMs / 100).toInt() }, label) { kind, count -> "$kind-$count" }
    private val log = screen()
    private fun open(id: String = "visit") = assertNotNull(log.attach(log.authorize(id), selected))

    @Test fun pluralMissStaysOneRowAndOnlyVisibilityClearsBothGroups() {
        selected.accept(a)
        selected.accept(b)
        val before = selected.callLog().entries
        val frame = open()
        assertEquals(app, frame.identity)
        val rows = frame.days.single().rows
        assertEquals(listOf(3L, 1L), rows.map { it.count })
        assertEquals("Missed-3", rows.first().description)
        assertTrue(rows.all { it.role == Role.Alert && it.glyph == Glyph.Missed })
        assertEquals(2, frame.badge)
        assertEquals(4L, frame.unseenMissedCalls)
        repeat(2) { frame.visible() }
        assertEquals(0L, frame.unseenMissedCalls)
        assertEquals(0, frame.badge)
        assertEquals(before, selected.callLog().entries)
    }

    @Test fun newestDayThenStoryTimeThenReverseRevealWithRunsBrokenByContactKindAndDay() {
        selected.accept(a)
        selected.accept(b.copy(time = 1))
        selected.accept(a.copy(id = "later"))
        selected.accept(a.copy(id = "last", count = Int.MAX_VALUE))
        selected.accept(Open("stage", "x", 9, Kind.Incoming, staged = true))
        selected.accept(Resolve("stage", Kind.Declined))
        selected.accept(LengthOnly("duration", "x", 108, 42))
        selected.accept(a.copy(id = "next", time = 107))
        val frame = open()
        assertEquals(listOf(1, 0), frame.days.map { it.day })
        val rows = frame.days.flatMap { it.rows }
        assertEquals(listOf("duration", "next", "stage", "last", "b", "a"), rows.map { it.latest.entry.id })
        assertEquals(2147483648L, rows[3].count)
        assertEquals(42, rows.first().latest.entry.durationSec)
        assertEquals(Role.Normal, rows[2].role)
        assertTrue(rows[2].latest.entry.staged)
        assertEquals(4, frame.badge)
        assertNull(frame.openContact("later"))
        val page = assertNotNull(frame.openContact("last"))
        assertEquals(listOf("duration", "next", "stage", "last", "later", "a"), page.calls.map { it.entry.id })
        frame.visible()
        assertEquals(4, frame.badge)
        val actions = mutableListOf<String>()
        page.openConversation { actions.add("chat/$it") }
        page.call { actions.add("call/$it") }
        assertEquals(listOf("chat/x"), actions)
    }

    @Test fun twoRestoredViewsCannotRepeatAnUncertainRequestOrReplaceTheIssuer() {
        selected.accept(a)
        val copies = List(2) { CallSelector().apply { accept(a) } }
        val grant = assertNotNull(log.authorize("visit"))
        assertNull(log.attach(null, copies[0]))
        assertNull(log.attach(Visit(grant.entries), copies[0]))
        val stale = assertNotNull(log.attach(grant, copies[0])?.openContact("a"))
        val current = assertNotNull(log.attach(grant, copies[1])?.openContact("a"))
        stale.call { fail() }
        var requests = 0
        assertFailsWith<IllegalStateException> {
            current.call {
                assertEquals("x", it)
                requests++
                current.call { fail() }
                error("receipt lost")
            }
        }
        for (copy in copies) assertNull(log.attach(grant, copy))
        assertNull(log.authorize("visit"))
        current.call { fail() }
        assertEquals(1, requests)
    }

    @Test fun replacedOrChangedSelectionCannotAcknowledgeOrNavigate() {
        selected.accept(a)
        val grant = assertNotNull(log.authorize("first"))
        val stale = assertNotNull(log.attach(grant, selected))
        val frame = assertNotNull(log.attach(grant, selected))
        stale.visible()
        assertNull(stale.openContact("a"))
        val page = assertNotNull(frame.openContact("a"))
        selected.accept(b)
        page.openConversation { fail() }
        assertNull(log.attach(grant, selected))
        log.withdraw(grant)
        assertEquals(2, open().badge)
    }

    @Test fun growthAndBackdatedArrivalInSeenRunReopenOneGroup() {
        selected.accept(b)
        for ((i, time) in listOf(3L, 1L).withIndex()) {
            val grant = assertNotNull(log.authorize("visit-$i"))
            val frame = assertNotNull(log.attach(grant, selected))
            assertEquals(1, frame.badge)
            frame.visible()
            assertEquals(0, assertNotNull(log.attach(grant, selected)).badge)
            selected.accept(b.copy(id = "extra-$i", time = time))
            log.withdraw(grant)
        }
        val frame = open()
        assertEquals(1, frame.badge)
        assertEquals(9L, frame.days.single().rows.single().count)
    }

    @Test fun aNewRevealDuringProjectionCannotPublishAStaleScreen() {
        selected.accept(a)
        val host = screen {
            selected.accept(b)
            "alias"
        }
        val grant = assertNotNull(host.authorize("visit"))
        assertNull(host.attach(grant, selected))
        host.withdraw(grant)
        assertEquals(2, assertNotNull(host.attach(host.authorize("next"), selected)).badge)
    }

    @Test fun visibilityWhileProducingLabelsCannotResurrectAcknowledgedGroups() {
        selected.accept(a)
        var previous: CallLogScreen.Frame? = null
        val host = CallLogScreen(selected, app, { 1 }, { "alias" }) { _, _ ->
            previous?.visible()
            "label"
        }
        val grant = assertNotNull(host.authorize("visit"))
        previous = assertNotNull(host.attach(grant, selected))
        assertEquals(1, previous.badge)
        assertNull(host.attach(grant, selected))
        assertEquals(0, assertNotNull(host.attach(grant, selected)).badge)
    }

    @Test fun hiddenAppMissingContactOrChangedCopyCannotPresentHistory() {
        assertNull(screen(null).authorize("hidden"))
        assertEquals(emptyList(), open().days)
        selected.accept(a)
        val missing = screen { null }
        assertNull(missing.attach(missing.authorize("missing"), selected))
        val fresh = screen()
        val grant = assertNotNull(fresh.authorize("visit"))
        val wrong = CallSelector().apply { accept(a.copy(contact = "y")) }
        assertNull(fresh.attach(grant, wrong))
        fresh.withdraw(grant)
        assertNull(fresh.attach(grant, selected))
    }
}
