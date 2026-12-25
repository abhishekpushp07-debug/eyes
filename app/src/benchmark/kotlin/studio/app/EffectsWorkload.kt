package studio.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import studio.apps.chat.BenchmarkConversation
import studio.render.fx.Effects
import studio.render.fx.LocalFxAllowance
import studio.render.fx.depth.DepthParams
import studio.render.fx.depth.ImageSurface
import studio.render.fx.depth.LocalTilt
import studio.render.fx.depth.Tilt
import studio.render.fx.fx
import studio.render.fx.grade.GradeParams
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import kotlin.math.cos
import kotlin.math.sin

/** Deterministic fixtures live only in the benchmark variant. */
@Composable
internal fun EffectsWorkload(
    host: RootHost,
    scene: String,
    enabled: Boolean,
) {
    val metrics = LocalMetrics.current
    val allowance = LocalFxAllowance.current
    SideEffect(allowance, metrics) {
        Log.i("StudioGovernor", "allowance=$allowance reason=${metrics?.governor?.reason}")
    }
    val startup by host.startup.collectAsState()
    if (startup == null) return
    if (enabled) {
        val player = LocalTitleFeedback.current ?: return
        LaunchedEffect(host, player) {
            // Allow the player to finish its initial reset before forcing the measured peak.
            withFrameNanos { }
            host.tension.reset(PEAK)
            player.wake.trySend(Unit)
            try {
                awaitCancellation()
            } finally {
                host.tension.reset()
                player.wake.trySend(Unit)
            }
        }
        if (host.tension.level.floatValue != PEAK) return
    }
    StudioTheme {
        val target = Modifier.fillMaxSize().semantics { contentDescription = "effects-$scene-$enabled" }
        val grade = GradeParams({ host.tension.level.floatValue })
        val frame = if (enabled) Modifier.fx(Effects.GRADE, grade) else Modifier
        Box(frame.fillMaxSize().background(Studio.colors.surface0)) {
            if (scene == "chat") {
                Box(target) { BenchmarkConversation() }
            } else {
                Photograph(target, enabled)
            }
        }
    }
}

private class Sweep : Tilt {
    var angle by mutableFloatStateOf(START)

    override fun subscribe(): () -> Unit = {}

    override fun read(): Offset = Offset(sin(angle), cos(angle))
}

@Composable
private fun Photograph(
    target: Modifier,
    enabled: Boolean,
) {
    val photo = remember { fixture(INK, SKY) }
    val depth = remember { fixture(BLACK, WHITE) }
    val tilt = remember { Sweep() }
    LaunchedEffect(tilt) {
        while (true) {
            delay(SENSOR_MS)
            tilt.angle += STEP
        }
    }
    // Drive identical draw requests for the control so the static photo has measurable frames.
    val frame = target.drawWithContent { if (tilt.angle.isFinite()) drawContent() }
    CompositionLocalProvider(LocalTilt provides tilt) {
        val map = remember(photo, depth) { DepthParams(photo, depth, ImageSurface.VIEWER) }
        val drawing = if (enabled) frame.fx(Effects.DEPTH, map) else frame
        Image(photo.asImageBitmap(), null, drawing, contentScale = ContentScale.FillBounds)
    }
}

private fun fixture(
    from: Int,
    to: Int,
): Bitmap {
    val image = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val paint = Paint()
    paint.shader = LinearGradient(START, START, STEP_X, STEP_Y, from, to, Shader.TileMode.MIRROR)
    Canvas(image).drawPaint(paint)
    return image
}

private const val WIDTH = 768
private const val HEIGHT = 1_280
private const val STEP_X = 220f
private const val STEP_Y = 110f
private const val INK = -15853790
private const val SKY = -4194305
private const val BLACK = -16777216
private const val WHITE = -1
private const val PEAK = 1f
private const val START = 0f
private const val STEP = 0.08f
private const val SENSOR_MS = 33L
