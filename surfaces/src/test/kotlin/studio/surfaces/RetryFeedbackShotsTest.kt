package studio.surfaces

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RetryFeedbackShotsTest {
    @Test
    fun hintLinkAppearsAfterTheSecondAttemptWithoutChoosingTheLastRow() {
        val small = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT)
        for (dark in listOf(false, true)) {
            renderDecisionShot("retry-first", dark, tried = FIRST, config = small)
            renderDecisionShot("retry-last-option", dark, tried = SECOND, config = small)
        }
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
    }
}
