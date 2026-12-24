package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.LocationCard
import studio.apps.chat.media.locationCardView
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class LocationCardShotsTest {
    @Test
    fun render() {
        for (long in listOf(false, true)) {
            val label = if (long) "A longer location label beneath a locally generated tile" else "Station"
            cardShot("location-$long") { locationCardView(label, LocationCard.tile(label, null)) {} }
        }
        cardShot("location-supplied") {
            locationCardView("Station", LocationCard.tile("Station", "sample")) { cornerImage() }
        }
    }
}
