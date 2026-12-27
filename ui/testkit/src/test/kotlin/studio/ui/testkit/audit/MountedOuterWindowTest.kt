package studio.ui.testkit.audit

import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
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
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class MountedOuterWindowTest {
    @Test
    fun onePixelShortFailsOnlyTheClippedSibling() = mounted(SHORT, expected = SHORT_HIT)

    @Test
    fun exactlyFortyEightPixelsRemainReachable() = mounted(FIT)

    @Test
    fun anExtraPixelRemainsReachable() = mounted(EXTRA)

    @Test
    fun aScaledSlotAtTheMinimumPasses() = mounted(TOP, EXACT_SCALE)

    @Test
    fun aScaledSlotBelowTheMinimumFails() = mounted(TOP, HALF, HALF_HIT)

    @Test
    fun parentMayBeTallEnoughWhileAChildIsShort() = mounted(TOP.inc(), expected = CHILD_HIT, height = TOP)

    @Test
    fun clipIsAppliedAfterScaling() = mounted(SCALED_CUT, EXACT_SCALE, SCALED_HIT)

    @Test
    fun translatedAndroidChildIsClippedByItsHost() = mounted(TOP, expected = SHIFTED_HIT, shifted = true)

    private fun mounted(
        cut: Int,
        scale: Float = FULL,
        expected: Rect? = null,
        height: Int = CARD,
        shifted: Boolean = false,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val outer = ComposeView(owner.get())
            owner.get().setContentView(outer)
            val nested = ComposeView(owner.get())
            val host =
                if (shifted) {
                    nested.translationY = -SHIFT
                    FrameLayout(owner.get()).apply { addView(nested) }
                } else {
                    nested
                }
            nested.setContent {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.size(WIDTH.dp, height.dp).clickable(onClickLabel = TARGET) {})
                }
            }
            outer.mountCards(host, cut, scale)
            shadowOf(Looper.getMainLooper()).idle()
            outer.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            outer.layout(ZERO, ZERO, WIDTH, HEIGHT)
            outer.checkAudit(nested, expected, Rect(ORIGIN, ORIGIN, WIDTH.toFloat(), height.toFloat()))
        }
    }

    private fun ComposeView.mountCards(
        host: View,
        cut: Int,
        scale: Float,
    ) {
        val sibling = ComposeView(context)
        sibling.setContent { Box(Modifier.fillMaxSize().clickable(onClickLabel = OTHER) {}) }
        setContent {
            Box {
                Box(Modifier.size(WIDTH.dp, TOP.dp).clickable(onClickLabel = HEADER) {})
                // Both roots stay 412 by 64. Only one is inside the moving clip and scale.
                val card = Modifier.size(WIDTH.dp, CARD.dp)
                Box(Modifier.padding(top = cut.dp).clipToBounds()) {
                    Box(Modifier.offset(y = (TOP - cut).dp).then(card).scale(FULL, scale)) {
                        AndroidView(factory = { host }, modifier = Modifier.fillMaxSize())
                    }
                }
                Box(Modifier.offset(y = BOTTOM.dp)) {
                    AndroidView(factory = { sibling }, modifier = card)
                }
            }
        }
    }

    private fun ComposeView.checkAudit(
        nested: ComposeView,
        expected: Rect?,
        area: Rect,
    ) {
        val nodes = (nested.getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
        val button = nodes.single { it.config.getOrNull(SemanticsActions.OnClick)?.label == TARGET }
        assertEquals(area, button.boundsInRoot)
        assertEquals(area, button.touchBoundsInRoot)
        val audit = JourneyAudit(emptySet(), resources.configuration.fontScale)
        val targets = mutableListOf<String>()
        val windows = mutableListOf<String>()
        audit.reportTarget = { targets.add(it) }
        audit.reportTargetWindow = { windows.add(it) }
        audit.observe("synthetic", this, dark = true)
        if (expected == null) {
            audit.verify(emptyMap())
            assertTrue(targets.isEmpty() && windows.isEmpty())
            return
        }
        val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
        val tag = "control${button.id}"
        assertTrue("$tag target " in checkNotNull(failure.message).lines().single())
        val scale = resources.configuration.fontScale
        val identity = "$tag root=1 observation=1 scale=$scale"
        val raw = area.fields()
        assertEquals(
            "target=$identity layout.dp=$raw visible.dp=$raw touch.dp=$raw " +
                "viewport.dp=none focused=false placed=true",
            targets.single(),
        )
        val origin =
            (getChildAt(ZERO) as RootForTest)
                .semanticsOwner
                .rootSemanticsNode
                .boundsInWindow
                .topLeft
        val window = windows.single()
        assertTrue(window.startsWith("targetWindow=$identity "), window)
        assertTrue(window.endsWith(" hit.dp=${expected.translate(origin).fields()}"), window)
    }

    private fun Rect.fields() = "$left,$top,$width,$height"

    private companion object {
        const val ZERO = 0
        const val ORIGIN = 0f
        const val TOP = 48
        const val CARD = 64
        const val BOTTOM = TOP + CARD
        const val WIDTH = 412
        const val HEIGHT = 915
        const val SHORT = 65
        const val FIT = 64
        const val EXTRA = 63
        const val FULL = 1f
        const val EXACT_SCALE = 0.75f
        const val HALF = 0.5f
        const val TARGET = "NestedCanary"
        const val OTHER = "SiblingCanary"
        const val HEADER = "HeaderCanary"
        const val SHIFT = 17f
        const val SCALED_CUT = 57
        const val SCALED_BOTTOM = 104f
        val SHIFTED_HIT = Rect(ORIGIN, TOP.toFloat(), WIDTH.toFloat(), BOTTOM - SHIFT)
        val CHILD_HIT = Rect(ORIGIN, TOP.inc().toFloat(), WIDTH.toFloat(), (TOP + TOP).toFloat())
        val SCALED_HIT = Rect(ORIGIN, SCALED_CUT.toFloat(), WIDTH.toFloat(), SCALED_BOTTOM)
        val SHORT_HIT = Rect(ORIGIN, SHORT.toFloat(), WIDTH.toFloat(), BOTTOM.toFloat())
        val HALF_HIT = Rect(ORIGIN, FIT.toFloat(), WIDTH.toFloat(), FIT + CARD * HALF)
    }
}
