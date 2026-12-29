package studio.surfaces

import android.os.Handler
import android.os.Looper
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.semantics.SemanticsActions as Actions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties as Props
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.android.asCoroutineDispatcher
import org.junit.Assert.*
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

internal abstract class MountedSemantics {
    private lateinit var view: ComposeView
    private lateinit var clock: BroadcastFrameClock
    private var nanos = 0L
    private val root get() = view.getChildAt(0) as RootForTest

    protected fun mount(content: @Composable () -> Unit, check: () -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            view = ComposeView(activity.get())
            // Robolectric replaces the main looper between tests. Keep frame delivery local to this mount.
            clock = BroadcastFrameClock()
            val main = Handler(Looper.getMainLooper()).asCoroutineDispatcher().immediate
            val recomposer = view.createLifecycleAwareWindowRecomposer(
                main + clock, activity.get().lifecycle,
            )
            view.setParentCompositionContext(recomposer)
            activity.get().setContentView(view, LayoutParams(800, 1600))
            view.setContent(content)
            frame()
            check()
        }
    }

    protected fun frame() {
        // The first frame can attach the reader. Its published page is applied on the next.
        repeat(2) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
            nanos += 16_000_000
            clock.sendFrame(nanos)
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(800, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(1600, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 800, 1600)
            root.measureAndLayoutForTest()
        }
    }

    protected fun nodes() = buildList {
        fun visit(node: SemanticsNode) {
            add(node.config)
            node.children.forEach(::visit)
        }
        visit(root.semanticsOwner.rootSemanticsNode)
    }

    protected val SemanticsConfiguration.label get() = getOrNull(Props.ContentDescription)?.single()
    protected fun row(name: String) = nodes().single { it.label == name }
    protected fun click(name: String) = requireNotNull(row(name)[Actions.OnClick].action)
    protected fun action(name: String, label: String) =
        row(name)[Actions.CustomActions].single { it.label == label }.action
    protected fun radio(name: String, column: Int) =
        requireNotNull(nodes().filter { it.label == name }[column][Actions.OnClick].action)
    protected fun press(activate: () -> Boolean) {
        assertTrue(activate())
        frame()
    }
}
