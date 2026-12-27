package studio.ui.testkit.audit

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class MountedInnerWindowTest {
    private data class Crop(
        val height: Int,
        val shift: Int,
        val reachable: Int,
        val clipChildren: Boolean = true,
        val scroll: Int = ZERO,
    ) {
        val origin = shift - scroll
        val start = TOP + maxOf(ZERO, origin)
        val end = start + reachable
    }

    private data class Reading(
        val taps: List<Int>,
        val hit: Rect?,
        val issue: String?,
        val targets: List<String>,
        val windows: List<String>,
    )

    @Test
    fun intermediateParentsLimitDispatchEvenWhenTheyAllowDrawingOutside() {
        val samples = CROPS.map { crop -> mounted(crop) }
        assertEquals(samples.map { it.first.taps }, samples.map { it.second.taps })
        assertEquals(samples.map { it.first.hit }, samples.map { it.second.hit })
        assertEquals(samples.map { it.first }, samples.map { it.second })
    }

    private fun mounted(crop: Crop): Pair<Reading, Reading> =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            var clicks = ZERO
            val child = ComposeView(owner.get())
            child.setContent { Box(Modifier.fillMaxSize().clickable(onClickLabel = BUTTON) { clicks++ }) }
            val middle =
                FrameLayout(owner.get()).apply {
                    clipChildren = crop.clipChildren
                    translationY = crop.shift.toFloat()
                    addView(child, WIDTH, CARD)
                }
            val host = FrameLayout(owner.get()).apply { addView(middle, WIDTH, crop.height) }
            view.setContent {
                Column {
                    Box(Modifier.size(WIDTH.dp, TOP.dp).clickable(onClickLabel = HEADER) {})
                    AndroidView(factory = { host }, modifier = Modifier.size(WIDTH.dp, CARD.dp))
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, WIDTH, HEIGHT)
            host.scrollTo(ZERO, crop.scroll)
            val root = child.getChildAt(ZERO) as RootForTest
            val expected = view.expected(crop, root)
            val actual = view.measureTarget(root)
            val taps =
                listOf(crop.start.dec(), crop.start, crop.end.dec(), crop.end).map { y ->
                    val before = clicks
                    view.tap(y)
                    clicks - before
                }
            expected to actual.copy(taps = taps)
        }

    private fun ComposeView.tap(y: Int) {
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, CENTER, y.toFloat(), ZERO)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun RootForTest.button() =
        semanticsOwner.getAllSemanticsNodes(true).single {
            it.config.getOrNull(SemanticsActions.OnClick)?.label == BUTTON
        }

    private fun ComposeView.measureTarget(child: RootForTest): Reading {
        val audit = JourneyAudit(emptySet(), resources.configuration.fontScale)
        val targets = mutableListOf<String>()
        val windows = mutableListOf<String>()
        audit.reportTarget = { targets.add(it) }
        audit.reportTargetWindow = { windows.add(it) }
        audit.observe(STAGE, this, dark = true)
        val root = child.semanticsOwner.rootSemanticsNode.boundsInRoot
        val button = child.button()
        val touch = button.touchBoundsInRoot
        assertEquals(RAW, root)
        assertEquals(RAW, button.boundsInRoot)
        assertEquals(RAW, touch)
        val hit = child.outerWindow()?.relativeHit(touch, root)
        val issue =
            try {
                audit.verify(emptyMap())
                null
            } catch (failure: IllegalStateException) {
                checkNotNull(failure.message)
            }
        return Reading(emptyList(), hit, issue, targets, windows)
    }

    private fun ComposeView.expected(
        crop: Crop,
        child: RootForTest,
    ): Reading {
        val top = (crop.start - TOP - crop.origin).toFloat()
        val hit = if (crop.reachable == ZERO) Rect.Zero else Rect(ORIGIN, top, WIDTH.toFloat(), top + crop.reachable)
        if (crop.reachable >= MINIMUM) return Reading(TAPS, hit, null, emptyList(), emptyList())
        val tag = "control${child.button().id}"
        val scale = resources.configuration.fontScale
        val issue = "$STAGE dark=true scale=$scale $tag target $tag.dp=${hit.fields()}"
        val identity = "$tag root=1 observation=1 scale=$scale"
        val raw = RAW.fields()
        val target =
            "target=$identity layout.dp=$raw visible.dp=$raw touch.dp=$raw " +
                "viewport.dp=none focused=false placed=true"
        val outer = getChildAt(ZERO) as RootForTest
        val start = outer.semanticsOwner.rootSemanticsNode.boundsInWindow.topLeft
        val slot = start + Offset(ORIGIN, TOP.toFloat())
        val owner = slot + Offset(ORIGIN, crop.origin.toFloat())
        val area = RAW.translate(owner).fields()
        val actual = if (hit.isEmpty) Rect.Zero else hit.translate(owner)
        val taps = if (hit.isEmpty) TAPS.map { ZERO } else TAPS
        val window =
            "targetWindow=$identity owner.dp=$area slot.dp=${RAW.translate(slot).fields()} " +
                "paint.dp=$area touch.dp=$area hit.dp=${actual.fields()}"
        return Reading(taps, hit, issue, listOf(target), listOf(window))
    }

    private fun Rect.fields() = "$left,$top,$width,$height"

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val ORIGIN = 0f
        const val WIDTH = 412
        const val HEIGHT = 915
        const val CENTER = 206f
        const val TOP = 48
        const val CARD = 64
        const val SHORT = 47
        const val MINIMUM = 48
        const val EXTRA = 49
        const val INSET = 8
        const val OVERFLOW = 9
        const val EDGE = CARD - MINIMUM
        const val BUTTON = "NestedCanary"
        const val HEADER = "HeaderCanary"
        const val STAGE = "InnerCanary"
        val TAPS = listOf(ZERO, ONE, ONE, ZERO)
        val RAW = Rect(ORIGIN, ORIGIN, WIDTH.toFloat(), CARD.toFloat())
        val CROPS =
            listOf(
                Crop(SHORT, ZERO, SHORT),
                Crop(MINIMUM, ZERO, MINIMUM),
                Crop(EXTRA, ZERO, EXTRA),
                Crop(MINIMUM, INSET, MINIMUM),
                Crop(MINIMUM, -ONE, SHORT),
                Crop(EXTRA, -ONE, MINIMUM),
                Crop(EXTRA, EDGE, MINIMUM),
                Crop(EXTRA, EDGE + ONE, SHORT),
                Crop(SHORT, OVERFLOW, SHORT, clipChildren = false),
                Crop(MINIMUM, OVERFLOW, MINIMUM, clipChildren = false),
                Crop(MINIMUM, ZERO, SHORT, scroll = ONE),
                Crop(MINIMUM, CARD, ZERO),
            )
    }
}
