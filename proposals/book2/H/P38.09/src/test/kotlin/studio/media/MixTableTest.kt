package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.audio.Bed
import studio.media.audio.BedPlayer
import studio.media.audio.BedTrack
import studio.media.audio.Bus
import studio.media.audio.MixCell
import studio.media.audio.MixContext
import studio.media.audio.MixTable
import studio.media.call.CallAudio
import studio.media.call.CallOccurrence
import studio.media.call.VoicePath
import studio.media.tension.Band
import java.io.File
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

class MixTableTest {
    private val root = File("proposals/book2/H")
    private val intake = root.resolve("P38.02/tools/audio")
    private val targets = intake.resolve("targets.toml").readText()

    private fun peak(kind: String): Double {
        val entry = targets.substringAfter("[$kind]\n", "").substringBefore("\n[")
        val target = entry.lines().single { it.startsWith("peak = ") }.substringAfter("= ").toDouble()
        val tolerance = if (kind == "cue") 0.25 else 0.0
        return 10.0.pow((target + tolerance) / 20)
    }

    private val cells = MixContext.entries.flatMap { context ->
        Band.entries.flatMap { band ->
            listOf(false, true).map { speaking -> MixTable.cell(context, band, speaking) }
        }
    }

    // Two equal-power tracks sum to at most sqrt(2). Round up for Float track levels.
    private val overlap = 1.415

    private fun verify(mix: MixCell, speaking: Boolean, callBed: Boolean): Double {
        val ambient = mix.ambient * (if (callBed) 2.0 else 1.0)
        val beds = overlap * (ambient * peak("bed") + mix.tension * peak("tension"))
        val speech = if (speaking) peak("voice") else 0.0
        if (speaking) {
            assertTrue(20 * log10(speech / beds) >= 12)
            assertTrue(20 * log10(1 / (overlap * (ambient + mix.tension))) >= 12)
        }
        val total = speech + beds + mix.cue * peak("cue")
        assertTrue("$mix peak $total", total <= 1.0)
        return total
    }

    @Test
    fun allContextsAtBothScaleLimitsAndInside() {
        // Intake currently expresses the cue tolerance in code. Force review when that rule changes.
        val cueRule = """if cue and abs(peak - target["peak"]) <= 0.25:"""
        assertTrue(cueRule in intake.resolve("intake.py").readText())
        assertEquals(56, cells.size)
        var worst = 0.0
        for (context in MixContext.entries) for (band in Band.entries) for (speaking in listOf(false, true)) {
            val base = MixTable.cell(context, band, speaking)
            for (scale in listOf(0.5f, 0.75f, 1f)) {
                val mix = MixTable.cell(context, band, speaking, scale)
                assertEquals(base.ambient * scale, mix.ambient, 1e-7f)
                assertEquals(base.tension * scale, mix.tension, 1e-7f)
                assertEquals(base.cue * scale, mix.cue, 1e-7f)
                assertEquals(200, mix.rampMs)
                worst = maxOf(worst, verify(mix, speaking, context == MixContext.CALL))
            }
        }
        println("Worst cell $worst")
    }

    @Test
    fun fullVoiceEvenDuringInterruptedRamps() {
        // Each linear ramp stays between endpoints, even with different start times.
        val upper = MixCell(cells.maxOf { it.ambient }, cells.maxOf { it.tension }, cells.maxOf { it.cue }, 200)
        println("Independent maxima with two beds and speech ${verify(upper, speaking = true, callBed = true)}")
        for (mix in cells) for (cap in listOf(1, 2, 8, 31)) {
            assertTrue(Bus.entries.all { mix.busGain(it, cap) in 0f..1f })
            assertEquals(1f, mix.busGain(Bus.CLIP, cap), 0f)
            assertEquals(mix.ambient, mix.busGain(Bus.AMBIENT, cap), 0f)
            assertEquals(mix.tension, mix.busGain(Bus.TENSION, cap), 0f)
            assertEquals(mix.cue, mix.busGain(Bus.UI, cap) * cap, 1e-7f)
        }
    }

    @Test
    fun crossfadeUsesBothTracksAtMidpoint() {
        val levels = mutableListOf<BedTrack>()
        val player = BedPlayer {
            object : BedTrack {
                override val positionMs = 0L
                override var volume = 0f
                override fun start(bed: Bed, atMs: Long) = Unit
                override fun stop() = Unit
                override fun release() = Unit
            }.also { levels += it }
        }
        player.change(Bed("left", 0, 10_000), 0, 0)
        player.change(Bed("right", 0, 10_000), 200, 0)
        player.tick(100)
        assertTrue(levels.sumOf { it.volume.toDouble() } in 1.414..overlap)
    }

    @Test
    fun connectedCallDucksOnlyForTheLine() {
        val output = mutableListOf<MixCell>()
        val calls = CallAudio(VoicePath()) { output += MixTable.call(it, Band.PEAK) }
        val call = CallOccurrence(incoming = true)
        assertTrue(calls.select(call))
        assertTrue(calls.ring(call))
        assertTrue(calls.connect(call, "room", "line"))
        assertTrue(calls.connect(call, "room", null))
        val rest = MixTable.cell(MixContext.CALL, Band.PEAK, false)
        val line = MixTable.cell(MixContext.CALL, Band.PEAK, true)
        assertEquals(listOf(rest, line, rest), output)
        assertTrue(line.ambient < rest.ambient && line.tension < rest.tension)
    }

    @Test
    fun refusesUnsafeScaleOrUnknownCapacity() {
        for (scale in listOf(0.49999f, 1.00001f, Float.NaN, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) {
                MixTable.cell(MixContext.CHAT, Band.CALM, false, scale)
            }
        }
        for (cap in listOf(-1, 0)) {
            assertThrows(IllegalArgumentException::class.java) { cells.first().busGain(Bus.UI, cap) }
        }
    }

    @Test
    fun listeningSheetMatchesAllCells() {
        fun number(value: Float) = "%.5f".format(Locale.ROOT, value)
        val rows = MixContext.entries.flatMap { context ->
            listOf(false, true).map { speaking ->
                val byBand = Band.entries.map { MixTable.cell(context, it, speaking) }
                val ambient = number(byBand.map { it.ambient }.distinct().single())
                val cue = number(byBand.map { it.cue }.distinct().single())
                val ramp = byBand.map { it.rampMs }.distinct().single()
                val tension = byBand.joinToString(" / ") { number(it.tension) }
                val state = if (speaking) "voice" else "rest"
                "| $context | $state | $ambient | $tension | $cue | $ramp |"
            }
        }
        val sheet = root.resolve("P38.09/docs/book2/mix.md").readLines()
        assertEquals(rows, sheet.filter { "| rest |" in it || "| voice |" in it })
    }
}
