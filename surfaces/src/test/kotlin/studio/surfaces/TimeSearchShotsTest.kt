package studio.surfaces

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TimeSearchShotsTest {
    @Test
    fun fifteenMinutesAcrossThreeConversations() {
        searchFrame("quarter-hour", range = true)
    }
}
