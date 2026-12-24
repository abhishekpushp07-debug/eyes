package studio.surfaces

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.chat.info.groupInfoArtifact
import studio.engine.vm.Input
import studio.kernel.StoryDate
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.surfaces.clock.ClockAction
import studio.surfaces.clock.ClockAnswers
import studio.surfaces.clock.ClockStyle
import studio.surfaces.clock.clockPanel
import studio.surfaces.search.TimeControls
import studio.surfaces.search.TimeSearch
import studio.surfaces.search.TimeStrip
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ToolSemanticsTest {
    private val frames = ViewFrames()

    @Test
    fun resultAnnouncementsCoalesceBurstsIncludingZeroAndDisappearOnClear() {
        val count = mutableStateOf<Int?>(THREE)
        var first = ""
        var zero = ""
        inspectNodes(WIDTH, {
            first = Studio.lexicon.text(LexKeys.SEARCH_COUNT, "count" to THREE.toString())
            zero = Studio.lexicon.text(LexKeys.SEARCH_COUNT, "count" to ZERO.toString())
            resultCount(count.value)
        }) { view, _ ->
            val region = checkNotNull(view.announcement())
            check(region.second == first)
            count.value = TWO
            check(view.announcement() == region)
            count.value = ZERO
            check(view.announcement() == region)
            check(view.announcement(SECOND_MS) == (region.first to zero))
            count.value = null
            check(view.announcement() == null)
        }
    }

    private fun ComposeView.announcement(wait: Long = FRAME_MS * FOUR): Pair<Int, String>? {
        frames.advance(wait)
        val live =
            measuredNodes().filter {
                it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite
            }
        if (live.isEmpty()) return null
        val node = live.single()
        return node.id to node.config[SemanticsProperties.ContentDescription].single()
    }

    @Test
    fun selectAnIntervalThroughOnlyCustomActions() {
        val interval = Target.Time(FROM, TO)
        ClockFixture(interval).use { run ->
            run.uncover()
            val page = checkNotNull(run.open(run.file(LOG), ClockAnswers(intervals = true)))
            val plain = TextStyle.Default
            val style = ClockStyle(plain, plain, plain, "Choose time", "min")
            inspect({ clockPanel(ClockAction(page), style, Modifier.fillMaxSize()) }) { rows ->
                val controls = rows.filter { it.any { action -> action.label == "Select as start" } }
                check(controls.size == TWO)
                check(controls.first().single { it.label == "Select as start" }.action())
                check(controls.last().single { it.label == "Select as end" }.action())
                run.assertOnly(Input.Submit(ZERO, interval))
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    fun smallClockCanScrollToAndSubmitItsLastDeductionAtLargeType() {
        val small = ShotConfig.PhoneSmall
        ClockFixture().use { run ->
            val page = checkNotNull(run.open(run.info))
            val action = ClockAction(page)
            val content: @Composable () -> Unit = {
                CompositionLocalProvider(LocalDensity provides Density(ONE.toFloat(), ShotConfig.LARGE_FONT)) {
                    val style =
                        ClockStyle(
                            Studio.type.title.copy(color = Studio.colors.onSurfaceHigh),
                            Studio.type.body.copy(color = Studio.colors.onSurfaceMedium),
                            Studio.type.label.copy(color = Studio.colors.accent),
                            Studio.lexicon.text(LexKeys.CLOCK_CHOOSE),
                            Studio.lexicon.text(LexKeys.CLOCK_MINUTES),
                        )
                    val panel = Modifier.fillMaxSize().padding(Studio.dimens.space12)
                    clockPanel(action, style, panel, groupInfoArtifact(run.cast))
                }
            }
            inspectNodes(small.widthDp, content, small.heightDp) { view, nodes ->
                // The installed group renderer is one item below the prompt.
                val last = TWO + checkNotNull(action.question).options.lastIndex
                val before = view.scrollToDeduction(nodes, last).boundsInRoot.bottom
                view.drag(Offset(AXIS_EDGE, view.height - DOT_BOTTOM), ZERO.toFloat())
                check(action.first == page.dots.first() && run.inputs.isEmpty())
                // Wait for the selected row preview to resize the list before requesting the next scroll.
                frames.advance(FRAME_MS)
                val answer = view.scrollToDeduction(view.measuredNodes(), last)
                check(answer.boundsInRoot.bottom < before)
                view.submitVisibleDeduction(small, answer)
                run.assertOnly(Input.Choose(ZERO, TWO))
            }
        }
    }

    private fun ComposeView.submitVisibleDeduction(
        small: ShotConfig,
        answer: SemanticsNode,
    ) {
        val bounds = answer.boundsInRoot
        val measurement =
            "clock_last viewport=${width}x$height top=${bounds.top} bottom=${bounds.bottom} height=${bounds.height}"
        check(width == small.widthDp && height == small.heightDp) { measurement }
        check(bounds.height >= TOUCH && bounds.bottom <= small.heightDp - AXIS_HEIGHT) { measurement }
        val submit = checkNotNull(answer.config[SemanticsActions.OnClick].action)
        check(submit())
    }

    @Test
    fun bothHandlesOfferFourMinuteAdjustments() {
        val day = StoryDate(YEAR, ONE, ONE)
        val window = TimeSearch(day)
        val controls = TimeControls(setOf(day), { _, _ -> ZERO }, {}, { it.name }, { it.toString() })
        inspect({ TimeStrip(window, controls) }) { rows ->
            val handles = rows.filter { it.size == FOUR }
            check(handles.size == TWO)
            check(
                handles.all { actions ->
                    actions.map { it.label }.toSet() ==
                        setOf("-10 min", "-1 min", "+1 min", "+10 min")
                },
            )
        }
    }

    @Test
    fun separatedTouchLanesCanChangeEitherEndOfACollapsedOrQuarterHourWindow() {
        for (width in listOf(WIDTH, SMALL)) {
            for (duration in listOf(ZERO, QUARTER_HOUR)) {
                checkHandles(width, duration)
            }
        }
    }

    private fun checkHandles(
        width: Int,
        duration: Int,
    ) {
        val day = StoryDate(YEAR, ONE, ONE)
        val range = TimeSearch(day, EVENING, EVENING + duration)
        var selected = range
        val controls = TimeControls(setOf(day), { _, _ -> ZERO }, { selected = it }, { it.name }, { it.toString() })
        inspectNodes(width, { TimeStrip(range, controls) }) { view, nodes ->
            val handles =
                nodes
                    .filter { it.config.getOrNull(SemanticsActions.SetProgress) != null }
                    .map { it.boundsInRoot }
                    .sortedBy { it.top }
            check(handles.size == TWO && handles.first().bottom <= handles.last().top)
            check(handles.all { it.width >= TOUCH && it.height >= TOUCH })
            view.drag(handles.first().center, -STEP)
            check(selected.start < range.start && selected.end == range.end)
            selected = range
            view.drag(handles.last().center, STEP)
            check(selected.start == range.start && selected.end > range.end)
        }
    }

    /** ScrollToIndex animates. Judge the final hit area only once the list has reached its end. */
    private fun ComposeView.scrollToDeduction(
        visible: List<SemanticsNode>,
        index: Int,
    ): SemanticsNode {
        val scroll = visible.mapNotNull { it.config.getOrNull(SemanticsActions.ScrollToIndex)?.action }.single()
        check(scroll(index))
        repeat(SCROLL_FRAMES) {
            frames.advance(FRAME_MS)
            val nodes = measuredNodes()
            val range = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }.single()
            if (range.value() >= range.maxValue()) {
                return nodes.single { node ->
                    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Neither shift" } == true
                }
            }
        }
        error("The clock list did not reach its final deduction")
    }

    private fun ComposeView.drag(
        point: Offset,
        step: Float,
    ) {
        val start = SystemClock.uptimeMillis()
        val events =
            listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)
        for ((i, action) in events.withIndex()) {
            val touch = MotionEvent.obtain(start, start + i * FRAME_MS, action, point.x + i * step, point.y, ZERO)
            try {
                dispatchTouchEvent(touch)
            } finally {
                touch.recycle()
            }
        }
    }

    private fun inspect(
        content: @Composable () -> Unit,
        verify: (List<List<CustomAccessibilityAction>>) -> Unit,
    ) {
        inspectNodes(WIDTH, content) { _, nodes ->
            verify(nodes.mapNotNull { it.config.getOrNull(SemanticsActions.CustomActions) })
        }
    }

    private fun inspectNodes(
        width: Int,
        content: @Composable () -> Unit,
        height: Int = HEIGHT,
        verify: (ComposeView, List<SemanticsNode>) -> Unit,
    ) {
        frames.mount { view ->
            // Keep the test viewport through the Activity's next layout after accessibility scrolling.
            view.layoutParams =
                view.layoutParams.also {
                    it.width = width
                    it.height = height
                }
            view.setContent { StudioTheme(dark = false) { content() } }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, width, height)
            verify(view, view.measuredNodes())
        }
    }

    private fun ComposeView.measuredNodes(): List<SemanticsNode> {
        val root = getChildAt(ZERO) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private companion object {
        const val EVENING = 1_080
        const val QUARTER_HOUR = 15
        const val SMALL = 320

        // Include the 12 dp content inset at both the left and bottom of the clock plugin.
        const val AXIS_HEIGHT = 144
        const val AXIS_EDGE = 36f
        const val DOT_BOTTOM = 102f
        const val TOUCH = 48f
        const val STEP = 18f
        const val FRAME_MS = 16L
        const val SECOND_MS = 1_000L
        const val SCROLL_FRAMES = 60
        const val YEAR = 2024
        const val WIDTH = 412
        const val HEIGHT = 915
    }
}
