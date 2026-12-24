package studio.apps.chat.timeline

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.apps.chat.rememberControlAction
import studio.ui.kit.tokens.MotionTokens

private const val DELETE_MS = 150
private const val BAR = 3
private const val INSET = 6
private const val SINGLE = 1

@Immutable
internal data class QuotedLine(
    val key: Long,
    val sender: String,
    val preview: String,
    val accent: Color,
)

@Composable
internal fun deletionFade(
    deleted: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit,
) {
    AnimatedContent(
        targetState = deleted,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(MotionTokens.timed(DELETE_MS)) togetherWith fadeOut(MotionTokens.timed(DELETE_MS))) using
                SizeTransform(clip = true) { _, _ -> snap(delayMillis = DELETE_MS) }
        },
        label = "chat.deletion",
    ) { removed -> content(removed) }
}

@Composable
internal fun messageDecoration(
    label: String,
    style: TextStyle,
    deleted: Boolean,
    glyph: (@Composable () -> Unit)? = null,
) {
    Row {
        if (glyph != null) {
            glyph()
        } else {
            BasicText(if (deleted) "×" else "→", Modifier.clearAndSetSemantics {}, style = style)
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
) = key(quote, jump) {
    val active =
        rememberControlAction {
            jump(quote.key)
            true
        }
    Column(
        Modifier
            .semantics { onClick(action = active) }
            .clickable(role = Role.Button) { if (!active()) return@clickable }
            .background(quote.accent)
            .padding(start = BAR.dp)
            .background(surface)
            .padding(INSET.dp),
    ) {
        BasicText(
            quote.sender,
            style = style.copy(color = quote.accent),
            maxLines = SINGLE,
            overflow = TextOverflow.Ellipsis,
        )
        BasicText(quote.preview, style = style, maxLines = SINGLE, overflow = TextOverflow.Ellipsis)
        pin()
    }
}
