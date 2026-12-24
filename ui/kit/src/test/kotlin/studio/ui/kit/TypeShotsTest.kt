package studio.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TypeTokens
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertFalse

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TypeShotsTest {
    @Test
    fun allEightStylesInBothThemesAndThreeSystemScales() {
        val styles =
            with(TypeTokens.Default) {
                listOf(
                    title to "Case files",
                    header to "Hearing notes",
                    body to "Are you still at court?",
                    bodySmall to "Sent from my phone",
                    meta to "Today, 9:41 am",
                    label to "Open attachment",
                    mono to "FILE 024 / MAY",
                    narration to "The hall was quiet.",
                )
            }
        for (dark in listOf(true, false)) {
            val colors = if (dark) ColorTokens.Dark else ColorTokens.Light
            for (scale in listOf(STANDARD, ShotConfig.LARGE_FONT, ShotConfig.ACCESSIBLE_FONT)) {
                Shot.capture("type", ShotConfig(WIDTH, HEIGHT, dark, scale)) {
                    Column(
                        Modifier.fillMaxSize().background(colors.surface0).padding(INSET.dp),
                        verticalArrangement = Arrangement.spacedBy(GAP.dp),
                    ) {
                        for ((style, sample) in styles) {
                            BasicText(
                                text = sample,
                                style = style.copy(color = colors.onSurfaceHigh),
                                onTextLayout = { assertFalse(it.hasVisualOverflow) },
                            )
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val STANDARD = 1f
        const val WIDTH = 360
        const val HEIGHT = 424
        const val INSET = 20
        const val GAP = 12
    }
}
