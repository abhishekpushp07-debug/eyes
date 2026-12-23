package studio.apps.chat.composer

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.apps.chat.rememberControlAction

internal const val CHAT_TARGET_DP = 48
private const val LINE = 22
private const val MAX_LINES = 5
private const val HORIZONTAL = 10
private const val VERTICAL = 6
private const val GROW_MS = 150
private const val PULSE_MS = 170
private const val PULSE = 1.07f
private const val NORMAL = 1f
private const val INSET = 4
private const val TRAILING = 8
private const val RADIUS = 24
private const val ICON = 22
private const val CARET = "▏"
private const val ZERO = 0f
private const val TOP = 0.1f
private const val HALF = 0.5f
private const val BOTTOM = 0.9f
private const val STROKE_DP = 2
private const val LENS = 0.24f

internal data class ComposerStyle(
    val surface: Color,
    val input: Color,
    val accent: Color,
    val onAccent: Color,
    val text: TextStyle,
)

internal class ComposerActions(
    val tap: () -> Unit,
    val reduceMotion: Boolean,
    val pressed: () -> Float = { NORMAL },
    val onComposed: (() -> Unit)? = null,
)

@Composable
internal fun composer(
    selector: State<ComposerState>,
    words: ComposerWords,
    style: ComposerStyle,
    actions: ComposerActions,
    modifier: Modifier = Modifier,
) {
    actions.onComposed?.let { SideEffect(it) }
    val state = selector.value
    val field = remember(state, words) { state.field(words) }
    val growth = if (actions.reduceMotion) Modifier else Modifier.animateContentSize(tween(GROW_MS))
    Row(
        modifier
            .fillMaxWidth()
            .background(style.surface)
            .then(growth)
            .padding(VERTICAL.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(NORMAL)
                .background(style.input, RoundedCornerShape(RADIUS.dp))
                .heightIn(min = CHAT_TARGET_DP.dp)
                .padding(horizontal = HORIZONTAL.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            fieldText(field, style, Modifier.weight(NORMAL))
            if (state == ComposerState.Idle) inertIcons(style)
        }
        key(field.spoken, field.button, field.enabled) {
            sendButton(field, state is ComposerState.Ready, style, actions)
        }
    }
}

@Composable
private fun fieldText(
    field: ComposerField,
    style: ComposerStyle,
    modifier: Modifier,
) {
    val height = with(LocalDensity.current) { (LINE * MAX_LINES).sp.toDp() }
    BasicText(
        text = if (field.caret) field.visible + CARET else field.visible,
        style =
            style.text.copy(
                lineHeight = LINE.sp,
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            ),
        modifier =
            modifier
                .clearAndSetSemantics {
                    contentDescription = field.spoken
                    if (field.spoken.isNotEmpty()) liveRegion = LiveRegionMode.Polite
                }.padding(vertical = VERTICAL.dp)
                .heightIn(max = height)
                .verticalScroll(rememberScrollState(), enabled = false, reverseScrolling = true),
    )
}

@Composable
private fun sendButton(
    field: ComposerField,
    ready: Boolean,
    style: ComposerStyle,
    actions: ComposerActions,
) {
    val pulse = remember { Animatable(NORMAL) }
    LaunchedEffect(ready, actions.reduceMotion) {
        pulse.snapTo(NORMAL)
        if (ready && !actions.reduceMotion) {
            pulse.animateTo(PULSE, tween(PULSE_MS))
            pulse.animateTo(NORMAL, tween(PULSE_MS))
        }
    }
    Box(
        Modifier
            .padding(start = TRAILING.dp)
            .size(CHAT_TARGET_DP.dp)
            .clip(CircleShape)
            .then(sendTarget(field, actions.tap)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier.size(CHAT_TARGET_DP.dp).graphicsLayer {
                scaleX = pulse.value * actions.pressed()
                scaleY = scaleX
            },
        ) {
            drawCircle(if (ready) style.accent else style.input, size.minDimension * HALF - INSET.dp.toPx())
            val color = if (ready) style.onAccent else style.accent
            val end = center + Offset(ICON.dp.toPx() * HALF, ZERO)
            val span = ICON.dp.toPx()
            val width = STROKE_DP.dp.toPx()
            drawLine(color, end - Offset(span, span * HALF), end, width, StrokeCap.Round)
            drawLine(color, end - Offset(span, -span * HALF), end, width, StrokeCap.Round)
            drawLine(color, end - Offset(span, ZERO), end, width, StrokeCap.Round)
        }
    }
}

@Composable
private fun sendTarget(
    field: ComposerField,
    tap: () -> Unit,
): Modifier {
    val active =
        if (field.enabled) {
            rememberControlAction {
                tap()
                true
            }
        } else {
            null
        }
    val touch =
        if (active ==
            null
        ) {
            Modifier
        } else {
            Modifier.clickable(role = Role.Button) { if (!active()) return@clickable }
        }
    return Modifier
        .semantics {
            role = Role.Button
            contentDescription = field.button
            if (active == null) disabled() else onClick(action = active)
        }.then(touch)
}

@Composable
private fun inertIcons(style: ComposerStyle) {
    Canvas(Modifier.padding(end = TRAILING.dp).size(ICON.dp)) {
        val width = STROKE_DP.dp.toPx()
        drawLine(style.accent, Offset(size.width * TOP, center.y), Offset(size.width * BOTTOM, center.y), width)
        drawLine(style.accent, Offset(center.x, size.height * TOP), Offset(center.x, size.height * BOTTOM), width)
    }
    Canvas(Modifier.size(ICON.dp)) {
        val stroke = Stroke(STROKE_DP.dp.toPx())
        drawCircle(style.accent, radius = size.width * LENS, style = stroke)
        drawRect(style.accent, style = stroke)
    }
}
