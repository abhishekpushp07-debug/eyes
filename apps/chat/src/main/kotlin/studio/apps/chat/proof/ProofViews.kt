package studio.apps.chat.proof

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.QuotedLine
import studio.apps.chat.timeline.quoteBlock
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** Use on every line of a conversation. The controller alone determines whether the quote is its anchor. */
@Composable
internal fun Modifier.attachEvidence(
    proof: ProofAttachment?,
    sequence: Int,
    picked: () -> Unit,
): Modifier {
    if (proof == null) return this
    val label = Studio.lexicon.text(LexKeys.EVIDENCE_ATTACH)
    val action = rememberControlAction { proof.swipe(sequence).also { if (it) picked() } }
    return semantics { customActions = listOf(CustomAccessibilityAction(label, action)) }
}

@Composable
internal fun SendAttachment(
    controller: ProofAttachment,
    nowMs: () -> Long,
    sent: (Boolean) -> Unit,
) {
    val attachment = controller.stage as? ProofStage.Attached ?: return
    val done = rememberUpdatedState(sent)
    LaunchedEffect(controller, attachment) {
        val elapsed = (nowMs() - attachment.since).coerceAtLeast(NO_DELAY)
        delay((ProofFlow.SEND_MS - elapsed).coerceAtLeast(NO_DELAY))
        done.value(controller.advance(nowMs()))
    }
}

@Composable
internal fun ProofQuote(
    quote: QuotedLine,
    jump: (Long) -> Unit,
    sent: Boolean = false,
    attachment: @Composable () -> Unit = {},
) {
    val surface = if (sent) Studio.colors.bubbleOut else Studio.colors.surface2
    val ink = if (sent) Studio.colors.onBubbleOut else Studio.colors.onSurfaceHigh
    val edge = if (sent) Alignment.End else Alignment.Start
    Column(Modifier.fillMaxWidth(), horizontalAlignment = edge) {
        Column(Modifier.background(surface, Studio.shapes.card).padding(Studio.dimens.space8)) {
            quoteBlock(quote, Studio.type.bodySmall.copy(color = ink), surface, jump, attachment)
        }
    }
}

@Composable
internal fun PatienceHeader(
    name: String,
    pips: PatiencePips?,
) {
    Row(
        Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(Studio.dimens.space16),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = Studio.type.header)
        PatienceIndicator(pips)
    }
}

@Composable
internal fun PatienceIndicator(pips: PatiencePips?) {
    val last = remember { androidx.compose.runtime.mutableStateOf(pips) }
    if (pips != null) SideEffect { last.value = pips }
    AnimatedVisibility(pips != null, enter = fadeIn(), exit = fadeOut()) {
        val value = pips ?: last.value ?: return@AnimatedVisibility
        Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space4)) {
            repeat(value.total) { index ->
                val tint = if (index < value.lit) Studio.colors.accent else Studio.colors.outline
                Box(Modifier.size(Studio.dimens.space8).background(tint, Studio.shapes.pill))
            }
        }
    }
}

private const val NO_DELAY = 0L
