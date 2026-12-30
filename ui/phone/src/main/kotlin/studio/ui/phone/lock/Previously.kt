package studio.ui.phone.lock

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.engine.query.CaseFile.About
import studio.engine.query.CaseFile.Scene
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.envelope.Envelope
import studio.ui.phone.envelope.Seal
import studio.ui.phone.envelope.Spoken
import kotlin.math.abs

/** What stands around the moments: the time, how a picture is drawn, and the way back into the story. */
internal class PreviouslyPhone<C : Any>(
    val style: LockStyle<C>,
    val minute: StoryInstant?,
    val picture: @Composable (AssetId) -> Unit,
    val resume: () -> Unit,
)

/**
 * He has been away for some time. The [lock] lies there as ever, with one quiet line that opens the moments of his own road.
 * A touch or a swipe turns them like cards, and he can unlock on every one of them.
 */
@Composable
internal fun <C : Any> previouslySurface(
    state: PreviouslyState,
    phone: PreviouslyPhone<C>,
    lock: @Composable (line: @Composable () -> Unit) -> Unit,
) {
    val moment = state.moment
    Box(Modifier.turns(state)) {
        if (moment == null) {
            lock { if (state.offered) Line(state::turn) }
        } else {
            BackHandler(onBack = state::back)
            lockSurface(LockScreen(phone.minute, emptyList()), phone.behind(moment), widgets = {
                key(moment) { Moment(moment, state::turn) }
            }) { phone.resume() }
        }
    }
}

/** The picture of that day lies over the wallpaper and as dim, so there is a ground before it comes and when it never does. */
private fun <C : Any> PreviouslyPhone<C>.behind(moment: Scene): LockStyle<C> {
    val shown = moment.media ?: return style
    return LockStyle(style.card, style.heading, style.insertionMs) {
        style.wallpaper()
        picture(shown)
        Box(Modifier.fillMaxSize().background(Studio.colors.scrim))
    }
}

/** Only a clear swipe to the side turns a card. A slanted one is none, and the way up belongs to the lock. */
private fun Modifier.turns(state: PreviouslyState): Modifier =
    pointerInput(state) {
        var way = Offset.Zero
        detectHorizontalDragGestures(
            onDragStart = { way = Offset.Zero },
            onDragEnd = {
                val clear = abs(way.x) > maxOf(SWIPE.dp.toPx(), abs(way.y))
                if (state.moment != null && clear) state.swipe(way.x)
            },
        ) { change, by -> way += Offset(by, change.positionChangeIgnoreConsumed().y) }
    }

private fun PreviouslyState.swipe(way: Float) = if (way < STILL) turn() else back()

@Composable
private fun Line(open: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = Studio.dimens.minTouchTarget)
            .clickable(role = Role.Button, onClick = open)
            .padding(horizontal = Studio.dimens.space24),
        Alignment.Center,
    ) { Text(Studio.lexicon.text(P72Words.PREVIOUSLY), style = Studio.type.body, color = Color.White) }
}

@Composable
private fun Moment(
    moment: Scene,
    turn: () -> Unit,
) {
    val lex = Studio.lexicon
    val day = moment.day?.let { lex.text(P72Words.DAY, "number" to it.toString()) }
    val head = listOfNotNull(moment.from, day).joinToString(lex.text(LexKeys.MEDIA_SEPARATOR))
    val still = Studio.reduceMotion
    val away = remember { Animatable(if (still) STILL else ASIDE) }
    LaunchedEffect(away) { away.animateTo(STILL, MotionTokens.timed(TURN_MS)) }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = lex.text(P72Words.ON), role = Role.Button, onClick = turn)
            .graphicsLayer {
                translationX = away.value * SLIDE.dp.toPx()
                alpha = SEEN - away.value
            }.padding(vertical = Studio.dimens.space16),
        Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        if (head.isNotEmpty()) Text(head, style = Studio.type.bodySmall, color = Color.White)
        // The way up unlocks the phone, so words that are too long for it begin at their end.
        val scroll = rememberScrollState(Int.MAX_VALUE)
        Column(
            Modifier.weight(WHOLE, fill = false).fades(scroll).verticalScroll(scroll),
            Arrangement.spacedBy(Studio.dimens.space12),
        ) { Said(moment, day) }
        Icon(Icons.Chevron, null, Modifier.align(Alignment.End).size(Studio.dimens.space24), Color.White)
    }
}

/** Where the words go on, they grow pale towards the edge. A line that is cut through its letters looks like a mistake. */
private fun Modifier.fades(scroll: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val edge = FADE.dp.toPx()
        val above = Brush.verticalGradient(PALE, endY = edge)
        val below = Brush.verticalGradient(PALE.reversed(), size.height - edge, size.height)
        onDrawWithContent {
            drawContent()
            if (scroll.canScrollBackward) drawRect(above, blendMode = BlendMode.DstIn)
            if (scroll.canScrollForward) drawRect(below, blendMode = BlendMode.DstIn)
        }
    }

@Composable
private fun Said(
    moment: Scene,
    day: String?,
) {
    Spoken(moment.words, his = false)
    if (moment.about == About.SEALED) {
        val sealed = Studio.lexicon.text(P72Words.SEALED)
        Box(Modifier.fillMaxWidth().semantics { contentDescription = sealed }, Alignment.CenterEnd) {
            Envelope(day, { Seal.CLOSED })
        }
    } else {
        moment.answer?.let { Spoken(it.said, his = true) }
    }
}

private const val WHOLE = 1f
private const val STILL = 0f
private const val ASIDE = 1f
private const val SEEN = 1f
private const val TURN_MS = 220
private const val SLIDE = 48
private const val SWIPE = 48

/** About one line of the largest letters. */
private const val FADE = 32
private val PALE = listOf(Color.Transparent, Color.Black)
