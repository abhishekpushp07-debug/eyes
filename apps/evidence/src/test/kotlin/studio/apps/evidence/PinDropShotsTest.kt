package studio.apps.evidence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData
import studio.apps.evidence.drop.DockArrival
import studio.apps.evidence.drop.DockBehaviour
import studio.apps.evidence.drop.DockSide
import studio.apps.evidence.drop.DockTab
import studio.apps.evidence.drop.Flight
import studio.apps.evidence.drop.FlyingTitle
import studio.apps.evidence.drop.Point
import studio.kernel.PinId
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.MotionTokens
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
                        DockTab(DockBehaviour(DockSide.Right, false, count)) {}
                    }
                }
            }
        }
    }

    @Test
    fun grantUsesTheMotionTokenAtEachFrame() {
        val flight = Flight(Point(START, Y), Point(END, Y), RISE)
        val arrival = DockArrival(PinId("map"), flight, MotionTokens.Default.pinDrop)
        Shot.frameStrip(
            "pin-arc",
            listOf(START_MS, EARLY, LATE, Flight.DURATION),
            ShotConfig(WIDTH, HEIGHT, dark = true),
            false,
        ) { clock ->
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                FlyingTitle("Map", Studio.type.label) { arrival.frame(clock.progress(arrival.token.spec)) }
                DockTab(
                    DockBehaviour(
                        DockSide.Right,
                        false,
                        if (clock.timeMs ==
                            Flight.DURATION
                        ) {
                            MANY
                        } else {
                            MANY.dec()
                        },
                    ),
                ) {}
            }
        }
    }

    private companion object {
        const val ONE = 1
        const val MANY = 12
        const val WIDTH = 360
        const val HEIGHT = 180
        const val Y = 90f
        const val START = 60f
        const val END = 336f
        const val RISE = 58f
        const val EARLY = 140L
        const val LATE = 280L
    }
}

private const val START_MS = 0L
