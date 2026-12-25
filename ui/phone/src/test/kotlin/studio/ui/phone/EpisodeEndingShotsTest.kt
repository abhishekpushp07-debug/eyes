package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorState
import studio.ui.kit.StudioTheme
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.EndingTiming
import studio.ui.phone.lock.EpisodeEnding
import studio.ui.phone.lock.beginEnding
import studio.ui.phone.lock.endingSurface
import studio.ui.phone.notify.Arrival
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.engine.director.EpisodeEnding as FinalMessage

// Fixed story-independent timing samples.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EpisodeEndingShotsTest {
    private val message =
        "Please take the side entrance when you get here. The porch light is out, but the door is open. " +
            "I left the folder beside the blue lamp. Meet me by the station at seven PM."

    private fun finalNotice(text: String): EpisodeEnding<Unit> {
        val director = DirectorState(ending = FinalMessage("Jo Carter: $text"))
        val start = director.beginEnding(0L, sleepSample, "Alerts", arrivalTime(1422L), arrivalTitle)
        return checkNotNull(start).state.copy(stage = EndingStage.CONTINUE)
    }

    @Test
    fun completeFinalMessageAtLargeType() {
        assertEquals(170, message.length)
        val display = ShotConfig.PhoneSmall.copy(dark = true, fontScale = ShotConfig.LARGE_FONT)
        val state = finalNotice(message)
        Shot.capture("notice-ending-long", display) {
            StudioTheme(arrivalTitle.manifest.phone, dark = display.dark) {
                endingSurface(state, arrivalTheme().ending, "1 · After hours · Continue", {}) {}
            }
        }
    }

    @Test
    fun scrollingReachesTheLastLineAndContinueAtLargeType() {
        val state = finalNotice(message.repeat(3))
        withShell({
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.3f)) {
                StudioTheme(arrivalTitle.manifest.phone) {
                    endingSurface(state, arrivalTheme().ending, "Continue", {}) {}
                }
            }
        }) { view ->
            view.resizeShell(360, 640)
            assertTrue("23:42" in view.shellText())
            val nodes = view.shellNodes()
            val scroll = nodes.single { SemanticsActions.ScrollBy in it.config }
            val range = scroll.config[SemanticsProperties.VerticalScrollAxisRange]
            assertTrue(range.maxValue() > 0f)
            assertTrue(scroll.config[SemanticsActions.ScrollBy].action?.invoke(0f, range.maxValue()) == true)
            view.settleShell(80)
            val visible = view.shellNodes()
            val card = visible.single { it.noticeDescription()?.startsWith("Jo Carter, ") == true }
            val action = visible.single { SemanticsActions.OnClick in it.config }
            assertTrue(action.boundsInRoot.height >= 48f)
            assertTrue(card.boundsInRoot.bottom <= action.boundsInRoot.top)
            assertEquals(range.maxValue(), range.value())
        }
    }

    @Test
    fun finalLineHasNoTapTargetAndContinueAppearsAlone() {
        val row = Arrival(8L, "final", "A", "Last")
        val ending = EpisodeEnding(row, EndingTiming(0L, 350L, 200L), EndingStage.HELD)
        val state = mutableStateOf(ending)
        val label = "3 · A very long episode title that wraps on a narrow phone · Continue"
        var returned = false
        withShell({
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.3f)) {
                endingSurface(state.value, lockStyle(true), label, {}) { returned = true }
            }
        }) { view ->
            view.resizeShell(360, 640)
            val held = view.shellNodes()
            val bounds = held.single { it.noticeDescription()?.contains("Last") == true }.boundsInRoot
            assertTrue(label !in view.shellText())
            assertTrue(held.none { it.config.getOrNull(SemanticsActions.OnClick) != null })
            state.value = ending.advance(2_500L).state
            view.settleShell()
            val ready = view.shellNodes()
            assertEquals(bounds, ready.single { it.noticeDescription()?.contains("Last") == true }.boundsInRoot)
            assertTrue(label in view.shellText())
            val button = ready.single { it.config.getOrNull(SemanticsActions.OnClick) != null }
            assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertTrue(returned)
        }
    }
}
