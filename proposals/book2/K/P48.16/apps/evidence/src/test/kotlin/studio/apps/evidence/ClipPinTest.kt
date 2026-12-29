package studio.apps.evidence

import studio.apps.evidence.clip.ClipPin
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ClipPinTest {
    private val id = AssetId("sample")
    private val clip = ClipRef(id, true, false, 100, 24)
    private val stills = intArrayOf(0, 24, 48, 72, 96)

    @Test fun stretchOpensAtFirstFrameWithBothEndsMarked() {
        val source = Stretch(id, 31, 88)
        val pin = assertNotNull(ClipPin.create(clip, source, stills))
        assertEquals(31, pin.opening.forClip(clip.copy(hasSmall = false, hasLarge = true)))
        assertEquals(31..88, pin.marked)
        assertEquals(24, pin.stillFrame)
        assertEquals(129L, pin.hundredths)
        assertEquals(source, pin.selection)
    }

    @Test fun boardCanProjectSixtySnapshotsFromStillsAlone() {
        val fallback = clip.copy(hasSmall = false)
        val tiles = List(60) { assertNotNull(ClipPin.create(fallback, Moment(id, it), stills)) }
        stills.fill(-1)
        assertEquals((0..59).toList(), tiles.map { it.opening.frame })
        assertEquals(24, tiles[30].stillFrame)
        assertEquals(48, tiles[59].stillFrame)
        assertNull(tiles[30].marked)
    }

    @Test fun wholeClipAndFirstMomentRemainDistinct() {
        val full = assertNotNull(ClipPin.create(clip, null, stills))
        val first = assertNotNull(ClipPin.create(clip, Moment(id, 0), stills))
        assertEquals(0, full.opening.frame)
        assertEquals(0L, full.hundredths)
        assertNull(full.selection)
        assertNull(full.marked)
        assertEquals(Moment(id, 0), first.selection)
    }

    @Test fun earlierStillWinsTiesAndTheLastFrameIsSelectable() {
        val tie = ClipPin.create(clip, Moment(id, 36), intArrayOf(48, 24))
        assertEquals(24, tie?.stillFrame)
        val last = assertNotNull(ClipPin.create(clip, Stretch(id, 99, 99), stills))
        assertEquals(96, last.stillFrame)
        assertEquals(99..99, last.marked)
    }

    @Test fun wrongClipInvalidPositionsAndRegionsNeverBecomeWholeClipPins() {
        val other = AssetId("other")
        for (bad in listOf(
            Moment(other, 0), Moment(id, -1), Moment(id, 100), RegionAt(id, 10, RegionId("a")),
            Stretch(other, 0, 2), Stretch(id, 20, 19), Stretch(id, 10, 100), Stretch(id, -1, 30),
        )) assertNull(ClipPin.create(clip, bad, stills))
    }

    @Test fun badStripOrClipFactsYieldNoTile() {
        for (bad in listOf(intArrayOf(), intArrayOf(0, -1), intArrayOf(0, 100))) {
            assertNull(ClipPin.create(clip, null, bad))
        }
        assertNull(ClipPin.create(clip.copy(fps = 0), null, stills))
        assertNull(ClipPin.create(clip.copy(frameCount = 0), null, stills))
    }
}
