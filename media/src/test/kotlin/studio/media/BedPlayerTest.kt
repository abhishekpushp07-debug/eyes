package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.audio.Bed
import studio.media.audio.BedPlayer
import studio.media.audio.BedTrack
import studio.media.audio.SILENT
import studio.media.audio.UNITY

internal class BedPlayerTest {
    private val tracks = mutableListOf<Track>()
    private val player = BedPlayer { Track().also { tracks.add(it) } }
    private val bed = Bed("a", START, END)

    @Test
    fun loopOverlapHasConstantPowerAndSeeksToLoopStart() {
        player.change(bed, ZERO, ZERO)
        tracks.single().positionMs = END - OVERLAP
        player.tick(ZERO)
        assertEquals(START, tracks.last().positionMs)
        for (time in ZERO..OVERLAP step STEP) {
            player.tick(time)
            assertEquals(UNITY, tracks.map { it.volume * it.volume }.sum(), EPSILON)
        }
        assertEquals(UNITY, tracks.last().volume)
        assertEquals(SILENT, tracks.first().volume)
    }

    @Test
    fun requestedBedTakesOverAtTheEndOfItsOwnFade() {
        val next = bed.copy(id = "b")
        player.change(bed, ZERO, ZERO)
        player.change(next, CHANGE_MS, ZERO)
        assertEquals(listOf(bed, next), tracks.map { it.source })
        val (outgoing, incoming) = tracks
        assertEquals(UNITY, outgoing.volume)
        assertEquals(SILENT, incoming.volume)
        player.tick(CHANGE_MS / TWO)
        for (track in tracks) {
            assertFalse(track.stopped)
            assertEquals(HALF_POWER, track.volume * track.volume, EPSILON)
        }
        player.tick(CHANGE_MS.dec())
        assertFalse(outgoing.stopped)
        player.tick(CHANGE_MS)
        assertTrue(outgoing.stopped && outgoing.volume == SILENT)
        assertTrue(!incoming.stopped && incoming.volume == UNITY)
    }

    @Test
    fun changeCutAndReleaseUseTheTwoPlayers() {
        player.change(bed, ZERO, ZERO)
        player.change(bed.copy(id = "b"), OVERLAP, ZERO)
        player.tick(HALFWAY)
        assertEquals(tracks.first().volume, tracks.last().volume, EPSILON)
        player.change(null, ZERO, HALFWAY)
        assertTrue(tracks.all { it.volume == SILENT && it.stopped })
        player.tick(HALFWAY + RELEASE.dec())
        assertTrue(tracks.none { it.released })
        player.tick(HALFWAY + RELEASE)
        assertTrue(tracks.all { it.released })
    }

    private class Track : BedTrack {
        override var volume = SILENT
        override var positionMs = ZERO
        var source: Bed? = null
        var released = false
        var stopped = false

        override fun start(
            bed: Bed,
            atMs: Long,
        ) {
            source = bed
            positionMs = atMs
            stopped = false
        }

        override fun stop() {
            stopped = true
        }

        override fun release() {
            released = true
        }
    }

    private companion object {
        const val ZERO = 0L
        const val START = 500L
        const val END = 10_000L
        const val OVERLAP = 2000L
        const val HALFWAY = 1000L
        const val CHANGE_MS = 1500L
        const val TWO = 2
        const val HALF_POWER = 0.5f
        const val RELEASE = 30_000L
        const val STEP = 50L
        const val EPSILON = 0.01f
    }
}
