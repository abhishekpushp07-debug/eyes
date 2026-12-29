package studio.surfaces.grounds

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.query.Cases
import studio.engine.query.OptionView
import studio.script.model.Contact
import studio.script.model.LexKeys
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.TitlePictures

/** One frame of the table. [offers] is for a player who cannot lay papers, and it is empty until he needs it. */
@Immutable
internal data class CaseSight(
    val listener: Contact,
    val board: Cases.Board,
    val laid: Laid,
    val papers: PersistentList<PaperSight>,
    val offers: PersistentList<OptionView> = persistentListOf(),
) {
    /** What he is about to say. Null while he has not chosen among several. */
    val words: String?
        get() {
            if (board.sentences.isEmpty()) return board.asked
            return board.sentences.firstOrNull { it.id == laid.sentence }?.words
        }

    val ready: Boolean get() = laid.waits && papers.isNotEmpty() && words != null
}

/** What a hand can do at the table. The state decides whether it may. */
@Stable
internal class CaseHands(
    val choose: (ClaimId) -> Unit = {},
    val take: (Target) -> Unit = {},
    val pick: () -> Unit = {},
    val fetch: () -> Unit = {},
    val say: () -> Unit = {},
)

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
    offers: () -> Unit = {},
) {
    var asks by remember { mutableStateOf(false) }
    val words = sight.words?.takeUnless { asks }
    val scroll = key(words == null) { rememberScrollState(if (words == null) FIRST else Int.MAX_VALUE) }
    FollowTheHand(sight.papers.size, scroll)
    val edge = Studio.dimens.space16
    val fades = Modifier.graphicsLayer { alpha = CLOSED - closing() }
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
                        EmptyPlace(sight.papers.isEmpty(), hands, fades.padding(top = edge))
                    }
                    if (sight.offers.isNotEmpty()) {
                        QuietButton(Studio.lexicon.text(LexKeys.DECISION_SHOW_OPTIONS), offers, fades)
                    }
                }
            }
        }
        PrimaryButton(
            Studio.lexicon.text(P72Words.SAY, "name" to sight.listener.name),
            hands.say,
            Modifier.padding(edge).fillMaxWidth().then(fades),
            enabled = sight.ready && words != null,
        )
    }
}

@Composable
private fun Papers(
    sight: CaseSight,
    hands: CaseHands,
    pictures: TitlePictures,
    closing: () -> Float,
) {
    PaperStack(closing) {
        sight.papers.forEach { paper ->
            key(paper.target) {
                LaidPaper(paper, sight.papers.size > LOOSE, pictures) { hands.take(paper.target) }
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

/** A new paper lies at the end of the stack. Show it, but never pull the table away when one is taken. */
@Composable
private fun FollowTheHand(
    count: Int,
    scroll: ScrollState,
) {
    val before = remember { intArrayOf(count) }
    val still = Studio.reduceMotion
    LaunchedEffect(count) {
        val more = count > before.single()
        before[FIRST] = count
        if (!more) return@LaunchedEffect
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
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
        sight.board.sentences.forEach { sentence ->
            val chosen = sentence.id == sight.laid.sentence
            val tap = Modifier.selectable(chosen, sight.laid.waits, Role.RadioButton) { choose(sentence.id) }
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
