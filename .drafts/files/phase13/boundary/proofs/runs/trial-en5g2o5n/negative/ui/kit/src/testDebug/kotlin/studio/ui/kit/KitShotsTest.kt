package studio.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.Banner
import studio.ui.kit.components.Icon
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.gallery.GallerySample
import studio.ui.kit.gallery.GallerySamples
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionPath
import studio.ui.kit.tokens.MotionSpec
import studio.ui.kit.tokens.MotionTokens
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotClock
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.frameStrip
import studio.ui.testkit.matrix
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class KitShotsTest {
    @Test
    fun allGallerySamplesRenderAcrossBothThemesAndThreeTextSizes() {
        val scales = listOf(STANDARD, ShotConfig.LARGE_FONT, ShotConfig.ACCESSIBLE_FONT)
        val files =
            GallerySample.entries.flatMap { sample ->
                Shot.matrix(
                    name = "kit-${sample.name.lowercase()}",
                    scales = scales,
                    devices = listOf(ShotConfig(WIDTH, sample.heightDp)),
                ) {
                    Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                        GallerySamples(sample)
                    }
                }
            }
        checkFiles(files, GallerySample.entries.size * THEMES * scales.size)
    }

    @Test
    fun normalAndReducedMotionAtRestInFlightAndSettled() {
        val files = mutableListOf<File>()
        for (motion in Movement.entries) {
            for (reduced in listOf(false, true)) {
                val variant = if (reduced) "reduced" else "normal"
                val times = if (reduced) listOf(START, HALF_FADE, END_FADE) else motion.times
                files +=
                    Shot.frameStrip(
                        name = "kit-${motion.name.lowercase()}-$variant",
                        times = times,
                        config = ShotConfig(WIDTH, HEIGHT, dark = true),
                        reduceMotion = reduced,
                    ) { clock -> Frame(motion, clock) }
            }
        }
        checkFiles(files, Movement.entries.size * VARIANTS)
    }

    private fun checkFiles(
        files: List<File>,
        expected: Int,
    ) {
        assertEquals(expected, files.distinct().size)
        for (file in files) {
            assertTrue(file.length() in MINIMUM_BYTES until BYTE_LIMIT, "${file.name} has ${file.length()} bytes")
        }
        System.out.appendLine("${files.size} goldens, ${files.sumOf { it.length() }} bytes")
    }
}

private enum class Movement(
    val token: (MotionTokens) -> MotionSpec,
    val times: List<Long>,
) {
    BUBBLE(MotionTokens::bubbleIn, listOf(START, MID_SPRING, SETTLED)),
    SHEET(MotionTokens::sheetUp, listOf(START, MID_SPRING, SETTLED)),
    BANNER(MotionTokens::bannerIn, listOf(START, MID_SPRING, SETTLED)),
    PRESS(MotionTokens::press, listOf(START, MID_PRESS, END_PRESS)),
    PIN(MotionTokens::pinDrop, listOf(START, MID_PIN, END_PIN)),
}

@Composable
private fun Frame(
    move: Movement,
    clock: ShotClock,
) {
    val colors = Studio.colors
    val motion = Studio.motion
    val spec = move.token(motion)
    val progress = clock.progress(spec.spec)
    val placement = if (move == Movement.SHEET) Alignment.BottomCenter else Alignment.Center
    Box(Modifier.fillMaxSize().background(colors.surface0), contentAlignment = placement) {
        Box(Modifier.phase(move, spec, progress, motion.reduced)) {
            when (move) {
                Movement.BUBBLE -> {
                    Text(
                        "I’m on my way.",
                        Modifier.background(colors.bubbleIn, Studio.shapes.bubble).padding(Studio.dimens.space12),
                        color = colors.onBubbleIn,
                    )
                }

                Movement.SHEET -> {
                    Text(
                        "Share using",
                        Modifier
                            .fillMaxWidth()
                            .background(
                                colors.surface2,
                                Studio.shapes.sheet,
                            ).padding(Studio.dimens.space24),
                        style = Studio.type.header,
                    )
                }

                Movement.BANNER -> {
                    Banner({ Icon(Icons.Bell, null) }, "Messages", "New message", "Inbox")
                }

                Movement.PRESS -> {
                    PrimaryButton("Send", {})
                }

                Movement.PIN -> {
                    Icon(Icons.PinFilled, null, tint = colors.pin)
                }
            }
        }
    }
}

private fun Modifier.phase(
    move: Movement,
    spec: MotionSpec,
    progress: Float,
    reduced: Boolean,
): Modifier =
    graphicsLayer {
        val remaining = STANDARD - progress
        if (spec.fade) alpha = progress.coerceIn(ZERO, STANDARD)
        if (reduced) return@graphicsLayer
        when (move) {
            Movement.BUBBLE -> {
                translationY = spec.translation.toPx() * remaining
            }

            Movement.SHEET -> {
                translationY = size.height * remaining
            }

            Movement.BANNER -> {
                translationY = -HEIGHT.dp.toPx() * remaining
            }

            Movement.PRESS -> {
                scaleX = STANDARD - (STANDARD - spec.fromScale) * progress
                scaleY = scaleX
            }

            Movement.PIN -> {
                if (spec.path == MotionPath.Arc) {
                    translationX = DRIFT.dp.toPx() * (progress - HALF)
                    translationY = ARC.dp.toPx() * progress * remaining
                }
            }
        }
    }

private const val WIDTH = 360
private const val HEIGHT = 144
private const val THEMES = 2
private const val VARIANTS = 2
private const val DRIFT = 232
private const val ARC = -180
private const val ZERO = 0f
private const val HALF = 0.5f
private const val STANDARD = 1f
private const val START = 0L
private const val MID_SPRING = 90L
private const val SETTLED = 500L
private const val MID_PRESS = 45L
private const val END_PRESS = 90L
private const val MID_PIN = 170L
private const val END_PIN = 420L
private const val HALF_FADE = 50L
private const val END_FADE = 100L
private const val MINIMUM_BYTES = 1L
private const val BYTE_LIMIT = 60_000L
