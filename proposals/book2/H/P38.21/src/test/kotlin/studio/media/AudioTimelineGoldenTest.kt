package studio.media

import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.kernel.AssetId
import studio.media.audio.Bus
import studio.media.audio.LineClips
import studio.media.audio.MixCell
import studio.media.audio.MixContext
import studio.media.audio.MixTable
import studio.media.audio.SpokenLinePlayer
import studio.media.audio.SpokenResult
import studio.media.call.VoiceOwner
import studio.media.call.VoicePath
import studio.script.model.ir.SpokenMarks
import studio.media.tension.Band

private const val FRAME_MS = 1000L / 60

private fun compareTimeline(file: String, expected: List<String>, actual: List<String>) {
    for (i in 0 until maxOf(expected.size, actual.size)) {
        val before = expected.getOrNull(i)
        val after = actual.getOrNull(i)
        val a = before?.substringBefore(' ')?.toLongOrNull()
        val b = after?.substringBefore(' ')?.toLongOrNull()
        if (a == null || b == null || a < 0 || b < 0 || abs(a - b) > FRAME_MS ||
            before.substringAfter(' ') != after.substringAfter(' ')
        ) {
            throw AssertionError("$file:${i + 1}\n- ${before ?: "<end>"}\n+ ${after ?: "<end>"}")
        }
    }
}

private class Timeline(private val durationMs: Int) : LineClips {
    private lateinit var take: String
    val rows = mutableListOf<String>()
    var time = 0L
    override var positionMs = 0L

    fun request(bus: Bus, id: String, gain: Float, rampMs: Int) {
        rows += "$time $bus $id $gain $rampMs"
    }

    override fun open(asset: AssetId): Int {
        take = asset.value
        return durationMs
    }

    override fun play(fromMs: Int, untilMs: Int, fadeMs: Int, drained: (Boolean) -> Unit): Boolean {
        request(Bus.CLIP, take, 1f, 0)
        time += untilMs - fromMs - fadeMs
        request(Bus.CLIP, take, 0f, fadeMs)
        time += fadeMs
        positionMs = untilMs.toLong()
        drained(true)
        return true
    }

    override fun cut(fadeMs: Int): Unit = throw AssertionError("Unexpected cut at $time ms")
}

class AudioTimelineGoldenTest {
    private val fixtures = File("proposals/book2/H/P38.21/src/test/resources/timeline")

    private fun route(day: Int, change: (MixCell) -> MixCell = { it }): List<String> = runBlocking {
        val note = day == 1
        val context = if (note) MixContext.VOICE_NOTE else MixContext.RECORDER
        val band = if (note) Band.UNEASY else Band.PEAK
        val owner = if (note) VoiceOwner.Kind.NOTE else VoiceOwner.Kind.RECORDING
        val marks = SpokenMarks(AssetId("take$day"), if (note) listOf(20, 590) else listOf(25, 400))
        val audio = Timeline(if (note) 1260 else 900)
        val player = SpokenLinePlayer(audio, VoicePath())
        fun layers(mix: MixCell) {
            audio.request(Bus.AMBIENT, "bed$day", mix.ambient, mix.rampMs)
            audio.request(Bus.TENSION, "layer$day", mix.tension, mix.rampMs)
        }
        val rest = change(MixTable.cell(context, band, false))
        layers(rest)
        audio.time = 240
        audio.request(Bus.UI, "cue$day", rest.busGain(Bus.UI, maxCueStreams = 2), rest.rampMs)
        audio.time = if (note) 500 else 900
        layers(MixTable.cell(context, band, true))
        for (i in marks.startsMs.indices) {
            assertEquals(SpokenResult.Played, player.speak(marks, i, VoiceOwner(owner)))
        }
        layers(rest)
        audio.rows
    }

    private fun checkDay(day: Int) {
        val file = fixtures.resolve("synthetic-day$day.txt")
        compareTimeline(file.name, file.readLines(), route(day))
    }

    @Test fun noteRoute() = checkDay(1)
    @Test fun recorderRoute() = checkDay(2)

    @Test fun changingOneMixGainReportsOnlyTheFirstDifference() {
        val before = route(1)
        val after = route(1) { it.copy(ambient = Math.nextUp(it.ambient)) }
        val failure = assertThrows(AssertionError::class.java) { compareTimeline("note", before, after) }
        assertEquals("note:1\n- ${before.first()}\n+ ${after.first()}", failure.message)
    }

    @Test fun onlyTimeHasOneFrameOfTolerance() {
        val row = "100 UI cue 0.1 200"
        val expected = listOf(row)
        for (time in listOf(84, 116)) compareTimeline("cue", expected, listOf("$time UI cue 0.1 200"))
        for (invalid in listOf("83 UI cue 0.1 200", "117 UI cue 0.1 200", "100 CLIP cue 0.1 200",
            "100 UI other 0.1 200", "100 UI cue 0.1 201", "bad UI cue 0.1 200")) {
            assertThrows(AssertionError::class.java) { compareTimeline("cue", expected, listOf(invalid)) }
        }
    }

    @Test fun extraMissingAndReorderedRequestsFail() {
        val first = "0 AMBIENT bed 0.03 200"
        val second = "0 TENSION layer 0.02 200"
        val both = listOf(first, second)
        for (actual in listOf(both + first, listOf(first), both.reversed())) {
            assertThrows(AssertionError::class.java) { compareTimeline("layers", both, actual) }
        }
    }
}
