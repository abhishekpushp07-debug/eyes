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
import kotlinx.coroutines.delay
import studio.apps.chat.timeline.QuotedLine
import studio.apps.chat.timeline.quoteBlock
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

@Composable
internal fun SendAttachment(
    proof: ConversationProof,
    nowMs: () -> Long,
    sent: (Boolean) -> Unit,
) {
    val attachment = proof.attached ?: return
    val done = rememberUpdatedState(sent)
    LaunchedEffect(proof, attachment) {
        val elapsed = (nowMs() - attachment.since).coerceAtLeast(NO_DELAY)
        delay((ProofFlow.SEND_MS - elapsed).coerceAtLeast(NO_DELAY))
        done.value(proof.advance(nowMs()))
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
