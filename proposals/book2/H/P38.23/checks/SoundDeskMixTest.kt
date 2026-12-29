package studio.ui.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.audio.MixContext
import studio.media.audio.MixTable
import studio.media.tension.Band as MediaBand
import studio.ui.hub.debug.SoundDesk
import studio.ui.hub.debug.SoundDesk.Band
import studio.ui.hub.debug.SoundDesk.Cell
import studio.ui.hub.debug.SoundDesk.Context
import studio.ui.hub.debug.SoundDesk.Kind
import studio.ui.hub.debug.SoundDesk.Layers
import studio.ui.hub.debug.SoundDesk.Row

// Joint JVM fixture only. The table and its return type are internal to media.
class SoundDeskMixTest {
    @Test fun everyCellFollowsTheChosenBandAndConcurrentVoice() {
        val sent = mutableListOf<SoundDesk.Request>()
        val rows = Context.entries.flatMap { context ->
            listOf(null, "clip").map { voice ->
                Row("l2", context, Band.CALM, Kind.CUE, Layers(bed = "room", cue = "click", voice = voice))
            }
        }
        val desk = SoundDesk(rows, { context, band, speaking ->
            val cell = MixTable.cell(MixContext.valueOf(context.name), MediaBand.valueOf(band.name), speaking)
            Cell(cell.ambient, cell.tension, cell.cue, cell.rampMs)
        }, sent::add)
        for ((index, row) in rows.withIndex()) {
            for (band in MediaBand.entries) {
                val expected = MixTable.cell(MixContext.valueOf(row.context.name), band, index % 2 == 1)
                assertTrue(desk.audition(index, Band.valueOf(band.name)))
                val cell = Cell(expected.ambient, expected.tension, expected.cue, expected.rampMs)
                assertEquals(cell, desk.current?.cell)
                assertEquals(cell, sent.last().cell)
                assertEquals(row.layers, sent.last().audible)
            }
        }
        assertEquals(56, sent.size)
    }
}
