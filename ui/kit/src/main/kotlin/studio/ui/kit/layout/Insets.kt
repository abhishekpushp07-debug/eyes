package studio.ui.kit.layout

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.onConsumedWindowInsetsChanged
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeGesturesPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.offset

private const val NONE = 0
private const val OUT = 1
private const val BACK = -1

/** Include the side edges for corner cutouts and landscape navigation. Nested padding consumes overlaps. */
private fun Modifier.safeEdge(edge: WindowInsetsSides): Modifier =
    composed {
        val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        windowInsetsPadding(safe.only(edge + WindowInsetsSides.Horizontal))
    }

public fun Modifier.safeTop(): Modifier = safeEdge(WindowInsetsSides.Top)

public fun Modifier.safeBottom(): Modifier = safeEdge(WindowInsetsSides.Bottom)

/** Extend the background through the insets consumed by the page. Controls keep their original bounds. */
public fun Modifier.toEdges(
    sides: WindowInsetsSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical,
): Modifier = keptClear(sides, OUT)

/** What stands on a background that was extended [toEdges] comes back to the bounds of the page. */
public fun Modifier.fromEdges(): Modifier = keptClear(WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical, BACK)

private fun Modifier.keptClear(
    sides: WindowInsetsSides,
    way: Int,
): Modifier =
    composed {
        val direction = LocalLayoutDirection.current
        var clear by remember { mutableStateOf(WindowInsets(NONE, NONE, NONE, NONE)) }
        onConsumedWindowInsetsChanged { clear = it.only(sides) }.layout { ground, page ->
            val left = way * clear.getLeft(this, direction)
            val top = way * clear.getTop(this)
            val across = left + way * clear.getRight(this, direction)
            val down = top + way * clear.getBottom(this)
            val glass = ground.measure(page.offset(across, down))
            layout(glass.width - across, glass.height - down) { glass.place(-left, -top) }
        }
    }

public fun Modifier.safeGestures(): Modifier = safeGesturesPadding()

public fun Modifier.imeAware(): Modifier = imePadding()

/** The host draws behind both bars. A dark surface requires light icons regardless of the device theme. */
@Composable
public fun SystemBars(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(activity, dark) {
        val clear = Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
