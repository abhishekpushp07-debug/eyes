package studio.ui.phone.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import studio.kernel.CardId
import studio.kernel.ThreadId
import studio.ui.kit.Studio

internal val LocalCardReveals = staticCompositionLocalOf<CardReveals?> { null }

/** A timeline row can supply only its own printed quotation and title label. */
@Composable
public fun EarnedCardRow(
    thread: ThreadId,
    series: CardId,
    number: Int,
    text: String,
    label: String,
) {
    val card = remember(series, number, text) { PrintedCard(series.value, number, text) }
    val reveals = LocalCardReveals.current
    val cue = Studio.sounds.card
    val flip by produceState<Boolean?>(null, reveals, thread, card) {
        value = reveals?.claim(thread, EarnedCard(series, number, text), cue) == true
    }
    // Reserve the final row height before the first frame. Never flash the front before a flip.
    val layer = if (flip == null) Modifier.alpha(HIDDEN_ALPHA) else Modifier
    val style = cardInk(Studio.colors, Studio.type) { _, n -> "$label · $n" }
    key(flip == true) {
        renderCardRow(card, style, flip == true, layer)
    }
}

private const val HIDDEN_ALPHA = 0f
