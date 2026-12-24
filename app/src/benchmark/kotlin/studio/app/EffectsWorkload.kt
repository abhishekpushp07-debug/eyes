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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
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
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.Haptics
import kotlin.math.cos
import kotlin.math.sin

/** Deterministic fixtures live only in the benchmark variant. */
@Composable
internal fun EffectsWorkload(
    scene: String,
    enabled: Boolean,
) {
    val metrics = LocalMetrics.current
    val allowance = LocalFxAllowance.current
    SideEffect(allowance, metrics) {
        Log.i("StudioGovernor", "allowance=$allowance reason=${metrics?.governor?.reason}")
    }
    val haptic = LocalHapticPlayer.current
    var touching by remember { mutableStateOf(false) }
    if (enabled && haptic != null) {
        LaunchedEffect(haptic) {
            repeat(MAX_BEATS) {
                if (!touching) haptic(Haptics.heartbeat)
                delay(BEAT_MS)
            }
        }
    }
    StudioTheme {
        val target = Modifier.fillMaxSize().semantics { contentDescription = "effects-$scene-$enabled" }
        val frame = if (enabled) Modifier.fx(Effects.GRADE, GradeParams({ PEAK })) else Modifier
        Box(frame.fillMaxSize().background(Studio.colors.surface0)) {
            if (scene == "chat") {
                Messages(target) { touching = it }
            } else {
                Photograph(target, enabled)
            }
        }
    }
}

@Composable
private fun Messages(
    target: Modifier,
    moving: (Boolean) -> Unit,
) {
    val position = rememberLazyListState(initialFirstVisibleItemIndex = MESSAGES.dec())
    LaunchedEffect(position) {
        androidx.compose.runtime
            .snapshotFlow { position.isScrollInProgress }
            .collect { moving(it) }
    }
    val colors = Studio.colors
    val dims = Studio.dimens
    val card = Studio.shapes.card
    LazyColumn(target, state = position) {
        items(count = MESSAGES, key = { it }, contentType = { it % KINDS }) { index ->
            val kind = index % KINDS
            val align =
                when (kind) {
                    PILL -> Alignment.Center
                    REPLY -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                }
            Box(Modifier.fillMaxWidth().padding(dims.space4), contentAlignment = align) {
                val label =
                    when (kind) {
                        PILL -> "Yesterday"
                        REPLY -> "Thanks 🙂"
                        PHOTO -> "Photo · 4:3"
                        else -> "Message $index. " + "Can you check the folder? ".repeat(index % LENGTH)
                    }
                val fill = if (kind == REPLY) colors.bubbleOut else colors.bubbleIn
                val inset = if (kind == PHOTO) dims.space32 else dims.space12
                Text(label, Modifier.background(fill, card).padding(inset))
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
private const val MESSAGES = 2_000
private const val KINDS = 7
private const val PILL = 0
private const val REPLY = 1
private const val PHOTO = 2
private const val LENGTH = 4
private const val PEAK = 1f
private const val START = 0f
private const val STEP = 0.08f
private const val SENSOR_MS = 33L
private const val BEAT_MS = 750L
private const val MAX_BEATS = 26
