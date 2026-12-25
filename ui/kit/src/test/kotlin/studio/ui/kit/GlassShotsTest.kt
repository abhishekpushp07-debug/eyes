package studio.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.Text
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.GlassBackdrop
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.kit.effects.glass
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.captureHardware

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GlassShotsTest {
    @Test
    fun shadeAndSheetOverWallpaper() {
        for (tier in listOf(DeviceTier.LOW, DeviceTier.STANDARD)) {
            val form = if (tier == DeviceTier.LOW) "solid" else "blur"
            capture("glass-shade-$form", tier, false)
            capture("glass-sheet-$form", tier, true)
        }
    }

    private fun capture(
        name: String,
        tier: DeviceTier,
        sheet: Boolean,
    ) {
        Shot.captureHardware(name, ShotConfig(WIDTH, HEIGHT, dark = true)) {
            StudioTheme {
                CompositionLocalProvider(LocalDeviceTier provides tier) {
                    GlassBackdrop(background = { Wallpaper() }) {
                        Box(Modifier.fillMaxSize()) {
                            val anchor = if (sheet) Alignment.BottomCenter else Alignment.TopCenter
                            val panel = Modifier.align(anchor).fillMaxWidth().clip(Studio.shapes.sheet)
                            Column(
                                panel.glass(if (sheet) SHEET else SHADE).padding(Studio.dimens.space24),
                                verticalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
                            ) {
                                Text(if (sheet) "Share with" else "Notifications", style = Studio.type.header)
                                Text(if (sheet) "Messages" else "Two new messages")
                                Text(if (sheet) "Save to files" else "Reminder · 10:30")
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Wallpaper() {
        val c = Studio.colors
        val colors = listOf(c.accent, c.surface0, c.pin, c.surface1, c.accent, c.surface0, c.pin)
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
    }

    private companion object {
        const val WIDTH = 320
        const val HEIGHT = 400
        const val SHADE = 2
        const val SHEET = 3
    }
}
