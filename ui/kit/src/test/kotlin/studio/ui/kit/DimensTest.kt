package studio.ui.kit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.tokens.Dimens
import studio.ui.kit.tokens.Shapes
import studio.ui.kit.tokens.minimumTouchTarget
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DimensTest {
    @Test
    fun smallAndWideControlsKeepBothTouchDimensions() {
        assertKitTouchTargets(CONTROLS) {
            Column {
                for (width in listOf(Dimens.space2, Dimens.space32, Dimens.maxContentWidth)) {
                    Box(
                        Modifier
                            .minimumTouchTarget()
                            .size(width, Dimens.space8)
                            .semantics { onClick { true } },
                    )
                }
            }
        }
        assertEquals(MINIMUM.dp, Dimens.minTouchTarget)
        assertEquals(READABLE.dp, Dimens.maxContentWidth)
        assertSame(Shapes.card, Shapes.card)
    }
}

/** Exercise the actual click semantics, including disabled controls, without a UI testing library. */
internal fun assertKitTouchTargets(
    expected: Int,
    content: @Composable () -> Unit,
) {
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
        val activity = controller.get()
        val view = ComposeView(activity)
        activity.setContentView(view)
        view.setContent(content)
        shadowOf(Looper.getMainLooper()).idle()
        val density = view.resources.displayMetrics.density
        val width = (WIDTH * density).toInt()
        val height = (HEIGHT * density).toInt()
        view.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        view.layout(ORIGIN, ORIGIN, width, height)
        val root = (view.getChildAt(ORIGIN) as ViewRootForTest).semanticsOwner.rootSemanticsNode
        assertEquals(expected, root.checkTargets(MINIMUM * density))
    }
}

private fun SemanticsNode.checkTargets(minimum: Float): Int {
    val nested = children.sumOf { it.checkTargets(minimum) }
    if (SemanticsActions.OnClick !in config) return nested
    val bounds = boundsInRoot
    assertTrue(bounds.width >= minimum && bounds.height >= minimum, "Target $bounds requires $minimum px")
    return nested.inc()
}

private const val CONTROLS = 3
private const val WIDTH = 360
private const val HEIGHT = 640
private const val MINIMUM = 48
private const val READABLE = 560
private const val ORIGIN = 0
