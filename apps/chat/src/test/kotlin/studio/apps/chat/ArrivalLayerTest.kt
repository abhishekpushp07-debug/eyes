package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.Arrival
import studio.apps.chat.timeline.ArrivalBatch
import studio.apps.chat.timeline.arrivalLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// At mdpi the incoming layer travels 12 px over 180 ms, sampled every 16 ms.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ArrivalLayerTest {
    @Test
    fun incomingBubbleMovesAndFadesWithoutRemeasurement() {
        val visible = mutableStateOf(false)
        val batch = ArrivalBatch(mapOf(1L to Arrival.Enter(0L))) {}
        val side = 16
        var measured = 0
        val probe =
            Modifier.size(side.dp).layout { child, limits ->
                measured++
                val row = child.measure(limits)
                layout(row.width, row.height) { row.place(0, 0) }
            }
        withConversation(ChatViewport(40, 40), content = {
            Box {
                if (visible.value) {
                    arrivalLayer(batch, 1L, { 0L }) {
                        Box(it.then(probe).background(Color.Blue))
                    }
                }
            }
        }) { view ->
            visible.value = true
            val samples =
                List(16) {
                    view.settleChat(1)
                    val image = view.captureChat()
                    val y = (0 until image.height).firstOrNull { image.getPixel(8, it) ushr 24 > 0 }
                    val alpha = y?.let { image.getPixel(8, it + 2) ushr 24 } ?: 0
                    // Sample inside the moving lower edge, allowing a pixel for fractional translation.
                    if (y != null) assertTrue(image.getPixel(8, y + side - 2) ushr 24 > 0, "Clipped at y=$y")
                    image.recycle()
                    (y ?: 12) to alpha
                }
            assertTrue(samples.any { (y, alpha) -> y in 1..12 && alpha in 1..254 }, samples.toString())
            assertTrue(samples.zipWithNext().all { (a, b) -> b.first <= a.first && b.second >= a.second })
            assertEquals(0 to 255, samples.last())
            assertEquals(1, measured)
        }
    }
}
