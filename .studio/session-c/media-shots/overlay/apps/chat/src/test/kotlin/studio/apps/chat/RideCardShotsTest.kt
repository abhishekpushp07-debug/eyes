package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.RideRows
import studio.apps.chat.media.RideStatus
import studio.apps.chat.media.rideCardView
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class RideCardShotsTest {
    @Test
    fun render() {
        val rows = RideRows { _, _ -> }
        val row = checkNotNull(rows.share("A", RideStatus(1L, "10.00", "Shared")))
        cardShot("ride-shared") { rideCardView("Sender", row) }
        rows.update("A", RideStatus(2L, "10.02", "In progress"))
        cardShot("ride-progress") { rideCardView("Sender", row) }
        rows.update("A", RideStatus(3L, "10.07", "Arrived"))
        cardShot("ride-arrived") { rideCardView("Sender", row) }
    }
}
