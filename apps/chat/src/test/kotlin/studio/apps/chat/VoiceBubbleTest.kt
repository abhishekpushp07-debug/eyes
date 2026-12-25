package studio.apps.chat

import studio.apps.chat.media.VoiceBars
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.voiceTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Times, transient indices and drag positions are inputs to an independent audio fixture.
@Suppress("MagicNumber")
class VoiceBubbleTest {
    @Test
    fun readsOnlyOnDemandAndDoesNotSeekDuringSixtyFrames() {
        var reads = 0
        var position = 0L
        val head =
            VoicePlayhead(60_000L, {
                reads++
                position
            }) { error("unsolicited seek") }
        assertEquals(0, reads)
        repeat(60) {
            position = it * 1000L
            val sample = head.position
            assertEquals(it / 60f, head.fraction(sample), 0.0001f)
            assertEquals(60L - it, head.secondsLeft(sample))
        }
        assertEquals(60, reads)
        assertEquals("0:01", voiceTime(head.secondsLeft()))
        position = 61_000L
        assertEquals("0:00", voiceTime(head.secondsLeft()))
        position = -1L
        assertEquals("1:00", voiceTime(head.secondsLeft()))
    }

    @Test
    fun dragMapsToTimeWithoutOverflowOrAnInvalidSeek() {
        val positions = mutableListOf<Long>()
        val head = VoicePlayhead(38_000L, { 0L }, positions::add)
        for (x in listOf(-40f, 0f, 40f, 100f, 180f)) assertTrue(head.seek(x, 100f))
        assertFalse(head.seek(40f, 0f))
        assertFalse(head.seek(Float.NaN, 50f))
        assertEquals(listOf(0L, 0L, 15_200L, 38_000L, 38_000L), positions)
        assertFalse(VoicePlayhead(-1L, { 0L }, positions::add).seek(1f, 1f))
    }

    @Test
    fun compressionPreservesShortTransientsAndRejectsBadMetadata() {
        val peaks = MutableList(64) { 0 }
        peaks[63] = 255
        val bars = checkNotNull(VoiceBars.from(peaks))
        assertEquals(40, bars.size)
        assertEquals(1f, bars.last())
        assertEquals(1f, bars.sum())
        assertNull(VoiceBars.from(peaks.drop(1)))
        peaks[0] = 256
        assertNull(VoiceBars.from(peaks))
        assertEquals(
            VoiceRate.NORMAL,
            VoiceRate.NORMAL
                .next()
                .next()
                .next(),
        )
    }
}
