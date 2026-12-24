package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.compare.CompareImages
import studio.surfaces.compare.CompareLabels
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform
import studio.surfaces.compare.Wipe
import studio.surfaces.compare.compareSurface
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CompareShotsTest {
    @Test
    fun wipeHoldAndZoomInDaylightAndNight() {
        for (dark in listOf(false, true)) {
            val screen = ShotConfig.PhoneTall.copy(dark = dark)
            for ((index, position) in listOf(QUARTER, MIDDLE, THREE_QUARTERS).withIndex()) {
                toolShot("compare-wipe-$index", screen) { overlaySample(position) }
            }
            toolShot("compare-earlier", screen) { overlaySample(held = true) }
            toolShot("compare-zoom", screen) { overlaySample(scale = ZOOM) }
        }
    }
}

internal fun toolShot(
    name: String,
    config: ShotConfig,
    content: @Composable () -> Unit,
) {
    Shot.capture(name, config) {
        StudioTheme(dark = config.dark, reduceMotion = true) {
            Column(
                Modifier.fillMaxSize().background(Studio.colors.surface0).padding(INSET.dp),
                verticalArrangement = Arrangement.spacedBy(GAP.dp),
            ) { content() }
        }
    }
}

@Composable
internal fun overlaySample(
    position: Float = MIDDLE,
    held: Boolean = false,
    scale: Float = NORMAL,
    ring: ImagePoint? = null,
) {
    val images =
        remember {
            val transform = SharedTransform(scale, ImagePoint(ORIGIN, ORIGIN))
            CompareImages(gate(false), gate(true), mutableStateOf(transform), mutableStateOf(ring))
        }
    val labels = CompareLabels("Picture divider", "Hold for earlier", "Earlier", "Both")
    val text = Studio.type.label.copy(color = Studio.colors.onSurfaceHigh)
    BasicText("NIGHT DESK", style = Studio.type.meta.copy(color = Studio.colors.accent))
    BasicText("Which number matches the receipt?", style = Studio.type.header.copy(color = text.color))
    compareSurface(images, labels, text, {}, wipe = remember { Wipe(position, held) })
    BasicText("23:48                           23:58", style = text)
    if (ring != null) BasicText("Answer with this spot?", style = text)
}

private fun gate(later: Boolean): androidx.compose.ui.graphics.ImageBitmap {
    val image = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    canvas.drawColor(Color.parseColor(if (later) "#274558" else "#48687A"))
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Color.parseColor("#162B35")
    for (column in 0 until BARS) {
        val left = column * SPACING
        canvas.drawRect(left, ORIGIN, left + BAR, HEIGHT.toFloat(), paint)
    }
    val center = WIDTH * MIDDLE
    val y = HEIGHT * MIDDLE
    paint.color = Color.parseColor("#F8DBA0")
    canvas.drawRoundRect(center - PLATE, y - EDGE, center + PLATE, y + EDGE, RADIUS, RADIUS, paint)
    paint.color = Color.parseColor("#283739")
    paint.textSize = TEXT
    paint.textAlign = Paint.Align.CENTER
    canvas.drawText(if (later) "104" else "103", center, y + OFFSET, paint)
    return image.asImageBitmap()
}

private const val GAP = 12
private const val INSET = 16
private const val WIDTH = 800
private const val HEIGHT = 600
private const val PLATE = 150f
private const val EDGE = 80f
private const val RADIUS = 12f
private const val TEXT = 85f
private const val OFFSET = 30f
private const val SPACING = 60f
private const val BAR = 14f
private const val BARS = 14
private const val ORIGIN = 0f
private const val QUARTER = 0.25f
private const val MIDDLE = 0.5f
private const val THREE_QUARTERS = 0.75f
private const val NORMAL = 1f
private const val ZOOM = 2f
