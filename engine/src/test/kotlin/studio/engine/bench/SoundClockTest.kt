package studio.engine.bench

import org.junit.Test
import studio.engine.vm.matches
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundHour
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class SoundClockTest {
    private fun hour(
        at: Int,
        minute: Int,
    ) = SoundHour("gong", "The gong", StoryClock(at * 60 + minute), LogRowTarget(AssetId("board"), 3))

    private fun clock(
        at: Int,
        minute: Int,
    ) = StoryClock(at * 60 + minute)

    @Test
    fun theBeginningIsTheMinuteInWhichTheRecordingBegan() {
        val gong = hour(16, 12)
        val cases = mapOf(0L to 12, 1L to 11, 59_999L to 11, 60_000L to 11, 60_001L to 10, 130_000L to 9)
        cases.forEach { (laid, minute) -> assertEquals(clock(16, minute), SoundClock(gong, laid).begins, "$laid") }
    }

    @Test
    fun everyPlaceOfTheRecordingGetsItsOwnMinute() {
        val laid = SoundClock(hour(16, 12), 130_000)
        assertEquals(clock(16, 11), laid.at(129_999))
        assertEquals(clock(16, 12), laid.at(130_000))
        assertEquals(clock(16, 19), laid.at(600_000))
    }

    @Test
    fun aRecordingMayBeginBeforeMidnightAndEndAfterIt() {
        val early = SoundClock(hour(0, 1), 180_000)
        assertEquals(clock(23, 58), early.begins)
        assertEquals(clock(0, 1), early.at(180_000))
        assertEquals(clock(23, 57), SoundClock(hour(0, 1), 180_500).begins, "A begun minute counts before midnight too")
        val late = SoundClock(hour(23, 59), 10_000)
        assertEquals(clock(23, 58), late.begins)
        assertEquals(clock(0, 0), late.at(70_000))
    }

    @Test
    fun theHourOnTheWrongSoundAnswersWithAWrongTime() {
        val declared = Target.Time(clock(16, 9), clock(16, 10))
        assertTrue(declared.matches(SoundClock(hour(16, 12), 130_000).answer))
        assertFalse(declared.matches(SoundClock(hour(16, 12), 20_000).answer))
    }
}
