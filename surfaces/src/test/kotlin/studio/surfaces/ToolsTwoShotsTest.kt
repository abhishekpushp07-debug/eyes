package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.answer.answerBar
import studio.surfaces.compare.ImagePoint
import studio.ui.kit.Studio
import studio.ui.testkit.ShotConfig

/** The notebook and card views use the same profiles in their owning modules. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolsTwoShotsTest {
    @Test
    fun questionAndConfirmedSpot() {
        for (profile in profiles) {
            toolShot("compare-question", profile) { inConversation(null) }
            toolShot("compare-ring", profile) { inConversation(ImagePoint(X, Y)) }
        }
    }

    @Test
    fun pickAndBoardProfiles() {
        for (profile in profiles.drop(BASE_PROFILES)) {
            toolShot("compare-pick-true", profile) { pickSample(true) }
            for (mode in BoardMode.entries) {
                toolShot("cross-${mode.name.lowercase()}", profile) { boardSample(mode) }
            }
        }
    }

    @Composable
    private fun inConversation(ring: ImagePoint?) {
        val colors = Studio.colors
        val style = Studio.type.body.copy(color = colors.onSurfaceHigh)
        BasicText(
            "Inspector",
            Modifier.fillMaxWidth().background(colors.surface1).padding(INSET.dp),
            Studio.type.header.copy(color = colors.onSurfaceHigh),
        )
        BasicText(
            ArgumentSample.INSPECT,
            Modifier.background(colors.bubbleIn).padding(INSET.dp),
            style.copy(color = colors.onBubbleIn),
        )
        overlaySample(ring = ring)
        if (ring != null) answerBar(ArgumentSample.PLATE, "Confirm", style) {}
    }

    private companion object {
        const val BASE_PROFILES = 1
        const val INSET = 8
        const val X = 0.65f
        const val Y = 0.5f
        val profiles =
            listOf(
                ShotConfig.PhoneTall,
                ShotConfig.PhoneTall.copy(dark = true),
                ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT),
            )
    }
}
