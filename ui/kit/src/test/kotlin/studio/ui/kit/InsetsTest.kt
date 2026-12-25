package studio.ui.kit

import android.graphics.Insets
import android.graphics.Rect
import android.os.Looper
import android.view.DisplayCutout
import android.view.View
import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.components.DialogAction
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.SystemDialog
import studio.ui.kit.layout.SystemBars
import studio.ui.kit.layout.imeAware
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeGestures
import studio.ui.kit.layout.safeTop
import studio.ui.kit.layout.toEdges
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import androidx.compose.ui.geometry.Rect as ComposeRect

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class InsetsTest {
    @Test
    fun contentClearsTheCameraBarsGesturesAndKeyboardWithoutAddingTheOverlaps() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val view = ComposeView(activity)
            activity.setContentView(view)
            var actual = Rect()
            view.setContent {
                SystemBars(dark = true)
                Box(
                    Modifier
                        .fillMaxSize()
                        .safeTop()
                        .safeBottom()
                        .safeGestures()
                        .imeAware(),
                ) {
                    Box(
                        Modifier.fillMaxSize().onGloballyPositioned {
                            val rect = it.boundsInRoot()
                            actual = Rect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
                        },
                    )
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.applyInsets(camera = false, keyboard = ZERO)
            assertEquals(Rect(GESTURE, STATUS, WIDTH - GESTURE, HEIGHT - NAV), actual)
            view.applyInsets(camera = true, keyboard = ZERO)
            assertEquals(Rect(CUTOUT, NOTCH, WIDTH - GESTURE, HEIGHT - NAV), actual)
            view.applyInsets(camera = true, keyboard = IME)
            assertEquals(Rect(CUTOUT, NOTCH, WIDTH - GESTURE, HEIGHT - IME), actual)
        }
    }

    @Test
    fun aGroundReachesTheGlassFromAPageBetweenTheBarsAndNeverLeavesIt() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val view = ComposeView(controller.get())
            controller.get().setContentView(view)
            val grounds = mutableMapOf<Boolean, ComposeRect>()
            view.setContent {
                for (safe in listOf(true, false)) {
                    Box(if (safe) Modifier.fillMaxSize().safeTop().safeBottom() else Modifier.fillMaxSize()) {
                        val place = Modifier.onGloballyPositioned { grounds[safe] = it.boundsInRoot() }
                        Box(Modifier.toEdges().fillMaxSize().then(place))
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.applyInsets(camera = true, keyboard = ZERO)
            val glass = ComposeRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat())
            assertEquals(mapOf(true to glass, false to glass), grounds.toMap())
        }
    }

    @Test
    fun aLongDialogScrollsBetweenTheBarsAndKeepsItsButtonsInSight() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val view = ComposeView(controller.get())
            controller.get().setContentView(view)
            val dialog =
                SystemDialog("Title", "Line\n".repeat(HEIGHT), DialogAction("Continue") {}, DialogAction("Close") {})
            view.setContent { StudioTheme(reduceMotion = true) { OverlayHost(dialog, {}) {} } }
            shadowOf(Looper.getMainLooper()).idle()
            view.applyInsets(camera = false, keyboard = ZERO)
            val root = view.getChildAt(ZERO) as RootForTest
            root.measureAndLayoutForTest()
            val panel =
                root.semanticsOwner.rootSemanticsNode.children.single {
                    it.config.contains(
                        SemanticsProperties.PaneTitle,
                    )
                }
            val buttons = panel.children.filter { it.config.contains(SemanticsActions.OnClick) }
            assertEquals(2, buttons.size)
            assertTrue(panel.boundsInRoot.top >= STATUS)
            assertTrue(buttons.all { !it.boundsInRoot.isEmpty && it.boundsInRoot.bottom <= HEIGHT - NAV })
        }
    }

    private fun ComposeView.applyInsets(
        camera: Boolean,
        keyboard: Int,
    ) {
        val bars =
            WindowInsets
                .Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(ZERO, STATUS, ZERO, ZERO))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(ZERO, ZERO, ZERO, NAV))
                .setInsets(WindowInsets.Type.systemGestures(), Insets.of(GESTURE, ZERO, GESTURE, ZERO))
                .setInsets(WindowInsets.Type.ime(), Insets.of(ZERO, ZERO, ZERO, keyboard))
                .setVisible(WindowInsets.Type.systemBars() or WindowInsets.Type.systemGestures(), true)
                .setVisible(WindowInsets.Type.ime(), keyboard > ZERO)
        if (camera) {
            val safety = Insets.of(CUTOUT, NOTCH, ZERO, ZERO)
            val cutout =
                DisplayCutout
                    .Builder()
                    .setSafeInsets(safety)
                    .setBoundingRectTop(Rect(ZERO, ZERO, CUTOUT, NOTCH))
                    .build()
            bars
                .setDisplayCutout(cutout)
                .setInsets(WindowInsets.Type.displayCutout(), safety)
                .setVisible(WindowInsets.Type.displayCutout(), true)
        }
        val insets = bars.build()
        val cameraArea = if (camera) Insets.of(CUTOUT, NOTCH, ZERO, ZERO) else Insets.NONE
        assertEquals(cameraArea, insets.getInsets(WindowInsets.Type.displayCutout()))
        assertEquals(keyboard, insets.getInsets(WindowInsets.Type.ime()).bottom)
        dispatchApplyWindowInsets(insets)
        Snapshot.sendApplyNotifications()
        // Reusing identical measure specs otherwise lets ViewGroup reuse the child's earlier layout.
        checkNotNull(getChildAt(ZERO)).requestLayout()
        forceLayout()
        measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY),
        )
        layout(ZERO, ZERO, WIDTH, HEIGHT)
    }

    private companion object {
        const val ZERO = 0
        const val WIDTH = 412
        const val HEIGHT = 915
        const val GESTURE = 12
        const val STATUS = 48
        const val NAV = 120
        const val CUTOUT = 32
        const val NOTCH = 64
        const val IME = 320
    }
}
