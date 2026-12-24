package studio.ui.kit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Surface
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BasicsShotsTest {
    @Test
    fun playControl() {
        val config = ShotConfig(WIDTH, HEIGHT, dark = true)
        Shot.capture("basics-rest", config) { PlayControl(true) }
        Shot.capturePressed("basics-pressed", config) { source -> PlayControl(true, source) }
        Shot.capture("basics-disabled", config) { PlayControl(false) }
    }

    @Composable
    private fun PlayControl(
        enabled: Boolean,
        source: MutableInteractionSource? = null,
    ) {
        StudioTheme {
            Surface(modifier = Modifier.fillMaxSize()) {
                Pressable({}, Modifier.padding(Studio.dimens.space16), enabled, interactionSource = source) {
                    Surface(TIER, shape = Studio.shapes.pill) {
                        Row(
                            Modifier.padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12),
                            horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(PLAY, null, tint = Studio.colors.accent)
                            Text("Play recording", style = Studio.type.label)
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val WIDTH = 216
        const val HEIGHT = 84
        const val TIER = 2
        const val SIZE = 24
        const val EDGE = 5f
        const val MIDDLE = 12f
        const val FAR = 19f
        val PLAY =
            ImageVector
                .Builder("Play", SIZE.dp, SIZE.dp, SIZE.toFloat(), SIZE.toFloat())
                .path(fill = SolidColor(Color.Black)) {
                    moveTo(EDGE, EDGE)
                    lineTo(FAR, MIDDLE)
                    lineTo(EDGE, FAR)
                    close()
                }.build()
    }
}
