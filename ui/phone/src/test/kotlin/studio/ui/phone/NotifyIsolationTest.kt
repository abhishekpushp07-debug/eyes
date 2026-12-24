// The scenario fixes 200 rows, 100 arrivals, 20 badge changes and 5 minute changes.
@file:Suppress("MagicNumber")

package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.BurstLine
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.notify.burstSurface
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.ShadePull
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.rememberShadePull
import studio.ui.phone.shell.shadeLayer
import studio.ui.phone.shell.shadePanel
import studio.ui.phone.shell.statusBar
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class NotifyIsolationTest {
    private val rows = IntArray(200)
    private var measures = 0
    private var clockDraws = 0
    private var badgeDraws = 0
    private val banner = mutableStateOf<Arrival<String>?>(null)
    private val badge = mutableStateOf(0)
    private val minute = mutableStateOf(0)
    private lateinit var pull: ShadePull
    private val profile = StatusProfile("Phone", 75, StoryInstant(0L))
    private val clock =
        object : State<StoryInstant> {
            override val value: StoryInstant
                get() {
                    clockDraws++
                    return StoryInstant(minute.value.toLong())
                }
        }
    private val burst = mutableStateOf(persistentListOf<BurstLine>())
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
            view.settleShell()
            view.pullShade()
            assertTrue("Shade" in view.shellText())
            pull.dismiss()
            view.settleShell(50)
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
        pull = rememberShadePull { MotionTokens.returning() }
        shadeLayer(pull, {
            Box(Modifier.fillMaxSize()) {
                placeholder()
                statusBar(clock, profile, TextStyle.Default, pull.handle) {}
                badge()
                bannerOverlay(banner, style, motion) {}
                extras()
            }
        }) { fraction ->
            val content = ShadeContent("Shade", "Empty", listOf(listOf(1L)), Color.Gray, TextStyle.Default)
            shadePanel({ content }, fraction, { it }, {}) { BasicText("Notice") }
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

    private fun ComposeView.pullShade() {
        val start = SystemClock.uptimeMillis()
        val sequence =
            listOf(
                MotionEvent.ACTION_DOWN to 8f,
                MotionEvent.ACTION_MOVE to 670f,
                MotionEvent.ACTION_UP to 670f,
            )
        for ((action, y) in sequence) {
            val touch = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, width / 2f, y, 0)
            try {
                dispatchTouchEvent(touch)
            } finally {
                touch.recycle()
            }
            settleShell()
        }
        settleShell(50)
        assertTrue(pull.ready)
    }

    @Composable
    private fun badge() {
        BasicText("Badge ${badge.value}")
        SideEffect { badgeDraws++ }
    }

    @Composable
    private fun extras() {
        burstSurface(burst.value, style.palette, motion)
    }
}
