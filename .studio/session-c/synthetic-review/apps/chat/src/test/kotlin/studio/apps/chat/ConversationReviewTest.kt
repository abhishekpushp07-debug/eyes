package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

// Local-only synthetic views, not title-backed goldens.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ConversationReviewTest {
    @Test
    fun renderCases() {
        for (sample in chatSamples()) {
            Shot.capture("list-${sample.scene.name}", sample.config) { chatScene(sample) }
        }
        Shot.capture("list-font-1.5", ShotConfig.PhoneSmall) {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.5f)) {
                chatScene(ChatSample(ChatScene.TYPING, ShotConfig.PhoneSmall))
            }
        }
    }
}
