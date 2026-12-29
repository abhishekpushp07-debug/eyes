package studio.ui.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.ui.hub.debug.SoundDesk
import studio.ui.hub.debug.SoundDesk.Band
import studio.ui.hub.debug.SoundDesk.Cell
import studio.ui.hub.debug.SoundDesk.Context
import studio.ui.hub.debug.SoundDesk.Kind
import studio.ui.hub.debug.SoundDesk.Layers
import studio.ui.hub.debug.SoundDesk.Request
import studio.ui.hub.debug.SoundDesk.Row

class SoundDeskTest {
    private val room = Layers(bed = "room")
    private val line = room.copy(tension = "pulse", cue = "click", voice = "clip")
    private val episode = listOf(
        Row("l2", Context.CHAT, Band.CALM, Kind.BED, room),
        Row("l10", Context.CALL, Band.ALERT, Kind.CUE, line),
        Row("l10", Context.CALL, Band.ALERT, Kind.VOICE, line),
        Row("l11", Context.SCENE, Band.PEAK, Kind.TENSION, line),
        Row("l12", Context.CHAT, Band.CALM, Kind.CUE, room.copy(cue = "click")),
    )
    private val fixture = Cell(0.01f, 0.02f, 0.03f, 200)
    private val sent = mutableListOf<Request>()
    private val mix = { _: Context, _: Band, _: Boolean -> fixture }

    @Test fun orderedSnapshotPreservesTiesAndRevisits() {
        val input = episode.toMutableList()
        val desk = SoundDesk(input, mix, sent::add)
        input.clear()
        assertEquals(listOf("room", "click", "clip", "pulse", "click"), desk.rows.map { it.id })
        for (index in episode.indices) assertTrue(desk.next())
        assertFalse(desk.next())
        assertEquals(episode, sent.map { it.row })
        assertEquals(episode.map { it.layers }, sent.map { it.audible })
        assertEquals(episode.map { it.band }, sent.map { it.band })
        assertEquals(sent.last(), desk.current)
    }

    @Test fun soloIsolatesEveryKindAndStepRestoresTheNextRowsMix() {
        val desk = SoundDesk(episode, mix, sent::add)
        for (index in 0..3) assertTrue(desk.audition(index, Band.UNEASY, solo = true))
        assertEquals(
            listOf(room, Layers(cue = "click"), Layers(voice = "clip"), Layers(tension = "pulse")),
            sent.map { it.audible },
        )
        assertTrue(sent.all { it.solo && it.band == Band.UNEASY })
        assertTrue(desk.next())
        assertEquals(Request(4, episode[4], Band.CALM, fixture, false), sent.last())
        assertEquals(episode[4].layers, sent.last().audible)
    }

    @Test fun rejectionAndInvalidIndicesNeverSkipAChange() {
        assertFalse(SoundDesk(emptyList(), mix, sent::add).next())
        val desk = SoundDesk(episode, mix) { sent.add(it) && sent.size != 2 }
        assertNull(desk.current)
        assertFalse(desk.audition(-1))
        assertFalse(desk.audition(episode.size))
        assertTrue(desk.next())
        assertFalse(desk.next())
        assertEquals(sent.first(), desk.current)
        assertTrue(desk.next())
        assertEquals(listOf(0, 1, 1), sent.map { it.index })
    }

    @Test fun invalidMapCannotIssueAnEmptySoloOrBlankLayer() {
        assertThrows(IllegalArgumentException::class.java) { episode.first().copy(kind = Kind.CUE) }
        assertThrows(IllegalArgumentException::class.java) { room.copy(tension = " ") }
        assertThrows(IllegalArgumentException::class.java) { episode.first().copy(site = "") }
    }
}
