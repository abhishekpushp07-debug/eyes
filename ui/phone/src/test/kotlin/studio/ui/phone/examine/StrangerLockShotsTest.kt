package studio.ui.phone.examine

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Numbers of notices.
class StrangerLockShotsTest {
    @Test
    fun matrix() {
        val sizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
        val looks = sizes.flatMap { listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) }
        for (look in looks) for (count in listOf(0, 3, 14)) capture("stranger-$count", look, count)
        capture("stranger-closed", ShotConfig.PhoneSmall, 3, previews = false)
    }

    private fun capture(
        name: String,
        look: ShotConfig,
        count: Int,
        previews: Boolean = true,
    ) = Shot.capture(name, look) {
        StudioTheme(dark = look.dark, reduceMotion = true) {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn")) {
                strangerLock(
                    StrangerSample.phone(List(count) { StrangerSample.row(it, 1 + it % 3) }, previews),
                    null,
                ) { Box(it) }
            }
        }
    }
}
