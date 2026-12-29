package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.render.fx.relief.Lamp
import studio.render.fx.relief.lampLight
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.paper.LampState
import studio.ui.phone.paper.LitSheet
import studio.ui.testkit.hardwareFrame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EmptySheetTest {
    private val desk = PaperSample.desk(PaperSample.pressed)
    private val relief = desk.question.held.relief

    /** A page that stayed bright, or got darker in another way, would say "nothing here" before anybody looked. */
    @Test
    fun aSheetWithNothingInItGetsAsDarkAsAnyOther() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            val overhead = brightness(tier, null, LampSpot.OVERHEAD)
            for (light in PaperLight.entries) {
                val empty = brightness(tier, null, LampSpot.of(light))
                assertTrue("$tier, $light: $empty of $overhead", empty < overhead * DARK)
                assertEquals("$tier, $light", brightness(tier, relief, LampSpot.of(light)), empty, ALIKE)
            }
        }
    }

    private fun brightness(
        tier: DeviceTier,
        relief: PaperRelief?,
        spot: LampSpot,
    ): Double =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                CompositionLocalProvider(LocalDeviceTier provides tier) {
                    StudioTheme(dark = false, reduceMotion = true) {
                        Box(
                            Modifier.fillMaxSize().hardwareFrame(),
                        ) { Lit(relief, Offset(spot.x.toFloat(), spot.y.toFloat())) }
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(EDGE, EDGE, WIDTH, HEIGHT)
            val picture = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
            (EDGE until WIDTH * HEIGHT).map { Color.green(picture.getPixel(it % WIDTH, it / WIDTH)) }.average()
        }

    @Composable
    private fun Lit(
        relief: PaperRelief?,
        at: Offset,
    ) {
        val lamp = LampState(at)
        val page = desk.drawn(desk.question.held)
        LitSheet(
            relief,
            lamp,
            lampLight(Lamp { at }, relief?.map?.value, desk.image),
            desk.image,
        ) { page.Face(desk.image, it) }
    }

    private companion object {
        const val EDGE = 0
        const val WIDTH = 240
        const val HEIGHT = 300
        const val DARK = 0.7
        const val ALIKE = 8.0
    }
}
