// Fixed device sizes, motion samples and neutral fixtures. Story text stays outside the screenshots.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.lock.EpisodeEnding
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.ScreenLayer
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.lock.screenMotion
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.bannerPlacement
import studio.ui.phone.notify.noticeCard
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.frameStrip
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NoticeMotionGoldensTest {
    private val direct = Arrival<NoticeTarget>(5L, NoticeTarget.Open(chat), "Jo Carter", "Did you see the envelope?")

    @Test
    fun sampleTheSameGraphicLayersAtFixedInstants() {
        val files =
            listOf(true, false).flatMap { dark ->
                val size = ShotConfig.PhoneSmall.copy(dark = dark)
                listOf(
                    Shot.frameStrip("notice-sleep", listOf(0L, 150L, 350L), size, false) {
                        lit(sleepSample.sleep(it.timeMs)) { overConversation {} }
                    },
                    Shot.frameStrip("notice-wake", listOf(0L, 200L, 800L), size, false) {
                        val sample = sleepSample.wake(it.timeMs)
                        val rows = if (sample.showArrival) listOf(NoticeGroup(direct, 1)) else emptyList()
                        lit(sample) { lockSurface(LockScreen(arrivalTime(360L), rows), arrivalTheme().lock) {} }
                    },
                    Shot.frameStrip("notice-flight", listOf(0L, 80L, 500L, 580L, 1000L), size, false) {
                        val t = arrivalTheme()
                        val exit = TargetBasedAnimation(t.motion.spec, Float.VectorConverter, 1f, 0f)
                        val progress =
                            if (it.timeMs > 500L) {
                                exit.getValueFromNanos((it.timeMs - 500L) * 1_000_000L)
                            } else {
                                it.progress(t.motion.spec)
                            }
                        overConversation {
                            noticeCard(
                                NoticeGroup(direct, 1),
                                t.alert,
                                Modifier.bannerPlacement(t.motion) { progress },
                            ) {}
                        }
                    },
                    Shot.frameStrip("notice-ending", listOf(0L, 350L, 1350L, 2150L, 4050L), size, false) {
                        endingFrame(it.timeMs)
                    },
                )
            }
        assertEquals(8, files.distinct().size)
    }

    @Composable
    private fun endingFrame(ms: Long) {
        var state = EpisodeEnding(finalArrival, endingTiming)
        while ((state.deadlineMs() ?: Long.MAX_VALUE) <=
            ms
        ) {
            state = state.advance(checkNotNull(state.deadlineMs())).state
        }
        val frame = if (ms < 1350L) sleepSample.sleep(ms) else sleepSample.wake(ms - 1350L)
        lit(frame) { arrivalEnding(state.stage, arrivalTheme()) }
    }

    @Composable
    private fun lit(
        sample: ScreenLayer,
        content: @Composable () -> Unit,
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(Modifier.fillMaxSize().screenMotion(rememberUpdatedState(sample))) { content() }
        }
    }
}
