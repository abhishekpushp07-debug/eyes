package studio.apps.evidence

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.picker.EvidencePicker
import studio.apps.evidence.picker.PickerLayer
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.DurationUnit
import kotlin.time.measureTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PickerFrameTest {
    @Test
    fun measureSixtyPinsFromPreparedOwnerToFirstLayout() {
        var owner by mutableStateOf<EvidencePicker?>(null)
        var open by mutableStateOf(false)
        val samples = mutableListOf<Double>()
        var mounts = ROOT
        withShell({
            StudioTheme(reduceMotion = true) {
                PickerLayer(owner, open, dismiss = {}) {
                    DisposableEffect(Unit) {
                        mounts++
                        onDispose { }
                    }
                }
            }
        }) { view ->
            repeat(WARMUP + RUNS) { iteration ->
                owner = pickerFixture()
                view.settleShell()
                view.requireHidden()
                val duration =
                    measureTime {
                        open = true
                        view.settleShell(FRAME)
                        (view.getChildAt(ROOT) as RootForTest).measureAndLayoutForTest()
                    }.toDouble(DurationUnit.MILLISECONDS)
                view.requireCount(PIN_COUNT)
                if (iteration >= WARMUP) samples.add(duration)
                open = false
                owner = null
                view.settleShell()
            }
        }
        assertEquals(FRAME, mounts)
        val median = samples.sorted()[RUNS / HALF]
        kotlin.io.print("First layout samples in ms $samples, median $median\n")
        assertTrue(median < FRAME_MS, "First picker layout median $median ms exceeds $FRAME_MS ms")
    }

    private fun ComposeView.requireHidden() {
        assertTrue(
            shellNodes().none {
                it.config.contains(SemanticsProperties.EditableText) ||
                    it.config.contains(SemanticsProperties.Text) ||
                    it.config.contains(SemanticsProperties.ContentDescription)
            },
        )
    }

    private fun ComposeView.requireCount(count: Int) {
        val label = Lexicons.defaults.text(LexKeys.EVIDENCE_PICKER_COUNT, "count" to count.toString())
        val rendered =
            shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
        assertTrue(label in rendered)
    }

    private companion object {
        const val FRAME = 1
        const val ROOT = 0
        const val WARMUP = 3
        const val RUNS = 9
        const val HALF = 2
        const val FRAME_MS = 16
    }
}
