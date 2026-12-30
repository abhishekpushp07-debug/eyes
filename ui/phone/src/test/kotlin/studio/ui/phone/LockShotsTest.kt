package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.lock.LOCK_DIM
import studio.ui.phone.lock.Unlock
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.lock.widgetSlot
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

    /** Twelve cards are more than the screen holds, so the first one stands as high as it can. */
    @Test
    fun theHeadTheWidgetsAndTheCardsKeepTheirDistanceAtEverySize() {
        val scale = mutableStateOf(1f)
        val cards = mutableStateOf(emptyList<Int>())
        val due = mutableStateOf(listOf("Due Friday"))
        val style = lockStyle(true)
        withShell({
            CompositionLocalProvider(LocalDensity provides Density(1f, scale.value)) {
                val lock = lockSample(540L, cards.value).copy(lockText = "Second day")
                lockSurface(lock, style, { widgetSlot(due, style.heading.date) }, onUnlock = {})
            }
        }) { view ->
            for (size in listOf(1f, 1.5f, 2f)) {
                for (count in listOf(0, 1, 12)) {
                    scale.value = size
                    cards.value = List(count) { 1 }
                    view.resizeShell(360, 640)
                    // Cards that are gone fade out first.
                    view.settleShell(60)
                    val nodes = view.shellNodes()
                    val head = nodes.single { it.says("Second day") }.boundsInRoot
                    val widget = nodes.single { it.says("Due Friday") }.boundsInRoot
                    val card = nodes.firstOrNull { it.noticeDescription() != null }?.boundsInRoot
                    val hint = "$count at $size: $head, $widget, $card"
                    assertEquals(if (card == null) 612f else card.top - 8f, widget.bottom, hint)
                    if (count == 12) assertEquals(8f, widget.top - head.bottom, hint)
                }
            }
        }
    }
}
