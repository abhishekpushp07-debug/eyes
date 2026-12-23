// Sample text, colors, dimensions and frozen times are isolated from the private title.
@file:Suppress("MagicNumber")

package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.EndingTiming
import studio.ui.phone.lock.EpisodeEnding
import studio.ui.phone.lock.endingSurface
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.CallRow
import studio.ui.phone.notify.CallStatus
import studio.ui.phone.notify.Leading
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.ReminderRow
import studio.ui.phone.notify.burstSurface
import studio.ui.phone.notify.callSurface
import studio.ui.phone.notify.leadingPill
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.notify.reminderSurface
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal enum class NoticeScene { STACK, BANNER, LEADING, BURST, REMINDER, MISSED, HOLD, CONTINUE }

internal data class NoticeSample(
    val scene: NoticeScene,
    val config: ShotConfig,
)

internal fun noticeSamples(): List<NoticeSample> =
    buildList {
        for (dark in listOf(false, true)) {
            val tall = ShotConfig.PhoneTall.copy(dark = dark)
            val small = ShotConfig.PhoneSmall.copy(dark = dark, fontScale = ShotConfig.LARGE_FONT)
            NoticeScene.entries.forEach { add(NoticeSample(it, tall)) }
            listOf(NoticeScene.STACK, NoticeScene.BURST, NoticeScene.CONTINUE).forEach { add(NoticeSample(it, small)) }
        }
    }

@Composable
internal fun noticeScene(sample: NoticeSample) {
    val scene = sample.scene
    val dark = sample.config.dark
    val row = Arrival(9L, "thread", "Contact", "A short preview")
    when (scene) {
        NoticeScene.STACK -> {
            lockSurface(lockSample(600L, listOf(1, 2, 1, 4, 1)), lockStyle(dark)) {}
        }

        NoticeScene.HOLD, NoticeScene.CONTINUE -> {
            val stage = if (scene == NoticeScene.HOLD) EndingStage.HELD else EndingStage.CONTINUE
            val ending = EpisodeEnding(row, EndingTiming(0L, 350L, 200L), stage)
            endingSurface(ending, lockStyle(dark), "1 · Sample · Continue", {}) {}
        }

        else -> {
            sampleOverlay(scene, dark, row)
        }
    }
}

@Composable
private fun sampleOverlay(
    scene: NoticeScene,
    dark: Boolean,
    row: Arrival<String>,
) {
    val style = noticeStyle(dark)
    val tint = if (dark) Color(0xFF121823) else Color(0xFFE7ECEF)
    val thread = ThreadId("sample")
    Box(
        Modifier.fillMaxSize().background(tint).padding(horizontal = 16.dp, vertical = 40.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.align(Alignment.Center)) {
            repeat(6) { BasicText("Conversation item", Modifier.padding(8.dp), style = style.palette.detail) }
        }
        when (scene) {
            NoticeScene.BANNER -> {
                noticeCard(NoticeGroup(row, 1), style) {}
            }

            NoticeScene.LEADING -> {
                leadingPill(Leading(row), style, "1 new", false) {}
            }

            NoticeScene.BURST -> {
                val lines = BannerBurst("\"One\" \"Two\" \"Three\"").visible(700L)
                burstSurface(lines, style.palette, BannerMotion(0, false))
            }

            NoticeScene.REMINDER -> {
                val alarm = ReminderRow(8L, "Reminder", StoryClock(600), thread)
                reminderSurface(alarm, style.palette, "Dismiss reminder", true) {}
            }

            NoticeScene.MISSED -> {
                val call = CallRow(thread, "Contact", StoryClock(600), CallStatus.Missed(3))
                callSurface(7L, call, NoticeStyle(style.palette, {}) { it.preview }, Color.Red) {}
            }

            else -> {
                error("Expected an overlay")
            }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NotifyShotsTest {
    @Test
    fun rendersEveryViewportAndThemeWithoutBlankFrames() {
        val matrix = noticeSamples()
        assertEquals(22, matrix.distinct().size)
        val sample = mutableStateOf(matrix.first())
        withShell({
            val density = Density(1f, sample.value.config.fontScale)
            CompositionLocalProvider(LocalDensity provides density) { noticeScene(sample.value) }
        }) { view ->
            for (next in matrix) {
                sample.value = next
                view.settleShell()
                val config = next.config
                view.resizeShell(config.widthDp, config.heightDp)
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(bitmap))
                    val pixels = (0 until view.height step 4).map { bitmap.getPixel(view.width / 2, it) }
                    assertTrue(pixels.distinct().size > 1, "Blank frame for $next")
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }
}
