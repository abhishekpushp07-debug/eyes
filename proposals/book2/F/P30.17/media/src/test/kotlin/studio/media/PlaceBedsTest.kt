package studio.media

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.media.audio.AudioEngine
import studio.media.audio.Bed
import studio.media.audio.BedPlayer
import studio.media.audio.BedTrack
import studio.media.audio.Bus
import studio.media.bed.PlaceBeds
import studio.media.bed.PlaceBeds.Mix

/** Run P23's real crossfade and loop logic on a paused-time clock with silent tracks. */
internal class FakeRoomAudio : AudioEngine {
    val changes = mutableListOf<Pair<String?, Int>>()
    val gains = mutableListOf<Float>()
    val levels = mutableListOf<Float>()
    val starts = mutableListOf<String>()
    private var now = 0L
    private var paused = false
    private val tracks = mutableListOf<Track>()
    val allocated get() = tracks.size
    val playing get() = tracks.mapNotNull { it.id }
    val power get() = tracks.sumOf { (it.volume * it.volume).toDouble() }

    private inner class Track : BedTrack {
        var id: String? = null
        private var origin = 0L
        override val positionMs get() = now - origin
        override var volume = 0f

        override fun start(bed: Bed, atMs: Long) {
            check(id == null)
            id = bed.id
            starts.add(bed.id)
            origin = now - atMs
        }

        override fun stop() {
            id = null
        }

        override fun release() {
            check(tracks.remove(this))
        }
    }

    private val player = BedPlayer {
        check(allocated < 2)
        Track().also { tracks.add(it) }
    }

    fun advance(ms: Long) {
        if (!paused) {
            now += ms
            player.tick(now)
        }
    }

    override fun bed(id: String?, fadeMs: Int) {
        check(!paused)
        changes.add(id to fadeMs)
        player.change(id?.let { Bed(it, 0, 10_000) }, fadeMs.toLong(), now)
    }

    override fun setBusGain(bus: Bus, gain: Float) {
        check(!paused && bus == Bus.AMBIENT)
        gains.add(gain)
    }

    override fun tension(level: Float) {
        check(!paused)
        levels.add(level)
    }

    override fun cue(id: String, gain: Float) = error("unexpected cue")

    override fun pauseAll() {
        paused = true
    }

    override fun resumeAll() {
        paused = false
    }

    override fun release() = player.release()
}

class PlaceBedsTest {
    private val audio = FakeRoomAudio()
    private val base = Mix("street", 0.8f, 0.9f)
    private val beds = PlaceBeds(audio, 600, base)

    init {
        audio.bed(base.bed, 0)
        audio.changes.clear()
    }

    @Test fun oneProfileFadeEachWayAndNoRestartAtAnotherSpot() {
        beds.update(base, "hall", false)
        audio.advance(300)
        assertEquals(2, audio.allocated)
        assertEquals(1.0, audio.power, 0.01)
        beds.update(base, "hall", false)
        audio.advance(300)
        assertEquals(listOf("hall"), audio.playing)
        beds.update(base, null, false)
        audio.advance(600)
        assertEquals(listOf("street"), audio.playing)
        assertEquals(listOf<Pair<String?, Int>>("hall" to 600, "street" to 600), audio.changes)
        audio.release()
        assertEquals(0, audio.allocated)
    }

    @Test fun awayAttenuatesOnceAndRestoresCurrentSettingsAndBed() {
        beds.update(base, null, true)
        assertTrue(audio.gains.isEmpty() && audio.levels.isEmpty() && audio.changes.isEmpty())
        beds.update(base, "hall", true)
        beds.update(base, "hall", true)
        assertEquals(listOf(0.4f), audio.gains)
        val peak = (0.75f - 0.15f) / 0.85f
        assertTrue(audio.levels.single() in 0.49f..<(peak * peak))
        val changed = Mix("garden", 0.6f, 0.8f)
        beds.update(changed, "hall", true)
        beds.update(changed, null, false)
        assertEquals(listOf(0.4f, 0.3f, 0.6f), audio.gains)
        assertEquals(0.8f, audio.levels.last())
        assertEquals(listOf("hall", "garden"), audio.changes.map { it.first })
        audio.advance(600)
        audio.advance(600)
        assertEquals(listOf("garden"), audio.playing)
    }

    @Test fun resumeRetargetsTheRunningFadeOnlyToTheLatestRoom() {
        beds.update(base, "hall", false)
        audio.advance(150)
        beds.setPaused(true)
        audio.pauseAll()
        val power = audio.power
        beds.update(base, "unused", true)
        audio.advance(60_000)
        beds.update(base, "garden", false)
        assertEquals(power, audio.power)
        audio.resumeAll()
        beds.setPaused(false)
        beds.setPaused(false)
        assertEquals(listOf("hall", "garden"), audio.changes.map { it.first })
        assertTrue(audio.levels.isEmpty() && audio.gains.isEmpty())
        beds.update(base, "roof", false)
        audio.advance(450)
        assertEquals(setOf("hall", "roof"), audio.playing.toSet())
        audio.advance(600)
        assertEquals(listOf("street", "hall", "roof"), audio.starts)
        assertEquals(listOf("roof"), audio.playing)
        assertEquals(2, audio.allocated)
    }

    @Test fun loopOverlapAndFadeToSilenceShareTwoTracksThenRelease() {
        audio.advance(8_000)
        audio.advance(1_000)
        assertEquals(1.0, audio.power, 0.01)
        assertEquals(listOf("street", "street"), audio.playing)
        beds.update(base, "hall", true)
        audio.advance(1_000)
        audio.advance(600)
        assertEquals(listOf("hall"), audio.playing)
        beds.update(Mix(null, 0f, 0f), null, false)
        audio.advance(600)
        assertTrue(audio.playing.isEmpty())
        audio.advance(30_000)
        assertEquals(0, audio.allocated)
    }
}
