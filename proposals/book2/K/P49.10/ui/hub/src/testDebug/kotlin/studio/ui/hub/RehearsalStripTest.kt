package studio.ui.hub

import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test
import studio.ui.hub.dev.RehearsalStrip
import studio.ui.hub.dev.RehearsalStrip.Frame
import studio.ui.hub.dev.RehearsalStrip.Request

class RehearsalStripTest {
    private data class Pin(val edition: Int)
    private val original = Pin(8)
    private var selected: Pin? = original
    private var view: Frame<Pin>? = Frame(original, 8, "abc", 90L, 2, listOf(7, 0, 3))
    private val lookups = mutableListOf<Int>()
    private val requests = mutableListOf<Request>()
    private val journal = mutableListOf(4, 1, 8)
    private var waitingMs = 120
    private var skippable = true
    private val strip = RehearsalStrip(
        { selected }, { view },
        { pin, instruction ->
            assertSame(selected, pin)
            lookups += instruction
            mapOf(7 to 12, 0 to 37, 3 to 52, 1 to 0)[instruction]
        },
        { pin ->
            assertSame(selected, pin)
            if (skippable) waitingMs = 0
            skippable
        },
        { pin, action ->
            assertSame(selected, pin)
            requests += action
            if (action == Request.Restart) journal.clear()
            action != Request.Language("unsupported")
        },
    )

    private fun open() = checkNotNull(strip.panel(open = true, golden = false))

    @Test fun latestVisibleInstructionOnlyEvenWhenRevealOrderDiffersFromPackOrder() {
        val panel = open()
        assertEquals(8, panel.version)
        assertEquals("abc", panel.contentHash)
        assertEquals(90L, panel.lastReloadMs)
        assertEquals(37, panel.line)
        view = Frame(original, 8, "abc", null, 3, listOf(7, 0, 3))
        val next = open()
        assertEquals(52, next.line)
        assertNull(next.lastReloadMs)
        assertEquals(listOf(0, 3), lookups)
        assertFalse(strip.hurry(panel))
    }

    @Test fun noRevealNoMapOrInvalidCursorNeverFallsBackToAnEarlierOrPendingLine() {
        for (shown in listOf(Int.MIN_VALUE, -1, 0, 3, Int.MAX_VALUE)) {
            view = Frame(original, 1, "a", null, shown, listOf(0, 3))
            assertNull(open().line)
        }
        for (instruction in listOf(null, -1, 1, 99)) {
            view = Frame(original, 1, "a", null, 2, listOf(7, instruction))
            assertNull(open().line)
        }
        assertEquals(listOf(1, 99), lookups)
        view = null
        assertNull(strip.panel(true, false))
    }

    @Test fun closedAndGoldenLayoutsReadNothingAndRetireActions() {
        for ((pulled, golden) in listOf(false to false, true to true, false to true)) {
            val panel = open()
            lookups.clear()
            assertNull(strip.panel(pulled, golden))
            assertTrue(lookups.isEmpty())
            assertFalse(strip.hurry(panel))
            assertFalse(strip.request(panel, Request.Restart))
        }
        assertEquals(120, waitingMs)
        assertTrue(requests.isEmpty())
    }

    @Test fun sameValueReplacementOrLossCannotReuseThePreviousPanel() {
        val panel = open()
        selected = original.copy()
        assertFalse(strip.hurry(panel))
        assertFalse(strip.request(panel, Request.Reload))
        view = Frame(checkNotNull(selected), 8, "abc", 90L, 2, listOf(7, 0, 3))
        val fresh = open()
        selected = null
        assertFalse(strip.request(fresh, Request.Restart))
        assertNull(strip.panel(true, false))
        assertTrue(requests.isEmpty())
    }

    @Test fun replacementDuringEitherReadWithholdsThePanel() {
        for (replaceDuringFrame in listOf(true, false)) {
            selected = original
            val racing = RehearsalStrip({ selected }, {
                assertSame(original, it)
                if (replaceDuringFrame) selected = original.copy()
                view
            }, { _, _ ->
                assertFalse(replaceDuringFrame)
                selected = null
                41
            }, { error("unexpected hurry") }, { _, _ -> error("unexpected request") })
            assertNull(racing.panel(true, false))
        }
    }

    private fun worldHash() = journal.fold(31L) { world, input -> world * 31 + input }

    @Test fun throwingFrameOrLookupObservesReplacementBeforeRestorationAndKeepsTheDisplay() {
        for (atFrame in listOf(true, false)) {
            val failure = IOException()
            var failing = false
            var observations = 0
            var maps = 0
            fun fail(): Nothing {
                selected = original.copy()
                throw failure
            }
            val overlay = RehearsalStrip({
                if (selected !== original) observations++
                selected
            }, {
                if (failing && atFrame) fail()
                if (failing) Frame(original, 9, "next", 99L, 1, listOf(3))
                else Frame(checkNotNull(selected), 8, "abc", 90L, 2, listOf(7, 0, 3))
            }, { _, instruction ->
                maps++
                if (failing) fail()
                if (instruction == 0) 37 else 52
            }, {
                waitingMs = 0
                true
            }, { _, action ->
                if (action == Request.Restart) journal.clear()
                true
            })
            var displayed = checkNotNull(overlay.panel(true, false))
            val before = worldHash()
            failing = true
            val caught = assertThrows(IOException::class.java) {
                displayed = checkNotNull(overlay.panel(true, false))
            }
            selected = original
            assertSame(failure, caught)
            assertEquals(1, observations)
            assertEquals(if (atFrame) 1 else 2, maps)
            assertEquals(37, displayed.line)
            assertEquals("abc", displayed.contentHash)
            assertEquals(90L, displayed.lastReloadMs)
            assertFalse(overlay.hurry(displayed))
            assertFalse(overlay.request(displayed, Request.Restart))
            assertEquals(120, waitingMs)
            assertEquals(before, worldHash())
            failing = false
            selected = original.copy()
            val recovered = checkNotNull(overlay.panel(true, false))
            assertTrue(overlay.hurry(recovered))
            assertEquals(0, waitingMs)
            assertEquals(before, worldHash())
            waitingMs = 120
            selected = original
        }
    }

    @Test fun observationFaultIsNeverRetriedAndDoesNotHideCancellation() = observationFailure(onCommand = false)

    @Test fun lostSelectionAfterCommandNeverRepeatsTheCheckOrHidesTheFirstFailure() =
        observationFailure(onCommand = true)

    private fun observationFailure(onCommand: Boolean) {
        fun verify(first: Throwable?, observation: Throwable, expected: Throwable) {
            var calls = 0
            var checks = 0
            fun respond() {
                calls++
                if (first != null) throw first
            }
            val overlay = RehearsalStrip({
                if (calls > 0) {
                    checks++
                    throw observation
                }
                original
            }, {
                if (!onCommand) respond()
                view
            }, { _, _ -> if (onCommand) 37 else error("unexpected map") }, { error("retired") }, { _, _ ->
                respond()
                true
            })
            val panel = if (onCommand) checkNotNull(overlay.panel(true, false)) else null
            val caught = assertThrows(Throwable::class.java) {
                if (panel == null) overlay.panel(true, false) else overlay.request(panel, Request.Reload)
            }
            assertSame(expected, caught)
            if (first == null || first === observation) assertTrue(caught.suppressed.isEmpty())
            else assertSame(if (expected === first) observation else first, caught.suppressed.single())
            assertSame(panel, overlay.displayed)
            if (panel != null) assertFalse(overlay.hurry(panel))
            assertEquals(1, calls)
            assertEquals(1, checks)
        }
        val io = IOException()
        verify(null, io, io)
        verify(io, io, io)
        verify(io, IOException(), io)
        val cancelled = CancellationException()
        verify(cancelled, IOException(), cancelled)
        val interrupted = CancellationException()
        verify(IOException(), interrupted, interrupted)
    }

    @Test fun failedOrChangedActionSelectionRetiresThePanelEvenAfterRestoration() {
        val before = worldHash()
        for (lostReply in listOf(true, false)) {
            var probing = false
            var checks = 0
            val overlay = RehearsalStrip({
                if (probing) {
                    checks++
                    if (lostReply) throw IOException()
                    original.copy()
                } else original
            }, { view }, { _, _ -> 37 }, { false }, { _, _ ->
                journal.clear()
                true
            })
            val panel = checkNotNull(overlay.panel(true, false))
            probing = true
            if (lostReply) assertThrows(IOException::class.java) { overlay.hurry(panel) }
            else assertFalse(overlay.hurry(panel))
            probing = false
            assertEquals(1, checks)
            assertFalse(overlay.request(panel, Request.Restart))
            assertEquals(before, worldHash())
        }
    }

    @Test fun restartWhoseReplyWasLostCannotClearNewInputsFromTheSamePanel() {
        val lost = IOException()
        var restarts = 0
        val overlay = RehearsalStrip({ original }, { view }, { _, _ -> 37 }, {
            waitingMs = 0
            true
        }, { _, command ->
            assertEquals(Request.Restart, command)
            journal.clear()
            if (++restarts == 1) throw lost
            true
        })
        val panel = checkNotNull(overlay.panel(true, false))
        assertSame(lost, assertThrows(IOException::class.java) { overlay.request(panel, Request.Restart) })
        assertTrue(journal.isEmpty())
        journal += 9
        val retried = overlay.request(panel, Request.Restart)
        assertEquals(listOf(9), journal)
        assertFalse(retried)
        assertFalse(overlay.hurry(panel))
        assertEquals(120, waitingMs)
        assertEquals(1, restarts)
        val fresh = checkNotNull(overlay.panel(true, false))
        assertFalse(overlay.request(panel, Request.Restart))
        assertTrue(overlay.request(fresh, Request.Restart))
        assertEquals(2, restarts)
        assertTrue(journal.isEmpty())
    }

    @Test fun interruptedHurryCannotLeaveRestartEnabledOnTheOldPanel() {
        val cancelled = CancellationException()
        val before = worldHash()
        val overlay = RehearsalStrip({ original }, { view }, { _, _ -> 37 }, {
            waitingMs = 0
            throw cancelled
        }, { _, _ ->
            journal.clear()
            true
        })
        val panel = checkNotNull(overlay.panel(true, false))
        assertSame(cancelled, assertThrows(CancellationException::class.java) { overlay.hurry(panel) })
        assertEquals(0, waitingMs)
        val restarted = overlay.request(panel, Request.Restart)
        assertEquals(before, worldHash())
        assertFalse(restarted)
        assertFalse(overlay.hurry(panel))
    }

    @Test fun completedCommandKeepsItsResultButCannotRearmAfterAChangeDuringTheCall() {
        for (accepted in listOf(true, false)) {
            for (next in listOf(original, original.copy(), null)) {
                var restarts = 0
                val overlay = RehearsalStrip({ selected }, { view }, { _, _ -> 37 }, {
                    selected = next
                    accepted
                }, { _, _ ->
                    restarts++
                    true
                })
                val panel = checkNotNull(overlay.panel(true, false))
                assertEquals(accepted, overlay.hurry(panel))
                assertSame(panel, overlay.displayed)
                selected = original
                assertEquals(next === original, overlay.request(panel, Request.Restart))
                assertEquals(if (next === original) 1 else 0, restarts)
            }
        }
    }

    @Test fun hurryShortensOnlySkippableDirectorTimeAndDoesNotChangeTheWorldHash() {
        val before = worldHash()
        val panel = open()
        skippable = false
        assertFalse(strip.hurry(panel))
        assertEquals(120, waitingMs)
        skippable = true
        assertTrue(strip.hurry(panel))
        assertEquals(0, waitingMs)
        assertTrue(requests.isEmpty())
        assertEquals(before, worldHash())
        assertTrue(strip.request(panel, Request.Restart))
        assertNotEquals(before, worldHash())
        assertEquals(listOf(Request.Restart), requests)
    }

    @Test fun onlyValidControlsReachTheHostAndTheHostMayDecline() {
        val panel = open()
        for (bad in listOf(Request.Jump(0), Request.Language(" "), Request.Tier(""), Request.Window(0, 32))) {
            assertFalse(strip.request(panel, bad))
        }
        val actions = listOf(
            Request.Jump(12), Request.Reload, Request.Restart, Request.Inspect(true), Request.Inspect(false),
            Request.Tier("Lite"), Request.Language("en"), Request.Window(320, 560),
        )
        for (action in actions) assertTrue(strip.request(panel, action))
        assertEquals(actions, requests)
        assertFalse(strip.request(panel, Request.Language("unsupported")))
    }

    @Test fun stripSourceIsConfinedToDebug() {
        val src = File(System.getProperty("hub.src", "src"))
        val declaration = Regex("""\bclass\s+RehearsalStrip\b""")
        val files = src.walkTopDown().filter { it.extension in listOf("kt", "java") }
        val owners = files.filter { declaration.containsMatchIn(it.readText()) }
        assertEquals(
            listOf("debug/kotlin/studio/ui/hub/dev/RehearsalStrip.kt"),
            owners.map { it.relativeTo(src).path }.toList(),
        )
    }
}
