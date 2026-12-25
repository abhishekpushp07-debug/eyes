package studio.ui.kit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.Banner
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.Icon
import studio.ui.kit.components.OverlayHost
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
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.frameStrip
import studio.ui.testkit.matrix
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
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
        val config = ShotConfig(WIDTH, HEIGHT, dark = true)
        for (reduced in listOf(false, true)) {
            val variant = if (reduced) "reduced" else "normal"
            for (motion in Movement.entries) {
                val times = if (reduced) listOf(START, HALF_FADE, END_FADE) else motion.times
                files +=
                    Shot.frameStrip(
                        name = "kit-${motion.name.lowercase()}-$variant",
                        times = times,
                        config = config,
                        reduceMotion = reduced,
                    ) { clock -> Frame(motion, clock) }
            }
            files += sheetStrip("kit-sheet-$variant", reduced)
            files += pressStrip("kit-press-$variant", reduced)
        }
        checkFiles(files, (Movement.entries.size + MOUNTED_MOVEMENTS) * VARIANTS)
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

private fun sheetStrip(
    name: String,
    reduced: Boolean,
): File =
    mountedStrip(name, reduced, content = {
        OverlayHost(BottomSheet("Share using") { Text("Copy link") }, {}) {
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space16)) {
                Text("Photo", style = Studio.type.header)
            }
        }
    }) { _, frames, capture ->
        frames.advance(FIRST_FRAME)
        val first = capture()
        frames.advance(MID_SPRING - FIRST_FRAME)
        val middle = capture()
        frames.advance(SETTLED - MID_SPRING)
        val last = capture()
        assertEquals(reduced, first.sameAs(middle), "Sheet at the start and in flight")
        assertEquals(reduced, middle.sameAs(last), "Sheet in flight and settled")
    }

private fun pressStrip(
    name: String,
    reduced: Boolean,
): File =
    mountedStrip(name, reduced, content = {
        Box(Modifier.fillMaxSize().background(Studio.colors.surface0), contentAlignment = Alignment.Center) {
            PrimaryButton("Send", {})
        }
    }) { view, frames, capture ->
        frames.advance(FIRST_FRAME)
        val start = SystemClock.uptimeMillis()
        view.touch(start, MotionEvent.ACTION_DOWN)
        frames.advance(FIRST_FRAME)
        val held = capture()
        view.touch(start, MotionEvent.ACTION_UP)
        frames.advance(MID_PRESS)
        val returning = capture()
        frames.advance(SETTLED - MID_PRESS)
        val rest = capture()
        assertTrue(!held.sameAs(rest), "Holding the button must change its face")
        assertEquals(reduced, returning.sameAs(rest), "Button returning and settled")
        assertTrue(!held.sameAs(returning), "Releasing the button must change its face")
    }

private fun ComposeView.touch(
    start: Long,
    action: Int,
) {
    val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, width * HALF, height * HALF, ORIGIN)
    event.source = InputDevice.SOURCE_TOUCHSCREEN
    try {
        assertTrue(dispatchTouchEvent(event))
    } finally {
        event.recycle()
    }
}

private fun mountedStrip(
    name: String,
    reduced: Boolean,
    content: @Composable () -> Unit,
    play: (ComposeView, ViewFrames, capture: () -> Bitmap) -> Unit,
): File {
    val stripHeight = HEIGHT * STRIP_FRAMES
    val strip = Bitmap.createBitmap(WIDTH, stripHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(strip)
    var row = ORIGIN
    val frames = ViewFrames()
    val width = MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY)
    val height = MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY)
    frames.mount { view ->
        view.setContent { StudioTheme(reduceMotion = reduced, content = content) }
        view.layoutParams =
            view.layoutParams.apply {
                this.width = WIDTH
                this.height = HEIGHT
            }
        view.measure(width, height)
        view.layout(ORIGIN, ORIGIN, WIDTH, HEIGHT)
        play(view, frames) {
            check(row < STRIP_FRAMES)
            view.measure(width, height)
            view.layout(ORIGIN, ORIGIN, WIDTH, HEIGHT)
            val frame = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(frame))
            canvas.drawBitmap(frame, ZERO, (row++ * HEIGHT).toFloat(), null)
            frame
        }
    }
    check(row == STRIP_FRAMES)
    val file = File("src/test/snapshots/$name-w${WIDTH}dp-h${stripHeight}dp-night-$STANDARD.png")
    val compare =
        RoborazziOptions.CompareOptions(
            resultValidator = { it.pixelDifferences * PIXEL_GROUP <= it.pixelCount },
        )
    strip.captureRoboImage(file, RoborazziOptions(compareOptions = compare))
    return file
}

private enum class Movement(
    val token: (MotionTokens) -> MotionSpec,
    val times: List<Long>,
) {
    BUBBLE(MotionTokens::bubbleIn, listOf(START, MID_SPRING, SETTLED)),
    BANNER(MotionTokens::bannerIn, listOf(START, MID_SPRING, SETTLED)),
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
    Box(Modifier.fillMaxSize().background(colors.surface0), contentAlignment = Alignment.Center) {
        Box(Modifier.phase(move, spec, progress, motion.reduced)) {
            FrameContent(move)
        }
    }
}

@Composable
private fun FrameContent(move: Movement) {
    val colors = Studio.colors
    when (move) {
        Movement.BUBBLE -> {
            Text(
                "I’m on my way.",
                Modifier.background(colors.bubbleIn, Studio.shapes.bubble).padding(Studio.dimens.space12),
                color = colors.onBubbleIn,
            )
        }

        Movement.BANNER -> {
            Banner({ Icon(Icons.Bell, null) }, "Messages", "New message", "Inbox")
        }

        Movement.PIN -> {
            Icon(Icons.PinFilled, null, tint = colors.pin)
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

            Movement.BANNER -> {
                translationY = -HEIGHT.dp.toPx() * remaining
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
private const val MOUNTED_MOVEMENTS = 2
private const val STRIP_FRAMES = 3
private const val DRIFT = 232
private const val ARC = -180
private const val ORIGIN = 0
private const val ZERO = 0f
private const val HALF = 0.5f
private const val STANDARD = 1f
private const val START = 0L
private const val FIRST_FRAME = 16L
private const val MID_SPRING = 90L
private const val SETTLED = 500L
private const val MID_PRESS = 45L
private const val MID_PIN = 170L
private const val END_PIN = 420L
private const val HALF_FADE = 50L
private const val END_FADE = 100L
private const val MINIMUM_BYTES = 1L
private const val BYTE_LIMIT = 60_000L
private const val PIXEL_GROUP = 1_000L
