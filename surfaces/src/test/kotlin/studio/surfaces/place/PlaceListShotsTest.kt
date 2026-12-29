package studio.surfaces.place

import android.view.accessibility.AccessibilityManager
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.place.Places.Ask
import studio.engine.place.Slip
import studio.surfaces.StoreRoomPlace
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** The place in words. No picture is needed for it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceListShotsTest {
    private val place = StoreRoomPlace.named
    private val small = ShotConfig.PhoneSmall
    private val screens = listOf(small, small.copy(dark = true), small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))

    private val slips = mapOf("lamp" to Slip(null, "Still warm. Nobody has been away from here for long."))

    private fun shoot(
        name: String,
        ask: Ask,
        vararg touched: String,
    ) {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setTouchExplorationEnabled(true)
        for (screen in screens) {
            val open = OpenPlace(place, ask, PlaceSession(place).open(PlaceMeans(model = false, rounds = true)))
            touched.forEach { open.touch(listOf(it)) }
            val deeds = PlaceDeeds({ slips[it] }, "Where did it stand?") {}
            Shot.capture(name, screen) {
                InWords {
                    StudioTheme(
                        dark = screen.dark,
                        reduceMotion = true,
                    ) { PlaceSheet(open, PlaceMedia(null) { null }, deeds) }
                }
            }
        }
    }

    @Test
    fun theThingsRoundHim() = shoot("place-list-things", Ask.TOUCH, "c", "crate")

    @Test
    fun aSlipBelowTheRows() = shoot("place-list-slip", Ask.TOUCH, "c", "lamp")
}
