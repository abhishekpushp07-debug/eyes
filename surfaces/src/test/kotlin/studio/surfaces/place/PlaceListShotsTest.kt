package studio.surfaces.place

import android.graphics.Bitmap
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.place.Places.Ask
import studio.engine.place.Places.Slip
import studio.surfaces.StoreRoomPlace
import studio.surfaces.description
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals

/** The place in words, for which no picture is needed, and the turn of the head by buttons. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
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
            val deeds = PlaceDeeds({ slips[it] }, "Where did it stand?", onBack = {}) {}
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

    /** Played to rest first, because a shot does not wait for a picture that has to be read. */
    @Test
    fun theButtonsThatTurnHisHead() {
        for (screen in screens) {
            val open = OpenPlace(place, Ask.STAND, PlaceSession(place).open(PlaceMeans(model = false, rounds = true)))
            val deeds = PlaceDeeds({ null }, "Where did it stand?", onBack = {}) {}
            var seen: Bitmap? = null
            RuntimeEnvironment.setFontScale(screen.fontScale)
            try {
                PlaceDesk.open(
                    TestHand(place, open.state),
                    page = { StudioTheme(dark = screen.dark, reduceMotion = true) { PlaceSheet(open, it, deeds) } },
                ) {
                    press("Turn right")
                    val turns = nodes().map { it.description }.filter { it.startsWith("Turn ") }
                    assertEquals(listOf("Turn left", "Turn right"), turns.sorted())
                    seen = pass()
                }
            } finally {
                RuntimeEnvironment.setFontScale(small.fontScale)
            }
            Shot.capture("place-list-turns", screen) { Image(checkNotNull(seen).asImageBitmap(), null) }
        }
    }
}
