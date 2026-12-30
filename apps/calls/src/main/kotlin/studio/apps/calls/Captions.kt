package studio.apps.calls

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.action
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Text
import studio.ui.phone.call.LocalOnHold

private const val UNSEEN = 0f
private const val SEEN = 1f
private const val PALE = 0.4f
private const val ONE_BEFORE = 2
private const val NEWEST = 0
private const val LARGEST = 40
private const val LEADING = 1.3f

/**
 * What is being said, and what was said before it. A line comes whole, as a voice does. The newest one is always the
 * same node, so that a screen reader speaks it once and politely.
 */
@Composable
internal fun captions(
    words: List<Spoken>,
    modifier: Modifier,
    goOn: () -> Unit,
) {
    val now = words.lastOrNull() ?: return
    // Too long for a small screen with large words: the newest words are in sight, and the rest is above them. A new line
    // comes into sight by itself, also when he was reading further up (decision 151).
    val newest = remember(now.seq) { ScrollState(NEWEST) }
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(newest, reverseScrolling = true)
            .padding(horizontal = Studio.dimens.space24),
        Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        words.getOrNull(words.size - ONE_BEFORE)?.let {
            spoken(it, Studio.type.body, Studio.colors.onSurfaceMedium)
        }
        // Only a new line fades in. Whoever comes back to the call finds the words there.
        val first = remember { now.seq }
        val still = Studio.reduceMotion
        val light = remember(now.seq) { Animatable(if (still || now.seq == first) SEEN else UNSEEN) }
        val motion = Studio.motion
        val held = LocalOnHold.current
        LaunchedEffect(light, held) { light.animateTo(if (held) PALE else SEEN, motion.pillIn.spec) }
        // When he is back a screen reader finds her words changed again, and says them once more.
        val hold = Studio.lexicon.text(P64Words.ON_HOLD).takeIf { held }
        val hers = Modifier.liveRegion(polite = true).semantics { hold?.let { contentDescription = it } }
        val heard = if (now.voice == Spoken.Voice.Mine) Modifier else hers
        spoken(
            now,
            herWords(),
            Studio.colors.onSurfaceHigh,
            heard.action(Studio.lexicon.text(P64Words.GO_ON), goOn),
            Modifier.graphicsLayer { alpha = light.value },
        )
    }
}

/** Her last words are large. Where all letters are large already, a small phone would show one word of them in a line. */
@Composable
internal fun herWords(): TextStyle {
    val title = Studio.type.title
    val largest = with(LocalDensity.current) { LARGEST.dp.toSp() }
    return if (title.fontSize <= largest) title else title.copy(fontSize = largest, lineHeight = largest * LEADING)
}

/** Hers on the left, his on the right, and what happens around them in the hand of the story. */
@Composable
internal fun spoken(
    line: Spoken,
    style: TextStyle,
    color: Color,
    reads: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    val mine = line.voice == Spoken.Voice.Mine
    val you = Studio.lexicon.text(P64Words.YOU, "text" to line.text)
    val hand = if (line.voice == Spoken.Voice.Room) Studio.type.narration else style
    val placed = remember(hand, mine) { hand.copy(textAlign = if (mine) TextAlign.End else TextAlign.Start) }
    Column(modifier.fillMaxWidth()) {
        if (line.name != null) Text(line.name, style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
        val whole = reads.fillMaxWidth()
        Text(
            line.text,
            if (mine) whole.semantics { contentDescription = you } else whole,
            placed,
            color,
        )
    }
}
