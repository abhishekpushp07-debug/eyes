package studio.ui.hub

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import studio.ui.hub.dev.RehearsalStrip
import studio.ui.hub.dev.RehearsalStrip.Frame
import studio.ui.hub.dev.RehearsalStrip.Request

class RehearsalStripTest {
    private data class Pin(val edition: Int)
    private val original = Pin(8)
    private var selected: Pin? = original
    private var view: Frame? = Frame(8, "abc", 90L, 2, listOf(7, 0, 3))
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
        view = Frame(8, "abc", null, 3, listOf(7, 0, 3))
        val next = open()
        assertEquals(52, next.line)
        assertNull(next.lastReloadMs)
        assertEquals(listOf(0, 3), lookups)
        assertFalse(strip.hurry(panel))
    }

    @Test fun noRevealNoMapOrInvalidCursorNeverFallsBackToAnEarlierOrPendingLine() {
        for (shown in listOf(Int.MIN_VALUE, -1, 0, 3, Int.MAX_VALUE)) {
            view = Frame(1, "a", null, shown, listOf(0, 3))
            assertNull(open().line)
        }
        for (instruction in listOf(null, -1, 1, 99)) {
            view = Frame(1, "a", null, 2, listOf(7, instruction))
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

    @Test fun hurryShortensOnlySkippableDirectorTimeAndDoesNotChangeTheWorldHash() {
        fun worldHash() = journal.fold(31L) { world, input -> world * 31 + input }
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
