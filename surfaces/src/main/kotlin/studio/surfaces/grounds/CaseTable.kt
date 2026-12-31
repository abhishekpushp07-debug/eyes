package studio.surfaces.grounds

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import studio.engine.query.OptionView
import studio.script.model.ir.ClaimId
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.TitlePictures
import studio.ui.phone.shell.PageBackHandler

/**
 * The listener looks at him from the top. His own words lie below, near his thumb, and every paper that he lays lifts
 * them towards the listener. [closing] runs from 0 to 1 while the papers come together. It is read in the layer only.
 */
@Composable
internal fun CaseTable(
    sight: CaseSight,
    hands: CaseHands,
    pictures: TitlePictures,
    closing: () -> Float = { OPEN },
    offer: (OptionView) -> Unit = {},
) {
    var asks by remember { mutableStateOf(false) }
    val words = sight.words?.takeUnless { asks }
    if (asks) PageBackHandler { asks = false }
    val scroll = key(words == null) { rememberScrollState(if (words == null) FIRST else Int.MAX_VALUE) }
    FollowTheHand(sight.papers.size, sight.laid.lacks || sight.offers.isNotEmpty(), scroll)
    val edge = Studio.dimens.space16
    Column(Modifier.fillMaxSize().lamp()) {
        Column(
            Modifier.weight(FILL).verticalScroll(scroll).padding(horizontal = edge),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Listener(sight, Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space12), pictures)
            if (words == null) {
                Sentences(sight) {
                    hands.choose(it)
                    asks = false
                }
            } else {
                Column(Modifier.padding(bottom = Studio.dimens.space4)) {
                    Sentence(words, sight.board.sentences.size > SINGLE && sight.laid.waits) { asks = true }
                    Papers(sight, hands, pictures, closing)
                    if (sight.papers.size < sight.board.most) {
                        EmptyPlace(
                            sight.papers.isEmpty(),
                            sight.laid.lacks,
                            hands,
                            Modifier.padding(top = edge).fades(closing),
                        )
                    }
                    Offers(sight, Modifier.fades(closing), offer)
                }
            }
        }
        Foot(sight, words != null, hands, pictures, closing)
    }
}

/** Here he speaks, and here the listener speaks back. */
@Composable
private fun Foot(
    sight: CaseSight,
    chosen: Boolean,
    hands: CaseHands,
    pictures: TitlePictures,
    closing: () -> Float,
) {
    val foot = Modifier.padding(Studio.dimens.space16).fillMaxWidth()
    val refused = sight.laid.refused
    if (refused != null) {
        Refusal(refused, sight, pictures, foot)
        return
    }
    val say = Studio.lexicon.text(P72Words.SAY, "name" to sight.listener.name)
    PrimaryButton(say, hands.say, foot.fades(closing), enabled = sight.ready && chosen)
}

private fun Modifier.fades(closing: () -> Float): Modifier = graphicsLayer { alpha = CLOSED - closing() }

/** The writer's ways to say it. They stand there for everybody after the third refusal, and nothing says why. */
@Composable
private fun Offers(
    sight: CaseSight,
    modifier: Modifier,
    offer: (OptionView) -> Unit,
) {
    if (sight.offers.isEmpty()) return
    Column(modifier.padding(top = Studio.dimens.space16), Arrangement.spacedBy(Studio.dimens.space8)) {
        // By day the ground at the foot of the table has the colour of a chip, so each has an edge like a sentence.
        val edge = Modifier.border(Studio.dimens.outline, Studio.colors.outline, Studio.shapes.card)
        sight.offers.forEach { OptionChip(it.label, { offer(it) }, edge) }
    }
}

@Composable
private fun Papers(
    sight: CaseSight,
    hands: CaseHands,
    pictures: TitlePictures,
    closing: () -> Float,
) {
    val slide = Studio.moves(SLIDE_MS)
    val apart =
        sight.papers.map {
            key(it.target) {
                animateFloatAsState(if (it.target == sight.laid.strange) CLOSED else OPEN, slide, label = "apart")
            }
        }
    PaperStack(closing, { apart[it].value }) {
        sight.papers.forEach { paper ->
            key(paper.target) {
                val place = Modifier.showWhen(paper.target == sight.laid.strange && sight.offers.isEmpty())
                LaidPaper(paper, sight.papers.size > LOOSE, place, pictures) { hands.take(paper.target) }
            }
        }
    }
}

/** A pool of light over his words. Everything around it steps back. */
@Composable
private fun Modifier.lamp(): Modifier {
    val colors = Studio.colors
    val dark = Studio.dark
    return drawWithCache {
        val lit = lerp(colors.surface0, colors.paper, if (dark) GLOW else DAY)
        val rim = lerp(colors.surface0, if (dark) colors.scrim.copy(alpha = CLOSED) else colors.surface3, SHADE)
        val light = Brush.radialGradient(listOf(lit, rim), Offset(size.center.x, LAMP.dp.toPx()), size.height * REACH)
        onDrawBehind { drawRect(light) }
    }
}

/** The paper that the listener means may lie above the edge of a small screen. */
@Composable
private fun Modifier.showWhen(meant: Boolean): Modifier {
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(meant) { if (meant) place.bringIntoView() }
    return bringIntoViewRequester(place)
}

/** What is new or missing is at the end of the stack. Show it, but never pull the table away when a paper is taken. */
@Composable
private fun FollowTheHand(
    count: Int,
    below: Boolean,
    scroll: ScrollState,
) {
    val before = remember { intArrayOf(count) }
    val still = Studio.reduceMotion
    LaunchedEffect(count, below) {
        val more = below || count > before.single()
        before[FIRST] = count
        if (!more) return@LaunchedEffect
        // What is new has its height only once it was laid out, and until then the end is where it was before.
        withFrameNanos {}
        if (still) scroll.scrollTo(scroll.maxValue) else scroll.animateScrollTo(scroll.maxValue)
    }
}

@Composable
private fun Listener(
    sight: CaseSight,
    modifier: Modifier,
    pictures: TitlePictures,
) {
    Column(
        modifier.semantics(mergeDescendants = true) { heading() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
    ) {
        val side = if (sight.papers.size > LOOSE) LISTENS else FACE
        pictures.Face(sight.listener, side.dp)
        Text(sight.listener.name, style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
        if (sight.board.sentences.isNotEmpty()) {
            Text(
                sight.board.asked,
                style = Studio.type.body.copy(textAlign = TextAlign.Center),
            )
        }
    }
}

/** One thing after the other: first what he says, then what holds it. */
@Composable
private fun Sentences(
    sight: CaseSight,
    choose: (ClaimId) -> Unit,
) {
    val then = Studio.lexicon.text(P72Words.THEN)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
        sight.board.sentences.forEach { sentence ->
            val chosen = sentence.id == sight.laid.sentence
            val tap =
                Modifier.selectable(chosen, sight.laid.waits, Role.RadioButton) { choose(sentence.id) }.semantics {
                    onClick(then) {
                        choose(sentence.id)
                        true
                    }
                }
            Quote(sentence.words, chosen, Modifier, tap)
        }
    }
}

/** Only the one sentence lies there. With [several] a tap brings the others back. */
@Composable
private fun Sentence(
    words: String,
    several: Boolean,
    ask: () -> Unit,
) {
    val label = Studio.lexicon.text(P72Words.OTHER)
    val tap = if (several) Modifier.clickable(onClickLabel = label, role = Role.Button, onClick = ask) else Modifier
    Quote(words, true, Modifier.zIndex(ABOVE), tap)
}

/** His own words, in quotes, as they will be said. */
@Composable
private fun Quote(
    words: String,
    chosen: Boolean,
    modifier: Modifier,
    tap: Modifier,
) {
    val colors = Studio.colors
    val shape = Studio.shapes.bubble
    Text(
        Studio.lexicon.text(P72Words.QUOTE, "text" to words),
        modifier
            .fillMaxWidth()
            .heightIn(min = SENTENCE.dp)
            .clip(shape)
            .background(if (chosen) colors.bubbleOut else colors.surface1)
            .border(Studio.dimens.outline, if (chosen) colors.accent else colors.outline, shape)
            .then(tap)
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space16),
        style = Studio.type.header,
        color = if (chosen) colors.onBubbleOut else colors.onSurfaceHigh,
    )
}

internal const val OPEN = 0f
internal const val CLOSED = 1f
private const val FILL = 1f
private const val FIRST = 0
private const val SINGLE = 1
private const val ABOVE = 1f
private const val LOOSE = 4
private const val FACE = 72
private const val LISTENS = 56
private const val SENTENCE = 58
private const val LAMP = 160
private const val GLOW = 0.13f
private const val DAY = 0.9f
private const val SHADE = 0.55f
private const val REACH = 0.75f
