package verification

import org.junit.Assert.*
import org.junit.Test
import studio.platform.dev.DevPacks
import studio.platform.dev.DevPacks.Snapshot
import studio.script.cli.WatchDraft
import studio.script.cli.WatchDraft.Event

class WatchCaptureTest {
    @Test fun identicalInstallationIsFreshButTheMarkerStillAnnouncesOnlyOnce() {
        val files = mapOf("index.json" to byteArrayOf(1), "title.pack" to byteArrayOf(2))
        val owner = DevPacks.Installation()
        val observer = DevPacks(owner::current, { name ->
            if (name == "generation") "1".encodeToByteArray() else files[name]
        }, { _, _ -> true }, { _, _ -> fail() })
        owner.install(1, files)
        val original = checkNotNull(observer.changed("generation"))
        owner.evict()
        assertNull(owner.current)
        owner.install(1, files)
        val next = checkNotNull(owner.current)
        assertNotSame(original, next)
        assertArrayEquals(original.file("title.pack"), next.file("title.pack"))
        assertNull(observer.changed("generation"))
        owner.install(1, files)
        assertNotSame(next, owner.current)
        assertNull(observer.changed("generation"))
    }

    @Test fun selectionPrecedesFolderReadsAndAnEditRetiresIt() {
        val files = mapOf("index.json" to byteArrayOf(1), "title.pack" to byteArrayOf(2))
        val watch = WatchDraft({ WatchDraft.Grant(11) })
        val events = ArrayDeque(listOf(Event.SAVE, Event.QUIET, Event.CLOSED))
        watch.run({ events.removeFirst() }, { WatchDraft.Built(files, files.keys.toList()) }, {}, { 0L })
        val attempt = checkNotNull(watch.prepare())
        val good = checkNotNull(watch.lastGood)
        val pin = Snapshot(good.number, good.ids.associateWith(good::pack))
        var selected = false
        var reads = 0
        val observer = DevPacks({
            selected = true
            pin.takeIf { watch.isCurrent(attempt) }
        }, { name ->
            assertTrue(selected)
            reads++
            if (name == "title.pack") watch.saved()
            if (name == "generation") "1".encodeToByteArray() else files[name]
        }, { _, _ -> true }, { _, _ -> fail() })
        assertNull(observer.changed("generation"))
        val count = reads
        assertTrue(count > 0)
        assertNull(observer.changed("generation"))
        assertEquals(count, reads)
        assertSame(attempt, watch.pending)
    }
}
