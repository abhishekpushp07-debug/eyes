package studio.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.PaperGaps
import studio.ui.kit.components.PaperLines
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperLinesShotsTest {
    @Test
    fun aBracketHoldsTwoLines() {
        val lines = listOf("06:10  Moor", "09:40  Tove, for the night", "11:05  Rask")
        val tall = ShotConfig.PhoneTall
        for (config in listOf(tall, tall.copy(dark = true), ShotConfig.PhoneSmall.copy(fontScale = LARGE))) {
            Shot.capture("paper-lines", config) {
                StudioTheme(dark = config.dark) {
                    val ink = Studio.type.narration.copy(color = Studio.colors.onPaper, fontFamily = FontFamily.Cursive)
                    val gaps = PaperGaps(marked = FIRST, label = lines::get, mark = {})
                    PaperLines(lines.size, gaps, Modifier.background(Studio.colors.paper)) {
                        BasicText(lines[it], style = ink)
                    }
                }
            }
        }
    }

    private companion object {
        const val FIRST = 0
        const val LARGE = 1.5f
    }
}
