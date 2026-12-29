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
import kotlin.math.abs

@Suppress("MagicNumber") // A place on a small picture and its neighbours.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EmptySheetTest {
    private val desk = PaperSample.desk(PaperSample.pressed)
    private val relief = desk.question.held.relief

    /** A page that stayed bright, or got darker in another way, would say "nothing here" before anybody looked. */
    @Test
    fun aSheetWithNothingInItGetsAsDarkAsAnyOther() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            val overhead = lit(tier, null, LampSpot.OVERHEAD).brightness()
            for (light in PaperLight.entries) {
                val empty = lit(tier, null, LampSpot.of(light)).brightness()
                assertTrue("$tier, $light: $empty of $overhead", empty < overhead * DARK)
                assertEquals("$tier, $light", lit(tier, relief, LampSpot.of(light)).brightness(), empty, ALIKE)
            }
        }
    }

    /** A sheet that lies smooth among sheets with grain says the same. On a still the grain is in the picture, here it is drawn. */
    @Test
    fun aSheetWithNothingInItHasTheGrainOfAnyOther() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            for (light in PaperLight.entries) {
                val (empty, other) = listOf(null, relief).map { lit(tier, it, LampSpot.of(light)).grain() }
                assertEquals("$tier, $light: $empty of $other", ONE, empty / other, AS_LIVELY)
            }
        }
    }

    private fun Bitmap.brightness(): Double =
        (EDGE until WIDTH * HEIGHT).map { Color.green(getPixel(it % WIDTH, it / WIDTH)) }.average()

    /** How far a point of the bare paper below the pressed lines stands out from the four around it. */
    private fun Bitmap.grain(): Double {
        fun at(
            x: Int,
            y: Int,
        ) = Color.green(getPixel(x, y))
        return BARE_DOWN
            .flatMap { y ->
                BARE_ACROSS.map { x ->
                    abs(at(x, y) - (at(x - 1, y) + at(x + 1, y) + at(x, y - 1) + at(x, y + 1)) / AROUND)
                }
            }.average()
    }

    private fun lit(
        tier: DeviceTier,
        relief: PaperRelief?,
        spot: LampSpot,
    ): Bitmap =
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
            Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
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
        val BARE_ACROSS = 24..216
        val BARE_DOWN = 220..280
        const val AROUND = 4.0
        const val ONE = 1.0
        const val AS_LIVELY = 0.25
    }
}
