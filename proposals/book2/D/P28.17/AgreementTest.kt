package studio.ui.phone

import kotlin.test.*
import studio.apps.calls.log.CallLogScreen
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.ui.phone.notify.MissedCalls

internal class AgreementTest {
    @Test fun backdatedMissReopensTheLogRunAndOnlyItsUnseenRowsReachTheLock() {
        val history = CallSelector()
        val seen = mutableSetOf<String>()
        val log = CallLogScreen(history, CallLogScreen.App("app", "icon"),
            { (it.storyMs / 100).toInt() }, { it }) { _, n -> n.toString() }
        val phone = MissedCalls(history, seen, { (it.storyMs / 100).toInt() }, { it },
            { it.id }, { it.toString() }, { fail() })
        val first = Missed("one", "a", 10, 3)
        history.accept(first)
        val visit = assertNotNull(log.authorize("first"))
        val initial = assertNotNull(log.attach(visit, history))
        assertEquals(initial.badge, phone.update(history, true)?.badgeCount)
        initial.visible()
        assertEquals(0, initial.badge)
        seen.add(first.id)
        log.withdraw(visit)
        history.accept(first.copy(id = "backdated", time = 8, count = 1))
        history.accept(first.copy(id = "adjacent", time = 9, count = 1))
        history.accept(LengthOnly("break", "a", 7, 9))
        history.accept(first.copy(id = "early", time = 6))
        history.accept(first.copy(id = "tomorrow", time = 110))
        val current = assertNotNull(log.attach(log.authorize("second"), history))
        val frame = assertNotNull(phone.update(history, true))
        assertEquals(3, current.badge)
        assertEquals(current.badge, frame.badgeCount)
        assertEquals(8L, current.unseenMissedCalls)
        assertEquals(current.unseenMissedCalls, frame.lockRows.single().count)
    }
}
