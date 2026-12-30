package verification

import org.junit.Assert.*
import org.junit.Test
import studio.platform.dev.DevPacks
import studio.platform.dev.DevPacks.Snapshot
import studio.script.cli.WatchDraft
import studio.script.cli.WatchDraft.Event

class WatchCaptureTest {
    @Test fun missingOpeningMarkerCannotReviveTheOldPlan() = switchAtMarker(1, null)
    @Test fun mismatchedOpeningMarkerCannotReviveTheOldPlan() = switchAtMarker(1, "2")
    @Test fun missingFinalMarkerCannotReviveTheOldPlan() = switchAtMarker(2, null)
    @Test fun mismatchedFinalMarkerCannotReviveTheOldPlan() = switchAtMarker(2, "2")
    @Test fun matchingFinalMarkerCannotPublishTheOldPlan() = switchAtMarker(2, "1")

    private fun switchAtMarker(position: Int, response: String?) {
        val files = mapOf("index.json" to byteArrayOf(7), "title.pack" to byteArrayOf(3))
        var grant = WatchDraft.Grant(71)
        var selector = "ally"
        val watch = WatchDraft({ grant })
        fun build(): WatchDraft.Prepare {
            val plan = selector
            val events = ArrayDeque(listOf(Event.SAVE, Event.QUIET, Event.CLOSED))
            watch.run({ events.removeFirst() }, {
                WatchDraft.Built(files, files.keys.toList()) { plan == selector }
            }, {}, { 0L })
            return checkNotNull(watch.prepare())
        }

        var attempt = build()
        val good = checkNotNull(watch.lastGood)
        var pin = Snapshot(good.number, good.ids.associateWith(good::pack))
        var reads = 0
        var markers = 0
        val observer = DevPacks({ pin.takeIf { watch.isCurrent(attempt) } }, { name ->
            reads++
            if (name != "generation") files[name]
            else if (++markers == position) {
                selector = "ALLY"
                response?.encodeToByteArray()
            } else pin.generation.toString().encodeToByteArray()
        }, { _, _ -> true }, { _, _ -> fail() })

        assertNull(observer.changed("generation"))
        assertEquals(position, markers)
        val stoppedAt = reads
        selector = "ally"
        assertNull("Restoring the selector revived a stale handover", observer.changed("generation"))
        assertEquals(stoppedAt, reads)
        assertSame(good, watch.lastGood)
        assertArrayEquals(byteArrayOf(3), good.pack("title.pack"))
        assertSame(attempt, watch.pending)
        assertFalse(watch.isCurrent(attempt))
        grant = WatchDraft.Grant(72, WatchDraft.Prepare(attempt.generation, attempt.epoch))
        assertFalse(watch.voidUndispatched(grant))
        assertSame(attempt, watch.pending)
        grant = WatchDraft.Grant(73, attempt)
        assertTrue(watch.voidUndispatched(grant))
        assertNull(watch.pending)
        assertNull(watch.prepare())
        attempt = build()
        assertEquals(2L, attempt.generation)
        pin = Snapshot(attempt.generation, files)
        assertSame(pin, observer.changed("generation"))
        assertNull(observer.changed("generation"))
    }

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
