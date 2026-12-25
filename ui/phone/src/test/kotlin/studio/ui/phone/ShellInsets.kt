package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Insets
import android.graphics.Rect
import android.view.DisplayCutout
import android.view.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import kotlin.test.assertEquals
import android.graphics.Color as AndroidColor

internal const val STATUS = 48
internal const val NAVIGATION = 120
private const val NEXT = 1
private const val SHADE = 2f
internal const val CUTOUT = 32
internal const val NOTCH = 64
private const val EDGE = 0

/** Deliver the same platform insets as InsetsTest, including on subsequent host layout passes. */
@Composable
internal fun phoneInsets(
    camera: Boolean,
    navigation: Int = NAVIGATION,
) {
    val host = LocalView.current.parent as ComposeView
    DisposableEffect(host, camera, navigation) {
        val bars =
            WindowInsets
                .Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(EDGE, STATUS, EDGE, EDGE))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(EDGE, EDGE, EDGE, navigation))
                .setVisible(WindowInsets.Type.systemBars(), true)
        if (camera) {
            val safety = Insets.of(CUTOUT, NOTCH, EDGE, EDGE)
            val cutout =
                DisplayCutout
                    .Builder()
                    .setSafeInsets(safety)
                    .setBoundingRectTop(Rect(EDGE, EDGE, CUTOUT, NOTCH))
                    .build()
            bars
                .setDisplayCutout(cutout)
                .setInsets(WindowInsets.Type.displayCutout(), safety)
                .setVisible(WindowInsets.Type.displayCutout(), true)
        }
        val insets = bars.build()
        host.setOnApplyWindowInsetsListener { _, _ -> insets }
        host.dispatchApplyWindowInsets(insets)
        onDispose { host.setOnApplyWindowInsetsListener(null) }
    }
}

internal fun ComposeView.checkOpening(frames: Int) {
    repeat(frames) {
        settleShell(NEXT)
        checkGround()
    }
}

/** Compare adjacent rows at each edge, away from text and controls. */
internal fun ComposeView.checkGround(
    navigation: Int = NAVIGATION,
    top: Int = STATUS,
    vararg more: Int,
) {
    val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    fun checkEdge(edge: Int) {
        val before = frame.getPixel(NEXT, edge - NEXT)
        val after = frame.getPixel(NEXT, edge)
        for (part in listOf<(Int) -> Int>(AndroidColor::red, AndroidColor::green, AndroidColor::blue)) {
            assertEquals(part(before).toFloat(), part(after).toFloat(), SHADE, "at $edge of $height")
        }
    }
    try {
        draw(Canvas(frame))
        checkEdge(top)
        checkEdge(height - navigation)
        more.forEach(::checkEdge)
    } finally {
        frame.recycle()
    }
}
