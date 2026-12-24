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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeGesturesPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

/** Include the side edges for corner cutouts and landscape navigation. Nested padding consumes overlaps. */
private fun Modifier.safeEdge(edge: WindowInsetsSides): Modifier =
    composed {
        val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        windowInsetsPadding(safe.only(edge + WindowInsetsSides.Horizontal))
    }

public fun Modifier.safeTop(): Modifier = safeEdge(WindowInsetsSides.Top)

public fun Modifier.safeBottom(): Modifier = safeEdge(WindowInsetsSides.Bottom)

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
