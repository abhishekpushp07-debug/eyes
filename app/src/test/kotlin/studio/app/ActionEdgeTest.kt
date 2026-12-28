package studio.app

import android.app.Application
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class, qualifiers = "w412dp-h915dp-mdpi")
internal class ActionEdgeTest {
    @Test
    fun customSourceAndNestedGesturesRemainDistinct() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val view = ComposeView(activity)
            view.setContent {
                Box(Modifier.semantics(mergeDescendants = true) {}) {
                    Box(
                        Modifier.size(SIDE).semantics {
                            customActions = listOf(CustomAccessibilityAction("private label") { error("invoked") })
                        },
                    )
                    Box(
                        Modifier.size(SIDE).semantics(mergeDescendants = true) {
                            onClick { error("invoked") }
                            onLongClick { error("invoked") }
                        },
                    )
                }
            }
            activity.setContentView(view)
            val spec = View.MeasureSpec.makeMeasureSpec(SIZE, View.MeasureSpec.EXACTLY)
            view.measure(spec, spec)
            view.layout(FIRST, FIRST, SIZE, SIZE)
            val host = view.getChildAt(FIRST) as RootForTest
            host.measureAndLayoutForTest()
            checkEdges(host.semanticsOwner)
        }
    }

    private fun checkEdges(tree: SemanticsOwner) {
        val raw = tree.getAllSemanticsNodes(false).associateBy { it.id }
        val source = raw.values.single { SemanticsActions.CustomActions in it.config }
        val merged = tree.getAllSemanticsNodes(true)
        val parent = merged.single { SemanticsActions.CustomActions in it.config }
        val child = merged.single { SemanticsActions.OnClick in it.config }
        check(source.parent?.id == parent.id && parent.id != source.id)
        val records = mutableListOf<String>()
        tree.reportEdges(FIRST, SCALE, STEP, { error("unexpected lookup") }, records::add)
        val custom = records.single { it.startsWith("actionEdge=${parent.id} $KEY ") }
        val gestures = records.single { it.startsWith("actionEdge=${child.id} $KEY ") }
        check(custom.endsWith("tap=-1 hold=-1 custom=${source.id}"))
        check(gestures.startsWith("actionEdge=${child.id} $KEY merged=${parent.id} raw=${parent.id}"))
        check(gestures.endsWith("tap=${child.id} hold=${child.id} custom=-1"))
        check("private label" !in custom)
    }

    private companion object {
        const val FIRST = 0
        const val SIZE = 128
        const val SCALE = 1.3f
        const val STEP = 55
        const val KEY = "root=0 scale=1.3 observation=55"
        const val SIDE_DP = 48
        val SIDE = SIDE_DP.dp
    }
}
