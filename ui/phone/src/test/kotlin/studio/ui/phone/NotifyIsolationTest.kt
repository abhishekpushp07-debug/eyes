// The scenario fixes 200 rows, 100 arrivals, 20 badge changes and 5 minute changes.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.BurstLine
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.notify.burstSurface
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NotifyIsolationTest {
    private val rows = IntArray(200)
    private var measures = 0
    private var clockDraws = 0
    private var badgeDraws = 0
    private val banner = mutableStateOf<Arrival<String>?>(null)
    private val badge = mutableStateOf(0)
    private val minute = mutableStateOf(0)
    private val shade = mutableStateOf(false)
    private val burst = mutableStateOf(emptyList<BurstLine>())
    private val style = noticeStyle(false)
    private val motion = BannerMotion(0, true)

    @Test
    fun repeatedArrivalsLeaveThreadCompositionAndMeasurementAlone() {
        withShell({ screen() }) { view ->
            val initial = rows.copyOf()
            val before = measures
            val clockBefore = clockDraws
            val badgeBefore = badgeDraws
            assertTrue(initial.all { it > 0 })
            assertTrue(before > 0)
            repeat(100) { index ->
                banner.value = Arrival(index.toLong(), "other", "Contact", "Line $index")
                if (index % 5 == 0) badge.value++
                if (index % 20 == 0) minute.value++
                view.settleShell()
                assertTrue(view.shellNodes().any { it.noticeDescription() == "Contact, Line $index, opens chat" })
            }
            banner.value = null
            shade.value = true
            view.settleShell()
            shade.value = false
            val event = BannerBurst("\"a\" \"b\" \"c\" \"d\"")
            for (at in listOf(0L, 350L, 700L, 1_050L, 1_400L)) {
                burst.value = event.visible(at)
                view.settleShell()
            }
            assertContentEquals(initial, rows)
            assertEquals(before, measures)
            assertEquals(5, clockDraws - clockBefore)
            assertEquals(20, badgeDraws - badgeBefore)
        }
    }

    @Composable
    private fun screen() {
        Box(Modifier.fillMaxSize()) {
            placeholder()
            clock()
            badge()
            bannerOverlay(banner, style, motion) {}
            extras()
        }
    }

    @Composable
    private fun placeholder() {
        val measured =
            Modifier.fillMaxSize().layout { measurable, constraints ->
                measures++
                val child = measurable.measure(constraints)
                layout(child.width, child.height) { child.place(0, 0) }
            }
        Column(measured.verticalScroll(rememberScrollState())) {
            repeat(rows.size) { index ->
                BasicText("Row $index")
                SideEffect { rows[index]++ }
            }
        }
    }

    @Composable
    private fun clock() {
        BasicText("Minute ${minute.value}")
        SideEffect { clockDraws++ }
    }

    @Composable
    private fun badge() {
        BasicText("Badge ${badge.value}")
        SideEffect { badgeDraws++ }
    }

    @Composable
    private fun extras() {
        if (shade.value) Box(Modifier.fillMaxWidth().background(Color.Gray)) { BasicText("Shade") }
        burstSurface(burst.value, style.palette, motion)
    }
}
