package studio.ui.testkit.audit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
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
internal class MountedTargetContextTest {
    @Test
    fun aShortTargetKeepsItsOwnerScrollClipAndNearestActionableAncestor() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            val nested = ComposeView(owner.get())
            nested.mountTarget()
            view.setContent {
                Column {
                    Box(Modifier.size(TARGET.dp).semantics { onClick(label = OUTER) { true } })
                    AndroidView(factory = { nested }, modifier = Modifier.size(PANEL.dp))
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            val spec = MeasureSpec.makeMeasureSpec(WINDOW, MeasureSpec.EXACTLY)
            view.measure(spec, spec)
            view.layout(ZERO, ZERO, WINDOW, WINDOW)
            val audit = JourneyAudit(emptySet(), view.resources.configuration.fontScale)
            val targets = mutableListOf<String>()
            val contexts = mutableListOf<String>()
            audit.reportTarget = { targets.add(it) }
            audit.reportTargetContext = { contexts.add(it) }
            audit.observe(STAGE, nested, dark = false)
            audit.observe(STAGE, view, dark = false)
            val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
            nested.checkReports(targets, contexts, checkNotNull(failure.message))
        }
    }

    // This viewport advertises its scroll range without clipping the child's own semantics bounds.
    private fun ComposeView.mountTarget() {
        setContent {
            val parent = Modifier.size(TARGET.dp).semantics { onClick(label = PARENT) { true } }
            val scroll =
                Modifier.size(TARGET.dp, SLICE.dp).semantics {
                    verticalScrollAxisRange = ScrollAxisRange(value = { ZERO.toFloat() }, maxValue = { SLICE })
                }
            val child =
                Modifier.requiredSize(TARGET.dp).scale(HALF, FULL).semantics {
                    onLongClick(label = HOLD) { true }
                    customActions =
                        listOf(
                            CustomAccessibilityAction(LEFT) { true },
                            CustomAccessibilityAction(RIGHT) { true },
                        )
                }
            Box {
                Box(parent, contentAlignment = Alignment.Center) {
                    Box(scroll) { Box(child) }
                }
            }
        }
    }

    private fun ComposeView.checkReports(
        targets: List<String>,
        contexts: List<String>,
        issue: String,
    ) {
        val owner = getChildAt(ZERO) as RootForTest
        val nodes = owner.semanticsOwner.getAllSemanticsNodes(true)
        val parent = nodes.single { it.config.getOrNull(SemanticsActions.OnClick)?.label == PARENT }
        val viewport = nodes.single { SemanticsProperties.VerticalScrollAxisRange in it.config }
        val child = nodes.single { it.config.getOrNull(SemanticsActions.OnLongClick)?.label == HOLD }
        val tag = "control${child.id}"
        val layout = Rect(child.positionInRoot, child.size.toSize())
        val visible = child.boundsInRoot
        val clip = visible.intersect(viewport.boundsInRoot)
        assertTrue(child.boundsInWindow.top > visible.top)
        assertEquals(TARGET, visible.height)
        assertEquals(SLICE, clip.height)
        assertEquals(TARGET * HALF, child.touchBoundsInRoot.width)
        assertTrue("$tag target " in issue.lines().single())
        val scale = resources.configuration.fontScale
        val original =
            "layout${layout.dpFields()} visible${visible.dpFields()} " +
                "touch${child.touchBoundsInRoot.dpFields()} " +
                "viewport${viewport.boundsInRoot.dpFields()} focused=false placed=true"
        val first = "$tag root=0 observation=1 scale=$scale"
        val second = "$tag root=1 observation=2 scale=$scale"
        assertEquals(listOf("target=$first $original", "target=$second $original"), targets)
        val context =
            "placed=true host=true root.dp=0.0,0.0,$PANEL,$PANEL clip${clip.dpFields()} " +
                "tap=false hold=true custom=2 parent=${parent.id}"
        assertEquals(
            listOf(
                "targetContext=$first $context",
                "targetContext=$second $context",
            ),
            contexts,
        )
    }

    private fun Rect.dpFields(): String = ".dp=$left,$top,$width,$height"

    private companion object {
        const val WINDOW = 256
        const val PANEL = 96f
        const val TARGET = 48f
        const val SLICE = 24f
        const val ZERO = 0
        const val HALF = 0.5f
        const val FULL = 1f
        const val STAGE = "StageCanary"
        const val OUTER = "OuterCanary"
        const val PARENT = "ParentCanary"
        const val HOLD = "HoldCanary"
        const val LEFT = "LeftCanary"
        const val RIGHT = "RightCanary"
    }
}
