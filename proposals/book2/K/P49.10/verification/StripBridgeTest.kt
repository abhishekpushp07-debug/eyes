package verification

import java.io.File
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test
import studio.app.dev.HotReload
import studio.script.compiler.emit.DevSourceMap
import studio.ui.hub.dev.RehearsalStrip

class StripBridgeTest {
    @Test fun aReplacementMapCannotLabelThePreviousRedraw() = replacement(false)

    @Test fun anEqualReinstallStillRequiresItsOwnRedraw() = replacement(true)

    private fun replacement(identical: Boolean) {
        val first = DevSourceMap.Revision(
            "seasons/s1/e1.txt", "a".repeat(64), "b".repeat(64), 15, emptyList(), 2, 0,
        )
        val next = if (identical) first.copy() else first.copy(generation = "c".repeat(64))
        var live = first
        fun map(line: Int): DevSourceMap {
            val bytes = checkNotNull(DevSourceMap.emit(false, true) {
                DevSourceMap.Trace(live, listOf(line, 12), emptyList())
            })
            return checkNotNull(DevSourceMap.read(bytes) { live })
        }
        fun redraw(owner: DevSourceMap.Revision) =
            RehearsalStrip.Frame(owner, 1, owner.packDigest, 17L, 1, listOf(0))
        var retained = map(7)
        var visible = redraw(first)
        var reads = 0
        var commands = 0
        val strip = RehearsalStrip({ live }, { visible }, { _, index ->
            reads++
            retained.line(index)
        }, { error("unexpected hurry") }, { _, _ ->
            commands++
            true
        })
        val prior = checkNotNull(strip.panel(true, false))
        assertEquals(7, prior.line)
        live = next
        val oldMap = retained
        val line = if (identical) 7 else 11
        retained = map(line)
        val stale = strip.panel(true, false)
        if (stale != null) strip.request(stale, RehearsalStrip.Request.Restart)
        assertNull("stale line=${stale?.line}, reads=$reads, restarts=$commands", stale)
        assertNull(strip.displayed)
        assertFalse(strip.request(prior, RehearsalStrip.Request.Restart))
        assertEquals(0, commands)
        assertEquals(1, reads)
        visible = redraw(next)
        val freshMap = retained
        retained = oldMap
        assertNull(checkNotNull(strip.panel(true, false)).line)
        retained = freshMap
        val fresh = checkNotNull(strip.panel(true, false))
        assertEquals(line, fresh.line)
        assertTrue(strip.request(fresh, RehearsalStrip.Request.Restart))
        assertEquals(1, commands)
    }

    @Test fun lostCommandCannotRestoreAWithdrawnReaderForTheNextRedraw() {
        val old = Any()
        var live: Any? = old
        var withdrawn = false
        var retirements = 0
        fun selected(): Any? {
            if (withdrawn) {
                retirements++
                live = null
            }
            return live
        }
        val edition = HotReload.Edition("sample/s1/e1", "a", "s")
        val row = HotReload.Row("x", 7, "a")
        val frame = HotReload.Frame(4, 714L, listOf(row))
        val initial = HotReload.Active<Int, Int>(edition, emptyList(), frame)
        var loads = 0
        fun reload(pin: Any, hash: String) = HotReload.changed(pin, ::selected, initial) {
            loads++
            HotReload.Pack<Int, Int, String>(edition.copy(contentHash = hash), {
                frame.copy(rows = listOf(row.copy(words = hash)))
            }, { _, _ -> null }, { hash })
        }
        var visible = checkNotNull(reload(old, "b"))
        var accepted = old
        val lost = IOException()
        val strip = RehearsalStrip(::selected, {
            RehearsalStrip.Frame(accepted, 1, visible.active.edition.contentHash, 17L, 1, listOf(0))
        }, { _, _ -> 7 }, { true }, { _, _ ->
            withdrawn = true
            throw lost
        })
        val panel = checkNotNull(strip.panel(true, false))
        assertSame(lost, assertThrows(IOException::class.java) {
            strip.request(panel, RehearsalStrip.Request.Reload)
        })
        withdrawn = false
        assertNull(reload(old, "b"))
        assertEquals(1, loads)
        assertEquals(1, retirements)
        assertSame(panel, strip.displayed)
        assertEquals("b", panel.contentHash)
        assertFalse(strip.hurry(panel))
        val fresh = Any()
        live = fresh
        visible = checkNotNull(reload(fresh, "c"))
        accepted = fresh
        assertEquals("c", visible.active.frame.rows.single().words)
        assertEquals("c", visible.history)
        val current = checkNotNull(strip.panel(true, false))
        assertEquals("c", current.contentHash)
        assertFalse(strip.hurry(panel))
        assertTrue(strip.hurry(current))
        assertEquals(2, loads)
    }

    @Test fun mountedDisplayStaysReadOnlyAcrossALostReplyAndAFailedRefreshUntilClosedOrReplaced() {
        val occurrence = Any()
        var failMap = false
        var commands = 0
        var reads = 0
        val strip = RehearsalStrip({ occurrence }, {
            reads++
            RehearsalStrip.Frame(occurrence, reads, "pack", 17L, 1, listOf(2))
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
            RehearsalStrip.Frame(pin, 2, redraw.active.edition.contentHash, 17L, visible.shown, listOf(2, 1))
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
