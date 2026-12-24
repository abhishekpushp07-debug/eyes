package studio.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.frameStrip

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HubMotionShotsTest {
    @Test
    fun coverExpandsIntoBootAndReducedMotionOnlyFades() {
        val title = sampleTitle(progress = ongoing)
        val origin = Rect(LEFT, TOP, LEFT + WIDTH, TOP + HEIGHT)
        for (reduced in listOf(false, true)) {
            val name = if (reduced) "hub-boot-reduced" else "hub-boot-expand"
            Shot.frameStrip(name, listOf(START, MID, END), ShotConfig.PhoneSmall.copy(dark = true), reduced) { clock ->
                val value = clock.progress(Studio.motion.appOpen.spec)
                Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                    HubArtwork(title, null, Modifier.offset(LEFT.dp, TOP.dp).size(WIDTH.dp, HEIGHT.dp))
                    CoverToBoot(LaunchCover(title, null, origin, reduced), { value }) {
                        Box(
                            Modifier.fillMaxSize().background(Studio.colors.surface2),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(title.entry.name, style = Studio.type.title)
                        }
                    }
                }
            }
        }
    }
}

private const val START = 0L
private const val MID = 120L
private const val END = 300L
private const val LEFT = 28f
private const val TOP = 96f
private const val WIDTH = 80f
private const val HEIGHT = 95f
