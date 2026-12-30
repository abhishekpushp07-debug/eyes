package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plan.PlanDrawing
import studio.ui.phone.plan.PlanPins
import studio.ui.phone.plan.pins
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlanShotsTest {
    private val pictures =
        listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
            .flatMap { listOf(it, it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) }
            .flatMap { listOf(it, it.copy(dark = true)) }

    @Test
    fun theStoreRoom() {
        val floor = StoreRoom.place.floors.first()
        val pins = PlanPins(StoreRoom.place.pins(floor.id), chosen = setOf("crate"), from = "b")
        for (picture in pictures) {
            Shot.capture("PlanDrawing", picture) {
                StudioTheme(dark = picture.dark) {
                    PlanDrawing(floor, Modifier.fillMaxSize().background(Studio.colors.surface0), pins)
                }
            }
        }
    }
}
