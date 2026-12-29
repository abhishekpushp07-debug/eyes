package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import studio.render.fx.relief.Lamp
import studio.render.fx.relief.lampLight
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperRelief
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.paper.LampState
import studio.ui.phone.paper.LitSheet
import studio.ui.testkit.hardwareFrame

/** The pad with the lamp at [spot], [width] pixels wide: the shader's picture, or on a [tier] without one that of the stills. */
internal fun litPad(
    tier: DeviceTier,
    relief: PaperRelief?,
    spot: LampSpot,
    width: Int,
): Bitmap =
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
        val height = width * HIGH / WIDE
        val view = ComposeView(owner.get())
        owner.get().setContentView(view)
        view.setContent {
            CompositionLocalProvider(LocalDeviceTier provides tier) {
                StudioTheme(dark = false, reduceMotion = true) {
                    Box(Modifier.fillMaxSize().hardwareFrame()) {
                        Lit(relief, Offset(spot.x.toFloat(), spot.y.toFloat()))
                    }
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        view.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        view.layout(EDGE, EDGE, width, height)
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

@Composable
private fun Lit(
    relief: PaperRelief?,
    at: Offset,
) {
    val desk = PaperSample.desk(PaperSample.pressed)
    val page = desk.drawn(desk.question.held)
    LitSheet(
        relief,
        LampState(at),
        lampLight(Lamp { at }, relief?.map?.value, desk.image),
        desk.image,
    ) { page.Face(desk.image, it) }
}

private const val EDGE = 0
private const val WIDE = 4
private const val HIGH = 5
