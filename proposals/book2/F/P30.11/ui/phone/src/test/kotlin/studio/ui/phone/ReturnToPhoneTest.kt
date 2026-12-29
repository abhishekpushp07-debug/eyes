package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.PlaceDef
import studio.ui.phone.notify.Arrival
import studio.ui.phone.scene.AwayScene
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.ReturnToPhone
import studio.ui.phone.scene.ReturnToPhone.Timed
import studio.ui.phone.scene.SceneTransitions

internal class ReturnToPhoneTest {
    private val prior = ThreadId("prior")
    private val shell = AwayScene()
    private val opened = mutableListOf<ThreadId>()
    private val phone = ReturnToPhone<ThreadId>(shell, opened::add)
    private val items = listOf(
        Timed(Arrival(8, ThreadId("a"), "A", "1"), StoryInstant(63)),
        Timed(Arrival(3, ThreadId("b"), "B", "2"), StoryInstant(61)),
        Timed(Arrival(9, ThreadId("a"), "A", "3"), StoryInstant(62)),
    )

    private fun enter(id: Long) {
        val visit = SceneTransitions(PlaceSceneLayer(PlaceBackdrop(PlaceDef(PlaceId("hall"), "Hall"))))
        assertEquals(AwayScene.Haptic.SET_DOWN, shell.enter(id, visit, "mark"))
    }

    @Test fun oneLockStackRetainsTimesAndOrderAcrossRepeatedThreadsAndOpensTheTappedItem() {
        enter(7)
        assertTrue(shell.reveal(7, 0, AwayScene.Beat.narration("a")))
        val rows = items.toMutableList()
        assertNull(phone.present(6, false, prior, rows, true))
        val receipt = assertNotNull(phone.present(7, false, prior, rows, true))
        assertEquals(7L, receipt.departure)
        assertEquals(AwayScene.Haptic.PICK_UP, receipt.haptic)
        assertEquals(listOf("a"), receipt.searchNarration)
        rows.clear()
        assertNull(phone.present(7, false, prior, items, true))
        val lock = assertNotNull(phone.stack)
        assertEquals(items, lock.rows)
        assertEquals(listOf("01:03", "01:01", "01:02"), lock.rows.map { it.time })
        assertEquals(items.map { it.notice }, lock.rows.map { it.row.newest })
        assertTrue(lock.rows.all { it.row.count == 1 })
        assertFalse(shell.frame.phoneVisible)
        assertTrue(opened.isEmpty())
        var requests = 0
        phone.wakeAndCue(lock) {
            requests++
            phone.wakeAndCue(lock) { error("reentrant") }
        }
        phone.wakeAndCue(lock) { requests++ }
        assertEquals(1, requests)
        assertFalse(phone.choose(lock, -1))
        assertFalse(phone.choose(lock, 3))
        assertSame(lock, phone.stack)
        assertTrue(phone.choose(lock, 1))
        assertFalse(phone.choose(lock, 0))
        assertEquals(listOf(ThreadId("b")), opened)
        assertTrue(shell.frame.phoneVisible)
        assertNull(phone.stack)
    }

    @Test fun silenceRestoresThePreviousRouteAndNeverStagesAStack() {
        enter(8)
        assertNotNull(phone.present(8, false, prior, emptyList(), false))
        assertNull(phone.stack)
        assertEquals(listOf(prior), opened)
        assertTrue(shell.frame.phoneVisible)
        assertNull(phone.present(8, false, prior, items, true))
        assertNull(phone.stack)
    }

    @Test fun retiredSelectedAndRestoredStacksNeverRepeatARequest() {
        enter(9)
        phone.present(9, false, prior, items, true)
        val stale = assertNotNull(phone.stack)
        assertTrue(phone.choose(stale, 0))
        phone.wakeAndCue(stale) { error("after selection") }
        enter(10)
        phone.present(10, false, prior, items, true)
        val next = assertNotNull(phone.stack)
        assertFalse(phone.choose(stale, 2))
        phone.wakeAndCue(stale) { error("stale") }
        assertFailsWith<IllegalStateException> { phone.wakeAndCue(next) { error("interrupted") } }
        phone.wakeAndCue(next) { error("replayed") }
        assertTrue(phone.choose(next, 1))
        enter(11)
        phone.present(11, false, prior, items, false)
        val restored = assertNotNull(phone.stack)
        phone.wakeAndCue(restored) { error("restored") }
        assertTrue(phone.choose(restored, 2))
    }
}
