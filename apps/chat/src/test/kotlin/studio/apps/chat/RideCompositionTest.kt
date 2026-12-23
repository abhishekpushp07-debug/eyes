package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.SideEffect
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.RideRows
import studio.apps.chat.media.RideStatus
import studio.apps.chat.media.rideCardView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class RideCompositionTest {
    @Test
    fun aStatusRecomposesTheCardWhileLeavingItsParentAlone() {
        var compositions = NONE
        val rows = RideRows { _, _ -> }
        val first = checkNotNull(rows.share("A", RideStatus(FIRST, "10.00", "Leaving")))
        val other = checkNotNull(rows.share("B", RideStatus(SECOND, "10.00", "Waiting")))
        withConversation(content = {
            Column {
                SideEffect { compositions++ }
                rideCardView("A", first)
                rideCardView("B", other)
            }
        }) { view ->
            val before = compositions
            assertTrue("Leaving" in view.mediaLabels())
            assertTrue(rows.update("A", RideStatus(UPDATE, "10.01", "Arrived")))
            view.settleChat(ANIMATION_FRAMES)
            view.layoutChat()
            val labels = view.mediaLabels()
            assertTrue("Arrived" in labels)
            assertTrue("Waiting" in labels)
            assertTrue("10.00 · Leaving" in labels)
            assertEquals(before, compositions)
        }
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1L
        const val SECOND = 2L
        const val UPDATE = 3L
        const val ANIMATION_FRAMES = 40
    }
}
