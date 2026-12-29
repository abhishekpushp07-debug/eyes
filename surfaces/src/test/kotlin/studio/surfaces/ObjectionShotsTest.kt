package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.Breath
import studio.surfaces.hearing.BreathTime
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.RecordRow
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.hearing

/** She has been told what she saw. Between that and her answer lies one breath. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectionShotsTest {
    @Test
    fun itBegins() = everyWay("breath-begins") { room(BreathTime(WHOLE, leftMs = NEARLY_ALL)) }

    @Test
    fun halfOfIt() = everyWay("breath-half") { room(BreathTime(WHOLE, leftMs = WHOLE / 2)) }

    @Test
    fun theLastOfIt() = everyWay("breath-ends") { room(BreathTime(WHOLE, leftMs = HARDLY_ANY)) }

    @Test
    fun withoutAClock() = everyWay("breath-untimed") { room(BreathTime(WHOLE, untimed = true)) }

    @Test
    fun hindi() =
        everyWay("breath-hindi", HearingWords.HINDI) {
            room(
                BreathTime(WHOLE, untimed = true),
                said.copy(who = "थियो", words = "तो फाटक पर तुमने ड्राइवर को ही देखा था?"),
            )
        }

    @Composable
    private fun room(
        time: BreathTime,
        question: RecordRow = said,
    ) {
        val state =
            remember {
                HearingState(question.number).apply {
                    table.has(papers)
                    pen.stopped = true
                }
            }
        // Its first moment is long past.
        val moments = remember { generateSequence(0L) { LATER }.iterator() }
        val sheet =
            remember(time) {
                RecordSheet(
                    TITLE,
                    lines.removingAt(lines.lastIndex).adding(question),
                    asked = question.number,
                    breath = Breath(time, moments::next) {},
                )
            }
        hearing(sheet, hearingRoom, state, HearingActs({ _, _, _ -> }, {}))
    }

    private companion object {
        const val WHOLE = 8_000L
        const val NEARLY_ALL = 7_300L
        const val HARDLY_ANY = 400L
        const val LATER = 1_000L
        val said = RecordRow(lines.lastIndex + ONE, "Theo", "So it was the driver you saw at the gate?")
    }
}
