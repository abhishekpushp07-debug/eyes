package studio.ui.kit.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.MotionPath
import studio.ui.kit.tokens.MotionSpec
import studio.ui.kit.tokens.TokenNames

private fun ColorTokens.swatches() =
    listOf(
        surface0,
        surface1,
        surface2,
        surface3,
        onSurfaceHigh,
        onSurfaceMedium,
        onSurfaceLow,
        outline,
        accent,
        onAccent,
        danger,
        bubbleIn,
        bubbleOut,
        onBubbleIn,
        onBubbleOut,
        pill,
        link,
        proofRight,
        proofPartial,
        proofWrong,
        pin,
        paper,
        onPaper,
        scrim,
    )

@Composable
internal fun Palette() {
    val colors = Studio.colors
    val swatches = remember(colors) { colors.swatches() }

    val size = Studio.dimens
    val shape = Studio.shapes.pill
    Column(verticalArrangement = Arrangement.spacedBy(size.space8)) {
        for (pair in TokenNames.zip(swatches).chunked(TWO)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(size.space8)) {
                for ((name, color) in pair) {
                    Row(
                        Modifier.weight(FULL),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(size.space8),
                    ) {
                        Box(
                            Modifier
                                .size(
                                    size.space24,
                                ).background(color, shape)
                                .border(size.outline, colors.outline, shape),
                        )
                        Text(name, style = Studio.type.meta)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TypeScale() {
    val type = Studio.type
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
        Text("Title", style = type.title)
        Text("Header", style = type.header)
        Text("Body text", style = type.body)
        Text("Small body text", style = type.bodySmall)
        Text("Metadata", style = type.meta)
        Text("Action label", style = type.label)
        Text("Monospace", style = type.mono)
        Text("Narration", style = type.narration)
    }
}

private val symbols by lazy {
    with(Icons) {
        listOf(
            Back,
            Search,
            Send,
            Attach,
            Mic,
            Camera,
            Phone,
            Video,
            More,
            Pin,
            PinFilled,
            Check,
            DoubleCheck,
            Clock,
            Lock,
            Unlock,
            File,
            Folder,
            Image,
            Play,
            Pause,
            Info,
            Close,
            Chevron,
            Keyboard,
            Bell,
            Home,
            Grid,
            Compare,
            Timeline,
            Scale,
        )
    }
}

@Composable
internal fun Symbols() {
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space24)) {
        for (row in symbols.chunked(COLUMNS)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (symbol in row) Icon(symbol, symbol.name)
            }
        }
    }
}

@Composable
internal fun MotionPreview() {
    val m = Studio.motion
    Column {
        MotionRow("Bubble in", m.bubbleIn)
        MotionRow("Send", m.sendFly)
        MotionRow("Open app", m.appOpen)
        MotionRow("Close app", m.appClose)
        MotionRow("Sheet", m.sheetUp)
        MotionRow("Banner", m.bannerIn)
        MotionRow("Pill", m.pillIn)
        MotionRow("Pin", m.pinDrop)
        MotionRow("Sleep", m.screenSleep)
        MotionRow("Press", m.press)
    }
}

@Composable
private fun MotionRow(
    name: String,
    motion: MotionSpec,
) {
    val progress = remember(motion) { Animatable(FULL) }
    val scope = rememberCoroutineScope()
    val play = {
        scope.launch {
            progress.snapTo(START)
            progress.animateTo(FULL, motion.spec)
        }
        Unit
    }
    Pressable(play, Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(FULL), Studio.type.label)
            Text(
                motion.durationMs?.let { "$it ms" } ?: "Spring",
                style = Studio.type.meta,
                color = Studio.colors.onSurfaceMedium,
            )
            Icon(
                Icons.Play,
                null,
                Modifier.padding(start = Studio.dimens.space32).graphicsLayer {
                    val t = progress.value
                    val left = FULL - t
                    alpha = if (motion.fade) t.coerceIn(START, FULL) else FULL
                    scaleX = motion.fromScale + (FULL - motion.fromScale) * t
                    scaleY = scaleX
                    if (!motion.fade && motion.fromScale == FULL) translationX = -size.width * left
                    translationY =
                        if (motion.path == MotionPath.Arc) -size.height * t * left else motion.translation.toPx() * left
                },
                Studio.colors.accent,
            )
        }
    }
}

@Composable
internal fun TouchPreview() {
    val patterns =
        with(Studio.haptics) {
            listOf(
                "Tick" to tick,
                "Soft" to soft,
                "Confirm" to confirm,
                "Reject" to reject,
                "Thud" to thud,
                "Heartbeat" to heartbeat,
                "Ring" to ring,
            )
        }
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
        for ((name, pattern) in patterns) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(FULL), Studio.type.label)
                val length = pattern.fallbackTimingsMs.sum()
                val count = pattern.primitives.size
                val unit = if (count == SINGLE) "step" else "steps"
                Text("$count $unit · $length ms", style = Studio.type.meta)
            }
        }
    }
}

@Composable
internal fun SoundPreview() {
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
        for (row in Studio.sounds.all.chunked(TWO)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
                for (cue in row) Text(cue, Modifier.weight(FULL), Studio.type.meta)
            }
        }
    }
}

private const val SINGLE = 1
private const val TWO = 2
private const val COLUMNS = 6
private const val FULL = 1f
private const val START = 0f
