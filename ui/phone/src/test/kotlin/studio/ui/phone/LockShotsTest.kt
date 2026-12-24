package studio.ui.phone

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.lock.LOCK_DIM
import studio.ui.phone.lock.Unlock
import studio.ui.phone.lock.lockSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The fixtures span no notices, one notice, a grouped five and a count of four.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class LockShotsTest {
    @Test
    fun dateAndEndingActionRemainLegibleEvenOnAnAllWhiteWallpaper() {
        val brightest = Color.Black.copy(alpha = LOCK_DIM).compositeOver(Color.White)
        val contrast = (Color.White.luminance() + 0.05f) / (brightest.luminance() + 0.05f)
        assertTrue(contrast >= 4.5f)
    }

    @Test
    fun changingStackAndClockPreserveActionLabels() {
        val sample = mutableStateOf(lockSample(360L, emptyList()))
        val dark = mutableStateOf(false)
        val actions = mutableListOf<Unlock<String>>()
        withShell({ lockSurface(sample.value, lockStyle(dark.value), onUnlock = actions::add) }) { view ->
            for (night in listOf(false, true)) {
                dark.value = night
                for (counts in listOf(listOf(1), listOf(2, 1, 2), listOf(4), emptyList())) {
                    sample.value = lockSample(if (night) 1_422L else 360L, counts)
                    view.settleShell()
                    val nodes = view.shellNodes()
                    val labels = nodes.mapNotNull { it.noticeDescription() }
                    assertEquals(counts.size, labels.size, "counts=$counts ${nodes.map { it.config }}")
                    val text = nodes.flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
                    assertTrue(text.any { it.text == sample.value.clock })
                    if (counts.isNotEmpty()) {
                        val first = nodes.first { it.noticeDescription() != null }
                        assertTrue(first.config[SemanticsActions.OnClick].action?.invoke() == true)
                        assertEquals(Unlock.Open("context-0"), actions.last())
                    }
                }
            }
        }
    }
}
