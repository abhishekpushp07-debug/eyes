package studio.ui.phone

import kotlin.test.*
import studio.engine.session.CallFact.Missed
import studio.engine.session.CallSelector
import studio.ui.phone.notify.MissedCalls
import studio.ui.phone.shell.CallLayer

internal class MissedCallsTest {
    private val selected = CallSelector()
    private val seen = mutableSetOf<String>()
    private val a = Missed("a", "x", 1)
    private val b = Missed("b", "y", 2, 3)
    private var opens = 0
    private fun build(label: (String) -> String? = { it }, open: () -> Unit = { opens++ }) =
        MissedCalls(selected, seen, { (it.storyMs / 100).toInt() }, label,
            { if (it.id == "b") "3 missed voice calls" else "Missed" }, { "stack $it" }, open)
    private val notices = build()

    @Test fun routeToLogAndOnlyClearOnVisibility() {
        selected.accept(a)
        selected.accept(b)
        val before = selected.callLog().entries
        val frame = assertNotNull(notices.update(selected, true, "b"))
        assertNull(frame.banner)
        assertEquals(2, frame.badgeCount)
        val row = frame.lockRows.first()
        assertEquals("y", row.contactLabel)
        assertEquals("3 missed voice calls", row.text)
        repeat(2) { row.onTap() }
        assertEquals(1, opens)
        assertEquals(2, notices.update(selected, false)?.badgeCount)
        seen.addAll(listOf("a", "b"))
        assertEquals(0, notices.update(selected, true)?.badgeCount)
        assertEquals(before, selected.callLog().entries)
    }

    @Test fun silentBannerOnceAboveAppAndNeverOnUnlockOrRestore() {
        selected.accept(a)
        notices.update(selected, true, "a")
        assertNull(notices.update(selected, false, "a")?.banner)
        selected.accept(b)
        val banner = assertNotNull(notices.update(selected, false, "b")?.banner)
        assertTrue(banner.silent)
        val layer = CallLayer().update(selected, null, CallLayer.Underlay(CallLayer.Base.APP, "app"), banner = true)
        layer.draw({}, { fail() }, { fail() }, banner.onTap, { fail() })
        assertEquals(1, opens)
        assertNull(notices.update(selected, false, "b")?.banner)
        assertNull(build().update(selected, false)?.banner)
    }

    @Test fun namesakesStaySeparateAndStacksHandleLargeCounts() {
        selected.accept(a.copy(count = Int.MAX_VALUE))
        selected.accept(b)
        selected.accept(a.copy(id = "c", time = 3))
        val frame = assertNotNull(build({ "alias" }).update(selected, true))
        assertEquals(3, frame.badgeCount)
        assertEquals(listOf(2147483648L, 3L), frame.lockRows.map { it.count })
        assertEquals("stack 2147483648", frame.lockRows.first().text)
    }

    @Test fun replacedViewsAndUncertainNavigationCannotRepeatATap() {
        selected.accept(a)
        val host = build {
            opens++
            error("no receipt")
        }
        val copies = List(2) { CallSelector().apply { accept(a) } }
        val rows = copies.map { assertNotNull(host.update(it, true)).lockRows.single() }
        rows.first().onTap()
        assertFailsWith<IllegalStateException> { rows.last().onTap() }
        rows.last().onTap()
        val replacement = assertNotNull(host.update(selected, true)).lockRows.single()
        host.withdraw()
        replacement.onTap()
        assertEquals(1, opens)
    }

    @Test fun staleSelectionOrAcknowledgementInvalidatesTapsAndProjection() {
        selected.accept(a)
        val copy = CallSelector().apply { accept(a) }
        val stale = assertNotNull(notices.update(copy, true)).lockRows.single()
        selected.accept(b)
        stale.onTap()
        assertNull(notices.update(copy, true))
        val row = assertNotNull(notices.update(selected, true)).lockRows.first()
        seen.add("b")
        row.onTap()
        assertEquals(0, opens)
        assertNull(build({ null }).update(selected, true))
        val reentrant = build({
            seen.add("a")
            it
        })
        assertNull(reentrant.update(selected, true))
    }
}
