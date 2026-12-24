package studio.ui.kit

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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

/** Supply an actual held press to the same interaction observer that handles touch. */
internal object HeldPress : MutableInteractionSource by MutableInteractionSource() {
    override val interactions: Flow<Interaction> = flowOf(PressInteraction.Press(Offset.Zero))
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BasicsShotsTest {
    @Test
    fun playControl() {
        capture("rest", true, null)
        capture("pressed", true, HeldPress)
        capture("disabled", false, null)
    }

    private fun capture(
        state: String,
        enabled: Boolean,
        source: MutableInteractionSource?,
    ) {
        Shot.capture("basics-$state", ShotConfig(WIDTH, HEIGHT, dark = true)) {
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
