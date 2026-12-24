package studio.ui.phone

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.lock.lockSurface
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

// Synthetic matrix for local visual review only.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NoticeReviewTest {
    @Test
    fun allScenes() {
        for (sample in noticeSamples()) {
            Shot.capture("notice-${sample.scene.name}", sample.config) { noticeScene(sample) }
        }
    }

    @Test
    fun lockCases() {
        val groups = listOf(emptyList(), listOf(1), listOf(2, 2, 1), listOf(4))
        for (phone in listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)) {
            for (dark in listOf(false, true)) {
                for (minute in listOf(360L, 1_422L)) {
                    groups.forEachIndexed { index, counts ->
                        Shot.capture("lock-$minute-$index", phone.copy(dark = dark)) {
                            lockSurface(lockSample(minute, counts), lockStyle(dark)) {}
                        }
                    }
                }
            }
        }
    }
}
