package studio.apps.evidence

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.evidence.objectviewer.HotspotQuestion
import studio.apps.evidence.objectviewer.ObjectPage
import studio.render.scene3d.host.viewerGestures
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class ObjectInteractionTest {
    private val clock = BroadcastFrameClock()

    private fun settle() {
        repeat(FRAMES) {
            Snapshot.sendApplyNotifications()
            val main = shadowOf(Looper.getMainLooper())
            main.idleFor(FRAME_LENGTH, TimeUnit.MILLISECONDS)
            clock.sendFrame(SystemClock.uptimeMillis() * NANOSECONDS)
            main.idle()
        }
    }

    @Test
    fun stalePartsCannotSelectForANewQuestion() {
        for (enabled in listOf(true, false)) {
            page(enabled) { sample, _, root ->
                val choose = root.partAction()
                sample.state.question(sample.question)
                val handled = choose()
                sample.state.confirm()
                assertTrue(sample.sent.isEmpty(), "Stale accessibility choice reached the replacement question")
                assertFalse(handled)
            }
        }
    }

    private fun RootForTest.described(label: String) =
        semanticsOwner.getAllSemanticsNodes(false).single {
            val labels = it.config.getOrNull(SemanticsProperties.ContentDescription)
            labels?.firstOrNull()?.startsWith(label) == true
        }

    private fun RootForTest.partAction() =
        described("Parts you can choose").config[SemanticsActions.CustomActions].first().action

    private fun RootForTest.button(label: String): () -> Boolean {
        val node =
            semanticsOwner.getAllSemanticsNodes(true).single {
                it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.firstOrNull()
                    ?.text == label
            }
        return assertNotNull(node.config[SemanticsActions.OnClick].action)
    }

    @Test
    fun staleConfirmCannotSubmitTheNextAnswer() = checkOldButton("Confirm")

    @Test
    fun staleCancelCannotDismissTheNextAnswer() = checkOldButton("Cancel")

    private fun checkOldButton(label: String) {
        page(false) { sample, _, root ->
            sample.state.select("front")
            settle()
            root.measureAndLayoutForTest()
            val old = root.button(label)
            sample.state.select("front")
            assertTrue(old())
            assertEquals("front", sample.state.answer)
            sample.state.question(null)
            sample.state.question(sample.question)
            sample.state.select("front")
            assertTrue(old())
            settle()
            root.measureAndLayoutForTest()
            assertTrue(old())
            assertTrue(sample.sent.isEmpty(), "Old confirmation submitted the next answer")
            assertEquals("front", sample.state.answer)
            assertTrue(root.button("Confirm")())
            assertEquals(listOf(sample.front), sample.sent)
        }
    }

    @Test
    fun closingRejectsRetainedActions() {
        page(false) { sample, _, root ->
            sample.state.question(sample.question)
            sample.state.select("front")
            settle()
            root.measureAndLayoutForTest()
            val confirm = root.button("Confirm")
            val cancel = root.button("Cancel")
            val choose = root.partAction()
            sample.state.close(SystemClock.uptimeMillis())
            assertFalse(choose())
            assertTrue(confirm())
            assertTrue(cancel())
            assertTrue(sample.sent.isEmpty())
            assertNull(sample.state.answer)
        }
    }

    @Test
    fun stillGestureCannotFinishOnAnotherQuestion() = checkTap(false)

    @Test
    fun deferredSingleTapCannotFinishOnAnotherQuestion() = checkTap(true)

    private fun checkTap(enabled: Boolean) {
        page(enabled) { sample, view, root ->
            val centre = root.described("Painted box,").boundsInRoot.center

            fun tap(stale: Boolean) {
                val start = SystemClock.uptimeMillis()

                fun send(action: Int) {
                    val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, centre.x, centre.y, ZERO)
                    try {
                        assertTrue(view.dispatchTouchEvent(event))
                    } finally {
                        event.recycle()
                    }
                }
                send(MotionEvent.ACTION_DOWN)
                if (stale && !enabled) sample.state.question(sample.question)
                send(MotionEvent.ACTION_UP)
                if (stale && enabled) sample.state.question(sample.question)
                settle()
                sample.state.confirm()
            }
            tap(true)
            assertTrue(sample.sent.isEmpty(), "Earlier tap reached a different question")
            tap(false)
            assertEquals(listOf(sample.front), sample.sent)
        }
    }

    private fun page(
        enabled: Boolean,
        check: (SampleObject, ComposeView, RootForTest) -> Unit,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val sample = SampleObject(images = boxImages(), enabled = enabled)
            if (enabled) sample.present()
            sample.state.question(
                HotspotQuestion(SampleObject.QUESTION.inc(), sample.pin.model.asset, sample.pin.parts.keys),
            )
            val view = ComposeView(owner.get())
            val scope = CoroutineScope(Dispatchers.Main.immediate + clock)
            val composer = Recomposer(scope.coroutineContext)
            scope.launch { composer.runRecomposeAndApplyChanges() }
            view.setParentCompositionContext(composer)
            owner.get().setContentView(view)
            view.setContent {
                ObjectPage({ sample.opening }, {}, { TRANSPARENT }) {
                    val viewer = assertNotNull(sample.scene.lastViewer)
                    Box(Modifier.fillMaxSize().viewerGestures(viewer, true, sample.opening.pickForQuestion))
                }
            }
            settle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, WIDTH, HEIGHT)
            val root = view.getChildAt(ZERO) as RootForTest
            root.measureAndLayoutForTest()
            try {
                check(sample, view, root)
            } finally {
                composer.cancel()
                scope.cancel()
                sample.state.dispose()
            }
        }
    }

    private companion object {
        const val WIDTH = 360
        const val HEIGHT = 640
        const val FRAMES = 20
        const val FRAME_LENGTH = 25L
        const val NANOSECONDS = 1_000_000L
        const val TRANSPARENT = 0f
        const val ZERO = 0
    }
}
