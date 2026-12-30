package studio.engine.bench

import org.junit.Test
import studio.engine.vm.matches
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId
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

    /** The bench reads no clock of a phone. So the line must put right what the message says, and never what the bench says. */
    @Test
    fun aRecorderThatRunsFastIsPutRightOnceAndNotAgainOnTheLine() {
        val day = StoryDate(2028, 2, 28)
        val note = Target.File(AssetId("attic"))
        val anna = LaneId("anna")
        val fast = -7
        val sent = LaneFact(note, anna, StoryInstant(day, clock(16, 26)), offset = fast)
        val bench = SoundClock(hour(16, 20), 45_000).begins
        val heard = LaneFact(note, anna, StoryInstant(day, bench))
        assertEquals(clock(16, 19), bench)
        assertEquals(sent.at, heard.at, "both say the true minute")
        val twice = LaneFact(note, anna, StoryInstant(day, bench), offset = fast)
        assertEquals(clock(16, 12), twice.at.clock, "with the name of the wrong clock it would be put right twice")
    }

    @Test
    fun theHourOnTheWrongSoundAnswersWithAWrongTime() {
        val declared = Target.Time(clock(16, 9), clock(16, 10))
        assertTrue(declared.matches(SoundClock(hour(16, 12), 130_000).answer))
        assertFalse(declared.matches(SoundClock(hour(16, 12), 20_000).answer))
    }
}
