package studio.ui.phone

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.ThreadId
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class OpeningProbeTest {
    @Test
    fun realEpisodeNoticesAndReadBoundaries() {
        val fixture = episodeProbe()
        val phone = LivePhoneProbe(fixture)
        val firstGroup = fixture.arrivals.indexOfFirst { it.row.context in fixture.groupIds }
        val markers = setOf(0, firstGroup, fixture.second)
        check(firstGroup in 1 until fixture.second)
        val expected = mutableListOf<OpeningCheckpoint<ThreadId>>()
        val actual = mutableListOf<OpeningCheckpoint<ThreadId>>()
        val seen = mutableSetOf<ThreadId>()
        var focused: ThreadId? = null
        var banners = 0
        var suppressed = 0
        withShell({ phone.render() }) { view ->
            phone.start(view)
            fixture.arrivals.take(fixture.second + 1).forEachIndexed { index, event ->
                seen += event.row.context
                val before = expectedCheckpoint(event, focused, seen, index == 0, false)
                val incoming = phone.arrive(view, event)
                check(before == incoming) { "arrival number ${index + 1}" }
                if (incoming.banner != null) banners++
                if (incoming.focus == event.row.context) suppressed++
                focused = event.row.context
                val after = expectedCheckpoint(event, focused, seen, false, true)
                val read = phone.read(view, event)
                check(read == after) { "read number ${index + 1}" }
                if (index in markers) {
                    expected += listOf(before, after)
                    actual += listOf(incoming, read)
                }
            }
        }
        E1OpeningUiTest.compare(OpeningTrace(expected, fixture.replayHash), OpeningTrace(actual, fixture.stepHash))
        check(phone.taps == banners + 1)
        check(phone.marksSent == fixture.second + 1)
        writeCounts("opening-ui", mapOf(
            "paired-checkpoints" to actual.size,
            "all-state-comparisons" to (fixture.second + 1) * 2,
            "initial-lock" to 1,
            "banners" to banners,
            "suppressed-in-focus" to suppressed,
            "semantic-taps" to phone.taps,
            "dwell-marks" to phone.marksSent,
            "matching-step-hashes" to 1,
        ))
    }
}
