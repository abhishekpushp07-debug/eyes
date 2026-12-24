package studio.apps.evidence

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData
import studio.apps.evidence.drop.DockBehaviour
import studio.apps.evidence.drop.DockSide
import studio.apps.evidence.drop.DockTab
import studio.apps.evidence.drop.Flight
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.frameStrip

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PinDropShotsTest {
    @Test
    fun permanentCardAndCounts() {
        for (count in listOf(ONE, MANY)) {
            val config = ShotConfig(WIDTH, HEIGHT, dark = count == MANY)
            Shot.capture("pin-dock-$count", config) {
                StudioTheme(dark = config.dark) {
                    Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                        val pin = PinCardData.from(sampleInventory(ONE).single())
                        PinCard(
                            pin,
                            CardSize.Row,
                            Modifier.align(Alignment.CenterStart).padding(end = Studio.dimens.minTouchTarget),
                        )
                        DockTab(DockBehaviour(DockSide.Right, false, count), open = {})
                    }
                }
            }
        }
    }

    @Test
    fun grantUsesTheMotionTokenAtEachFrame() {
        val times = listOf(START_MS, EARLY, LATE, Flight.DURATION)
        val frames = linkedMapOf<Long, Bitmap>()
        val config = ShotConfig(WIDTH, HEIGHT, dark = true)
        val host =
            MountedDock(
                dark = config.dark,
                before = { it.resizeShell(WIDTH, HEIGHT) },
                arrival = { view ->
                    var previous = START_MS
                    for (time in times) {
                        view.advanceShell(time - previous)
                        frames[time] = view.drawDock()
                        previous = time
                    }
                },
            )
        try {
            host.checkDock(visible = true)
            check(frames.values.zipWithNext().none { (left, right) -> left.sameAs(right) })
            Shot.frameStrip("pin-arc", times, config, false) { clock ->
                Image(frames.getValue(clock.timeMs).asImageBitmap(), null, Modifier.fillMaxSize())
            }
        } finally {
            frames.values.forEach(Bitmap::recycle)
        }
    }

    private fun ComposeView.drawDock(): Bitmap {
        check(shellNodes().isNotEmpty())
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
    }

    private companion object {
        const val ONE = 1
        const val MANY = 12
        const val WIDTH = 360
        const val HEIGHT = 180
        const val EARLY = 140L
        const val LATE = 280L
    }
}

private const val START_MS = 0L
