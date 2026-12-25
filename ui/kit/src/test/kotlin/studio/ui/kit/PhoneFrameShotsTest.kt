package studio.ui.kit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.components.Banner
import studio.ui.kit.components.GroupAvatar
import studio.ui.kit.components.Text
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.kit.layout.PhoneFrame
import studio.ui.kit.layout.PhonePosture
import studio.ui.kit.layout.hingePhoneBounds
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PhoneFrameShotsTest {
    @Test
    fun phoneSizesFillTheWindowWhileLargerScreensKeepAPhoneColumn() {
        capture(ShotConfig.PhoneSmall, ShotConfig.PhoneSmall.widthDp)
        capture(ShotConfig.PhoneTall, ShotConfig.PhoneTall.widthDp)
        capture(ShotConfig.FoldOpen, MAX_WIDTH)
        capture(ShotConfig(TABLET_WIDTH, TABLET_HEIGHT), TABLET_PHONE)
    }

    @Test
    @Config(qualifiers = "xhdpi")
    fun narrowWindowsFillInBothDimensions() {
        val windowsDp =
            listOf(
                IntSize(ShotConfig.PhoneSmall.widthDp, CLOSED_FOLD_HEIGHT),
                IntSize(ShotConfig.PhoneTall.widthDp, FLIP_HEIGHT),
                IntSize(MAX_WIDTH, MULTI_WINDOW_HEIGHT),
            )
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            assertEquals(HALF.toFloat(), activity.resources.displayMetrics.density)
            val view = ComposeView(activity)
            activity.setContentView(view)
            var panel = IntSize.Zero
            view.setContent {
                StudioTheme {
                    PhoneFrame { Box(Modifier.fillMaxSize().onSizeChanged { panel = it }) }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            for ((widthDp, heightDp) in windowsDp) {
                val width = widthDp * HALF
                val height = heightDp * HALF
                view.measure(
                    MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
                )
                view.layout(ZERO, ZERO, width, height)
                assertEquals(IntSize(width, height), panel)
            }
        }
    }

    @Test
    fun separatingHingesStayOutsideTheLargerUsablePane() {
        val window = IntRect(ZERO, ZERO, TABLET_WIDTH, TABLET_HEIGHT)
        val book = PhonePosture.Vertical(HINGE_START, HINGE_END)
        val tabletop = PhonePosture.Horizontal(HINGE_START, HINGE_END)
        val vertical = hingePhoneBounds(window, MAX_WIDTH, book)
        val horizontal = hingePhoneBounds(window, MAX_WIDTH, tabletop)
        assertEquals(TABLET_HEIGHT, vertical.height)
        assertEquals((TABLET_WIDTH + HINGE_END) / HALF, vertical.center.x)
        assertEquals(HINGE_START, horizontal.bottom)
        assertEquals(ZERO, horizontal.top)
        assertEquals((TABLET_WIDTH - horizontal.width) / HALF, horizontal.left)
        assertEquals(HINGE_START, hingePhoneBounds(window.copy(right = MAX_WIDTH), MAX_WIDTH, tabletop).bottom)
    }

    private fun capture(
        device: ShotConfig,
        expectedWidth: Int,
    ) {
        var panel = IntRect.Zero
        Shot.capture("phone-frame", device.copy(dark = true)) {
            StudioTheme {
                CompositionLocalProvider(LocalDeviceTier provides DeviceTier.STANDARD) {
                    PhoneFrame(wallpaper = { Wallpaper() }) {
                        Box(
                            Modifier.fillMaxSize().onGloballyPositioned {
                                val bounds = it.boundsInRoot()
                                panel =
                                    IntRect(
                                        bounds.left.toInt(),
                                        bounds.top.toInt(),
                                        bounds.right.toInt(),
                                        bounds.bottom.toInt(),
                                    )
                            },
                        ) {
                            Wallpaper()
                            Preview()
                        }
                    }
                }
            }
        }
        val x = (device.widthDp - expectedWidth) / HALF
        assertEquals(IntRect(x, ZERO, x + expectedWidth, device.heightDp), panel)
    }

    @Composable
    private fun Wallpaper() {
        val colors = Studio.colors
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.surface1)
                .drawWithCache {
                    val radius = size.minDimension * RADIUS
                    val origin = Offset(size.width * CENTER_X, size.height * CENTER_Y)
                    onDrawBehind {
                        drawCircle(colors.surface2, radius, origin)
                        drawCircle(colors.bubbleOut, radius * INNER, origin)
                    }
                },
        )
    }

    @Composable
    private fun Preview() {
        val spacing = Studio.dimens
        Column(
            Modifier.fillMaxSize().padding(spacing.space16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.space12),
        ) {
            Text("Friday, 12 June", Modifier.padding(top = spacing.space32), style = Studio.type.label)
            Text("09:41", style = Studio.type.title)
            Banner({ GroupAvatar(spacing.space32) }, "Chambers", "Three new messages", "Messages")
            Box(Modifier.weight(FLEX))
            Box(
                Modifier
                    .size(
                        spacing.space32,
                        spacing.space4,
                    ).background(Studio.colors.onSurfaceHigh, Studio.shapes.pill),
            )
        }
    }

    private companion object {
        const val ZERO = 0
        const val HALF = 2
        const val MAX_WIDTH = 480
        const val CLOSED_FOLD_HEIGHT = 880
        const val FLIP_HEIGHT = 980
        const val MULTI_WINDOW_HEIGHT = 320
        const val TABLET_WIDTH = 1280
        const val TABLET_HEIGHT = 800
        const val TABLET_PHONE = 450
        const val HINGE_START = 500
        const val HINGE_END = 520
        const val FLEX = 1f
        const val RADIUS = 0.96f
        const val INNER = 0.72f
        const val CENTER_X = 0.85f
        const val CENTER_Y = 0.94f
    }
}
