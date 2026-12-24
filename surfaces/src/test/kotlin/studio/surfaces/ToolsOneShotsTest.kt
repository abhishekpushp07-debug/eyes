package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Target
import studio.surfaces.answer.answerBar
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolsOneShotsTest {
    @Test
    fun bothThemesAndLargerTypeOnSmallScreens() {
        for (dark in listOf(false, true)) {
            val phone = ShotConfig.PhoneTall.copy(dark = dark)
            searchFrame("phone", "gate", phone)
            searchFrame("time", config = phone, range = true)
            clockFrame("rows", InfoTarget(GROUP, "a"), phone)
            clockFrame("window", Target.Time(FROM, TO), phone)
            clockFrame("options", config = phone)
            confirmation(phone)
        }
        val small = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT)
        searchFrame("small", "gate", small)
        clockFrame("small", config = small)
    }

    private fun confirmation(config: ShotConfig) {
        Shot.capture("search-confirm", config) {
            StudioTheme(dark = config.dark) {
                Column(Modifier.fillMaxSize().background(Studio.colors.surface1).padding(Studio.dimens.space16)) {
                    Text("Reception", style = Studio.type.title)
                    Text("The north gate key is back.")
                    answerBar(
                        "Answer with this? The north gate key",
                        "Confirm",
                        Studio.type.body.copy(color = Studio.colors.accent),
                    ) {}
                }
            }
        }
    }
}
