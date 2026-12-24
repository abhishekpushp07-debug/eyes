package studio.ui.phone.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens

/** The shelf needs only the printed series ID, number and already-earned quotation. */
@Immutable
internal data class PrintedCard(
    val series: String,
    val number: Int,
    val text: String,
)

internal data class CardStyles<Series>(
    val heading: (Series, Int) -> String,
    val quote: (String) -> String,
    val title: TextStyle,
    val body: TextStyle,
    val paper: Color,
)

@Composable
internal fun renderCardShelf(
    cards: PersistentList<PrintedCard>,
    style: CardStyles<String>,
    modifier: Modifier = Modifier,
) {
    val ordered = remember(cards) { cards.distinctBy { it.number }.sortedBy { it.number } }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(SPACING.dp)) {
        items(ordered, key = { it.number }) { card -> renderCardRow(card, style, animateReveal = false) }
    }
}

@Composable
internal fun renderCardRow(
    card: PrintedCard,
    style: CardStyles<String>,
    animateReveal: Boolean,
    modifier: Modifier = Modifier,
) {
    val flip = animateReveal && !Studio.motion.reduced
    val tilt = remember(card.series, card.number) { Animatable(if (flip) EDGE_ON else FLAT) }
    LaunchedEffect(tilt, flip) {
        if (flip) tilt.animateTo(FLAT, MotionTokens.timed(FLIP_MS)) else tilt.snapTo(FLAT)
    }
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { rotationY = tilt.value }
            .background(style.paper, RoundedCornerShape(CORNER.dp))
            .padding(PAD.dp),
        verticalArrangement = Arrangement.spacedBy(SPACING.dp),
    ) {
        BasicText(style.heading(card.series, card.number), style = style.title)
        BasicText(style.quote(card.text), style = style.body)
    }
}

private const val EDGE_ON = -90f
private const val FLAT = 0f
private const val FLIP_MS = 280
private const val CORNER = 12
private const val PAD = 16
private const val SPACING = 8
