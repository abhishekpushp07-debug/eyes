package studio.app.book3

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.StudioApp
import studio.kernel.TitleId
import studio.ui.settings.panel.ReplyState
import kotlin.test.Test
import kotlin.test.assertSame

/** A question must not push the writer's answer off the screen before he has read it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class PanelStepsTest {
    private val steps = PanelSteps()
    private val one = PanelStep.Answers(TitleId("one"), ReplyState(emptyList()) {})
    private val two = PanelStep.Answers(TitleId("two"), ReplyState(emptyList()) {})

    private fun TestScope.bothAsk() {
        for (step in listOf(one, two)) backgroundScope.launch { steps.take { step } }
        testScheduler.runCurrent()
    }

    @Test
    fun twoWhoAskAreAnsweredOneAfterTheOther() =
        runTest {
            bothAsk()
            assertSame(one, steps.now.value)
            steps.done(one)
            testScheduler.runCurrent()
            assertSame(two, steps.now.value)
        }

    /** He taps twice, or the screen of the first one goes away late. */
    @Test
    fun aStepThatIsDoneTwiceTakesNoOtherAway() =
        runTest {
            bothAsk()
            steps.done(one)
            testScheduler.runCurrent()
            steps.done(one)
            assertSame(two, steps.now.value)
        }
}
