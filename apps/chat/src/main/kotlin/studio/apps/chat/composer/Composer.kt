package studio.apps.chat.composer

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.apps.chat.rememberControlAction
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TypeTokens

internal const val CHAT_TARGET_DP = 48
private const val LINE = 22
private const val MAX_LINES = 5
private const val ALL_LINES = 8
private const val HORIZONTAL = 10
private const val VERTICAL = 6
private const val PULSE = 1.07f
private const val NORMAL = 1f
private const val INSET = 4
private const val TRAILING = 8
private const val RADIUS = 24
private const val ICON = 22
private const val CARET = "▏"
private const val CARET_DP = 2

@Immutable
internal data class ComposerStyle(
    val surface: Color,
    val input: Color,
    val accent: Color,
    val onAccent: Color,
    val text: TextStyle,
)

internal fun ColorTokens.composerStyle(type: TypeTokens): ComposerStyle =
    ComposerStyle(surface1, surface2, accent, onAccent, type.body.copy(color = onSurfaceHigh))

@Composable
internal fun studioComposerStyle(): ComposerStyle {
    val colors = Studio.colors
    val type = Studio.type
    return remember(colors, type) { colors.composerStyle(type) }
}

@Stable
internal open class ComposerActions(
    val tap: () -> Unit,
    val reduceMotion: Boolean,
    val pressed: () -> Float = { NORMAL },
    val travelling: () -> Boolean = { false },
    val onComposed: (() -> Unit)? = null,
) {
    /** One more button between the words and Send. */
    open val beside: @Composable () -> Unit = {}

    /**
     * He decides about these words, so he reads them from their beginning. They have more lines, and he can move what is
     * still too long for them. Any others show their end, as while they are typed.
     */
    open val reads: Boolean = false
}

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
    val growth = composerResize(actions.reduceMotion)
    val source = LocalFlight.current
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
                .onPlaced { source?.field = it }
                .background(style.input, RoundedCornerShape(RADIUS.dp))
                .heightIn(min = CHAT_TARGET_DP.dp)
                .padding(horizontal = HORIZONTAL.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state != ComposerState.Idle || !actions.travelling()) {
                fieldText(field, style, actions.reads, Modifier.weight(NORMAL))
                if (state == ComposerState.Idle) inertIcons(style)
            }
        }
        actions.beside()
        // A press belongs to the words it was made for, not to how they are said.
        key(field.sends, field.button) {
            sendButton(field, state is ComposerState.Ready, style, actions)
        }
    }
}

@Composable
private fun fieldText(
    field: ComposerField,
    style: ComposerStyle,
    reads: Boolean,
    modifier: Modifier,
) {
    val line = style.text.lineHeight.takeIf { it.isSp } ?: LINE.sp
    val height =
        with(LocalDensity.current) {
            lineHeight(style.text.fontSize, line) *
                if (reads) ALL_LINES else MAX_LINES
        }
    val said =
        modifier.clearAndSetSemantics {
            contentDescription = field.spoken
            if (field.spoken.isNotEmpty()) liveRegion = LiveRegionMode.Polite
        }
    val rest = field.caret?.rest
    Box(
        said
            .padding(vertical = VERTICAL.dp)
            .heightIn(max = height)
            .verticalScroll(rememberScrollState(), enabled = reads, reverseScrolling = !reads),
    ) {
        val laid = remember { mutableStateOf<TextLayoutResult?>(null) }
        val pale = Studio.colors.onSurfaceLow
        BasicText(
            text = remember(field, pale) { field.written(pale) },
            modifier =
                Modifier.drawBehind {
                    if (rest != null) laid.value?.let { caret(it, field.visible.length, style.accent) }
                },
            onTextLayout = { laid.value = it },
            style =
                style.text.copy(
                    lineHeight = line,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                ),
        )
    }
}

/** Drawn between two letters, where a caret that is a letter itself would push the others. */
private fun DrawScope.caret(
    words: TextLayoutResult,
    at: Int,
    color: Color,
) {
    if (at > words.layoutInput.text.length) return
    val place = words.getCursorRect(at)
    drawLine(color, place.topLeft, place.bottomLeft, CARET_DP.dp.toPx())
}

private fun ComposerField.written(pale: Color): AnnotatedString =
    buildAnnotatedString {
        append(visible)
        when (val rest = caret?.rest) {
            null -> if (caret != null) append(CARET)
            else -> withStyle(SpanStyle(pale)) { append(rest) }
        }
    }

/** A large font grows less the larger it is, and a line follows the letters in it, not its own number. */
private fun Density.lineHeight(
    letters: TextUnit,
    line: TextUnit,
): Dp = if (letters.isSp) letters.toDp() * (line.value / letters.value) else line.toDp()

@Composable
private fun sendButton(
    field: ComposerField,
    ready: Boolean,
    style: ComposerStyle,
    actions: ComposerActions,
) {
    val pulse = remember { Animatable(NORMAL) }
    val pulseSpec = Studio.motion.pillIn.spec
    LaunchedEffect(ready, actions.reduceMotion, pulseSpec) {
        pulse.snapTo(NORMAL)
        if (ready && !actions.reduceMotion) {
            pulse.animateTo(PULSE, pulseSpec)
            pulse.animateTo(NORMAL, pulseSpec)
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
        val face = if (ready) style.accent else style.input
        val ink = if (ready) style.onAccent else style.accent
        Box(
            Modifier
                .size(CHAT_TARGET_DP.dp)
                .graphicsLayer {
                    scaleX = pulse.value * actions.pressed()
                    scaleY = scaleX
                }.padding(INSET.dp)
                .background(face, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Send, null, Modifier.size(ICON.dp), ink) }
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
    Icon(Icons.Attach, null, Modifier.padding(end = TRAILING.dp).size(ICON.dp), style.accent)
    Icon(Icons.Camera, null, Modifier.size(ICON.dp), style.accent)
}
