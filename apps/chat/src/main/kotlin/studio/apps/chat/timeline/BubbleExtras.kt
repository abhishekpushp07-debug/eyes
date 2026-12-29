package studio.apps.chat.timeline

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.list.excerpt
import studio.apps.chat.rememberControlAction
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens

private const val DELETE_MS = 150
private const val BAR = 3
private const val INSET = 6
private const val CLOSE_ICON_DP = 14
private const val SINGLE = 1

// Picker button states expand in place. Sent quotes navigate to their source.
internal enum class QuoteMode { PLAIN, COLLAPSED, EXPANDED, SENT }

@Immutable
internal data class QuotedLine(
    val key: Long,
    val sender: String,
    val preview: String,
    val accent: Color,
    val mode: QuoteMode = QuoteMode.PLAIN,
)

@Composable
internal fun deletionFade(
    deleted: Boolean,
    modifier: Modifier = Modifier,
    outgoing: Boolean = false,
    content: @Composable (Boolean) -> Unit,
) {
    AnimatedContent(
        targetState = deleted,
        contentAlignment = if (outgoing) Alignment.TopEnd else Alignment.TopStart,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(MotionTokens.timed(DELETE_MS)) togetherWith fadeOut(MotionTokens.timed(DELETE_MS))) using
                SizeTransform(clip = false) { _, _ -> snap(delayMillis = DELETE_MS) }
        },
        label = "chat.deletion",
    ) { removed -> content(removed) }
}

/** Only a visible replacement animates. A restored deletion never recovers earlier content. */
@Composable
internal fun visibleReplacement(
    item: Item,
    outgoing: Boolean,
    draw: @Composable (Item) -> Unit,
) {
    var previous by remember(item.seq) { mutableStateOf(item as? Item.Bubble) }
    if (item is Item.Bubble) SideEffect { previous = item }
    val before = previous
    if (before == null || item !is Item.Deleted) {
        draw(item)
        return
    }
    var replaced by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { replaced = true }
    deletionFade(replaced, outgoing = outgoing) { removed ->
        if (removed) {
            draw(item)
        } else {
            DisposableEffect(Unit) { onDispose { previous = null } }
            Box(Modifier.clearAndSetSemantics {}) { draw(before) }
        }
    }
}

/** The label, arrow and message share a surface and move as one source when the row animates. */
@Composable
internal fun forwardedMessage(
    label: String,
    outgoing: Boolean,
    modifier: Modifier,
    message: @Composable () -> Unit,
) {
    val colors = Studio.colors
    val surface = if (outgoing) colors.bubbleOut else colors.bubbleIn
    val ink = if (outgoing) colors.onBubbleOut else colors.onBubbleIn
    Column(modifier.background(surface, Studio.shapes.card).semantics { isTraversalGroup = true }) {
        Box(Modifier.padding(horizontal = Studio.dimens.space8).padding(top = Studio.dimens.space4)) {
            messageDecoration(label, Studio.type.meta.copy(color = ink), false)
        }
        message()
    }
}

@Composable
internal fun messageDecoration(
    label: String,
    style: TextStyle,
    deleted: Boolean,
    glyph: (@Composable () -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (glyph != null) {
            glyph()
        } else if (deleted) {
            Icon(Icons.Close, null, Modifier.size(CLOSE_ICON_DP.dp), style.color)
        } else {
            BasicText("→", Modifier.clearAndSetSemantics {}, style = style)
        }
        BasicText(
            label,
            Modifier.padding(start = INSET.dp),
            style = if (deleted) style.copy(fontStyle = FontStyle.Italic) else style,
        )
    }
}

@Composable
internal fun quoteBlock(
    quote: QuotedLine,
    style: TextStyle,
    surface: Color,
    jump: (Long) -> Unit,
    pin: @Composable () -> Unit = {},
) = key(quote.key, quote.sender, quote.preview, quote.accent, jump) {
    // Keep keyboard focus on the button. Retire only the action for the previous state.
    val active =
        key(quote.mode) {
            rememberControlAction {
                jump(quote.key)
                true
            }
        }
    val spoken = quote.proofLabel()
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = CHAT_TARGET_DP.dp)
            .semantics {
                onClick(action = active)
                if (spoken != null) contentDescription = spoken
                when (quote.mode) {
                    QuoteMode.EXPANDED -> collapse(action = active)
                    QuoteMode.COLLAPSED -> expand(action = active)
                    QuoteMode.PLAIN, QuoteMode.SENT -> Unit
                }
            }.clickable(role = Role.Button) { if (!active()) return@clickable }
            .background(quote.accent)
            .padding(start = BAR.dp)
            .background(surface)
            .padding(INSET.dp),
    ) {
        val senderStyle = style.copy(color = quote.accent)
        if (quote.mode == QuoteMode.SENT || quote.mode == QuoteMode.COLLAPSED) {
            excerpt(quote.sender, senderStyle)
            excerpt(quote.preview, style)
        } else {
            val lines = if (quote.mode == QuoteMode.EXPANDED) Int.MAX_VALUE else SINGLE
            BasicText(quote.sender, style = senderStyle, maxLines = lines, overflow = TextOverflow.Ellipsis)
            BasicText(quote.preview, style = style, maxLines = lines, overflow = TextOverflow.Ellipsis)
        }
        pin()
    }
}

@Composable
private fun QuotedLine.proofLabel(): String? {
    if (mode == QuoteMode.PLAIN) return null
    return Studio.lexicon.text(LexKeys.LIVE_ANNOUNCE, "sender" to sender, "body" to preview)
}
