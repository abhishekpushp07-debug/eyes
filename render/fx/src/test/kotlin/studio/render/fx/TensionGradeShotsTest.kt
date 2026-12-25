package studio.render.fx

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.render.fx.grade.GradeParams
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.captureHardware

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TensionGradeShotsTest {
    @Test
    fun conversationAtRestHalfAndPeak() {
        for (tier in listOf(DeviceTier.LOW, DeviceTier.HIGH)) {
            val form = if (tier == DeviceTier.LOW) "gradient" else "shader"
            for (level in listOf(REST, HALF, PEAK)) {
                Shot.captureHardware("grade-$form-$level", ShotConfig(WIDTH, HEIGHT)) {
                    StudioTheme(dark = false) {
                        CompositionLocalProvider(LocalDeviceTier provides tier) { Conversation(level) }
                    }
                }
            }
        }
    }

    @Composable
    private fun Conversation(level: Float) {
        val space = Studio.dimens
        val colors = Studio.colors
        Column(
            Modifier
                .fillMaxSize()
                .fx(Effects.GRADE, GradeParams({ level }))
                .background(colors.surface2)
                .padding(space.space24),
            verticalArrangement = Arrangement.spacedBy(space.space16),
        ) {
            Text("Case notes", style = Studio.type.header)
            Text("Today · 18:40", Modifier.align(Alignment.CenterHorizontally), style = Studio.type.meta)
            Text(
                "Are you still there?",
                Modifier.background(colors.bubbleIn, Studio.shapes.card).padding(space.space12),
                color = colors.onBubbleIn,
            )
            val right = Modifier.align(Alignment.End).background(colors.bubbleOut, Studio.shapes.card)
            Text("I have the file.", right.padding(space.space12), color = colors.onBubbleOut)
            Text(
                "Look at the time.",
                Modifier.background(colors.bubbleIn, Studio.shapes.card).padding(space.space12),
                color = colors.onBubbleIn,
            )
            Text("18:40?", right.padding(space.space12), color = colors.onBubbleOut)
        }
    }

    private companion object {
        const val WIDTH = 320
        const val HEIGHT = 420
        const val REST = 0f
        const val HALF = 0.5f
        const val PEAK = 1f
    }
}
