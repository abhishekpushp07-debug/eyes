package studio.ui.phone.outside

import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.script.model.AppDef
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@Suppress("MagicNumber") // A narrow phone in dp.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OutsideShotsTest {
    private val halt = AppDef(AppId("halt"), OUTSIDE, "Halt")
    private val rows =
        persistentListOf(
            AppLine(1, "Norrby 22.10 · track 2", "Your ticket", "19:01"),
            AppLine(2, "Found in your texts: spare key, third pot, jetty", "Trip card “Summer”", "19:01"),
            AppLine(3, "The ticket moves to the top of the screen, large and calm.", narrated = true),
            AppLine(4, "Your train is on time.", minute = "19:02"),
        )

    @Test
    fun aTicketACardAndTheNarrator() {
        for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
            for (dark in listOf(false, true)) {
                Shot.capture("outside", ShotConfig(360, 640, dark = dark, fontScale = scale)) {
                    StudioTheme(dark = dark, reduceMotion = true) {
                        outsidePage(halt, rows) { Text("H", style = Studio.type.title, color = Studio.colors.accent) }
                    }
                }
            }
        }
    }
}
