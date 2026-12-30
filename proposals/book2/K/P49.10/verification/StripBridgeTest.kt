package verification

import java.io.File
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test
import studio.app.dev.HotReload
import studio.script.compiler.emit.DevSourceMap
import studio.ui.hub.dev.RehearsalStrip

class StripBridgeTest {
    @Test fun mountedDisplayStaysReadOnlyAcrossALostReplyAndAFailedRefreshUntilClosedOrReplaced() {
        val occurrence = Any()
        var failMap = false
        var commands = 0
        var reads = 0
        val strip = RehearsalStrip({ occurrence }, {
            reads++
            RehearsalStrip.Frame(reads, "pack", 17L, 1, listOf(2))
        }, { _, _ ->
            if (failMap) throw IOException()
            7
        }, { true }, { _, _ ->
            if (++commands == 1) throw IOException()
            true
        })
        assertNull(strip.displayed)
        val last = checkNotNull(strip.panel(true, false))
        val restart = RehearsalStrip.Request.Restart
        assertThrows(IOException::class.java) { strip.request(last, restart) }
        assertSame(last, strip.displayed)
        assertFalse(strip.request(last, restart))
        failMap = true
        assertThrows(IOException::class.java) { strip.panel(true, false) }
        assertSame(last, strip.displayed)
        assertEquals(1, last.version)
        assertEquals(7, last.line)
        assertFalse(strip.hurry(last))
        assertFalse(strip.request(last, restart))
        assertEquals(1, commands)
        assertNull(strip.panel(true, true))
        assertNull(strip.displayed)
        assertEquals(2, reads)
        failMap = false
        val fresh = checkNotNull(strip.panel(true, false))
        assertSame(fresh, strip.displayed)
        assertEquals(3, fresh.version)
        assertFalse(strip.request(last, restart))
        assertTrue(strip.request(fresh, restart))
        assertEquals(2, commands)
        assertNull(strip.panel(false, false))
        assertNull(strip.displayed)
        assertFalse(strip.hurry(fresh))
        assertEquals(3, reads)
    }

    @Test fun reloadUsesThePinnedMapAndOnlyTheRetainedCursor() {
        val pin = Any()
        val old = HotReload.Edition("sample/s1/e1", "old", "structure")
        val next = old.copy(contentHash = "new")
        val rows = listOf(HotReload.Row("x", 7, ""), HotReload.Row("y", 15, ""))
        val frame = HotReload.Frame(4, 714L, rows, 1)
        val previous = HotReload.Active<Int, Int>(old, emptyList(), frame)
        val pack = HotReload.Pack<Int, Int, Unit>(next, { frame.copy(shown = 2) }, { _, _ -> null }, {})
        val redraw = checkNotNull(HotReload.changed(pin, { pin }, previous) { pack })
        val visible = redraw.active.frame
        val revision = DevSourceMap.Revision(
            "seasons/s1/e1.txt", "a".repeat(64), "b".repeat(64), 15, emptyList(), 3, 0,
        )
        val bytes = checkNotNull(DevSourceMap.emit(false, true) {
            DevSourceMap.Trace(revision, listOf(4, 15, 7), emptyList())
        })
        var expected = revision
        val strip = RehearsalStrip({ pin }, {
            RehearsalStrip.Frame(2, redraw.active.edition.contentHash, 17L, visible.shown, listOf(2, 1))
        }, { current, index ->
            assertSame(pin, current)
            DevSourceMap.read(bytes, expected)?.line(index)
        }, { false }, { _, _ -> false })
        val panel = checkNotNull(strip.panel(true, false))
        assertEquals(7, panel.line)
        assertEquals("new", panel.contentHash)
        expected = revision.copy(generation = "c".repeat(64))
        assertNull(checkNotNull(strip.panel(true, false)).line)
    }

    @Test fun syntheticReleaseClassesExcludeTheStripWithAnIndependentDebugControl() {
        fun classes(variant: String): List<String> {
            val root = File(System.getProperty("variants"), variant)
            assertTrue(root.resolve("fixture/Host.class").isFile)
            return root.walk().filter { it.extension == "class" }.map { it.relativeTo(root).path }.toList()
        }
        val prefix = "studio/ui/hub/dev/RehearsalStrip"
        assertTrue("$prefix.class" in classes("debug"))
        assertFalse(classes("release").any { it.startsWith(prefix) })
    }
}
