package studio.surfaces.hearing

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

/** The line he answers, and side by side under it a place for each voice it takes. [reason] is what the bench says to an open join. */
@Composable
internal fun chainRow(
    claim: RecordRow?,
    chain: Chain,
    reason: String?,
    takeOut: (place: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = recordLook()
    Column(modifier.fillMaxWidth().background(Studio.colors.onPaper)) {
        if (claim != null) Box(Modifier.padding(horizontal = SIDE.dp)) { tornStrip(claim, look, look.ink.paper) }
        BoxWithConstraints {
            // Large letters need wide slips: then the row is pulled along, and never squeezed.
            val gaps = SIDE + SIDE + JOIN * (chain.links.size - ONE)
            val words = look.words("")
            val slip =
                with(LocalDensity.current) {
                    DpSize(
                        max((maxWidth - gaps.dp) / chain.links.size, words.fontSize.toDp() * SLIP_WIDTH),
                        lineOf(look.who) + lineOf(words) * WORD_LINES + (COLUMN + COLUMN + HAIR).dp,
                    )
                }
            slips(chain, reason, takeOut, look, slip)
        }
    }
}

@Composable
private fun slips(
    chain: Chain,
    reason: String?,
    takeOut: (place: Int) -> Unit,
    look: RecordLook,
    slip: DpSize,
) {
    val parted = chain.parted
    val joins = List(chain.links.size - ONE) { opened(parted != null && it in parted.first until parted.last) }
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .seenWhenLaid(chain.links, slip.width)
            .padding(horizontal = SIDE.dp, vertical = COLUMN.dp)
            .ringed(joins, look.ink),
        Arrangement.spacedBy(JOIN.dp),
    ) {
        chain.links.forEachIndexed { at, link ->
            val meant = parted == null || at == parted.first || at == parted.last
            val place = Modifier.size(slip).parting(joins, at, aside = opened(!meant))
            val number = arrayOf("number" to "${at + ONE}", "count" to "${chain.links.size}")
            if (link == null) {
                emptyPlace(Studio.lexicon.text(EMPTY, *number), look, place)
            } else {
                val said = Studio.lexicon.text(PROOF, *number, "title" to link.title, "words" to link.words)
                proof(link, look, place.takenOut(said, reason.takeIf { parted != null && meant }) { takeOut(at) })
            }
        }
    }
}

/** The answers in words may stand over the row, and a wide row begins with its first place. What he lays down is seen to lie there. */
@Composable
private fun Modifier.seenWhenLaid(
    links: List<ChainLink?>,
    slip: Dp,
): Modifier {
    // The row goes to the place and not the paper, which is not laid out yet when it comes to lie there.
    val sight = remember { BringIntoViewRequester() }
    val page = remember { mutableStateOf(links) }
    var high by remember { mutableIntStateOf(NONE) }
    val space = LocalDensity.current
    LaunchedEffect(links) {
        val before = page.value
        page.value = links
        val at =
            links.indices.firstOrNull { links[it] != null && links[it] != before.getOrNull(it) }
                ?: return@LaunchedEffect
        val place =
            with(
                space,
            ) { Rect(Offset((SIDE.dp + (slip + JOIN.dp) * at).toPx(), START), Size(slip.toPx(), high.toFloat())) }
        sight.bringIntoView(place)
    }
    return bringIntoViewRequester(sight).onSizeChanged { high = it.height }
}

@Composable
private fun opened(open: Boolean): State<Float> =
    animateFloatAsState(
        if (open) END else START,
        if (Studio.reduceMotion) snap() else MotionTokens.timed(OPENING_MS),
        label = "join",
    )

@Composable
private fun Modifier.takenOut(
    said: String,
    reason: String?,
    takeOut: () -> Unit,
): Modifier {
    // It says by itself that it lies there. As soon as the bench has spoken of it, the bench has the word.
    var tells by remember { mutableStateOf(reason == null) }
    LaunchedEffect(reason) { if (reason != null) tells = false }
    return clickable(onClickLabel = Studio.lexicon.text(OUT), role = Role.Button, onClick = takeOut)
        .semantics {
            contentDescription = said
            if (reason != null) stateDescription = reason
            if (tells && reason == null) liveRegion = LiveRegionMode.Polite
        }
}

@Composable
private fun proof(
    link: ChainLink,
    look: RecordLook,
    modifier: Modifier,
) = Column(
    modifier
        .background(look.ink.paper, PAPER_EDGE)
        .border(HAIR.dp, look.ink.hair, PAPER_EDGE)
        .padding(COLUMN.dp)
        .clearAndSetSemantics {},
) {
    // The name is what he compares: it has the first right to the room, and the words take the lines that are left.
    Text(link.title, Modifier, look.who, look.ink.quiet, maxLines = WORD_LINES, overflow = TextOverflow.Ellipsis)
    if (link.words.isNotEmpty()) {
        val style = look.words(link.words)
        Text(link.words, Modifier.weight(END), style, look.ink.words, overflow = TextOverflow.Ellipsis)
    }
}

/** Where a paper will lie: its outline on the wood. */
@Composable
private fun emptyPlace(
    said: String,
    look: RecordLook,
    modifier: Modifier,
) = Box(
    modifier
        .drawBehind {
            val dash = PathEffect.dashPathEffect(floatArrayOf(DASH.dp.toPx(), DASH.dp.toPx()))
            val edge = Stroke(HAIR.dp.toPx(), pathEffect = dash)
            drawRoundRect(look.ink.paper, cornerRadius = CornerRadius(HAIR.dp.toPx()), style = edge, alpha = FAINT)
        }.clearAndSetSemantics { contentDescription = said },
    Alignment.Center,
) {
    Text(Studio.lexicon.text(PLACE), Modifier, look.who, look.ink.paper.copy(alpha = DIM))
}

/** Two proofs of one voice move away from each other. One that lies between them is not meant and steps back. */
private fun Modifier.parting(
    joins: List<State<Float>>,
    at: Int,
    aside: State<Float>,
): Modifier =
    graphicsLayer {
        val before = if (at == NONE) START else joins[at - ONE].value
        val after = if (at == joins.size) START else joins[at].value
        translationX = (before - after) * PART.dp.toPx()
        alpha = END - aside.value * BACK
    }

/** A ring through every two neighbours. Where they are one voice it comes apart in the middle. */
private fun Modifier.ringed(
    joins: List<State<Float>>,
    ink: RecordInk,
): Modifier =
    drawWithCache {
        val wire = Stroke(WIRE.dp.toPx())
        val metal = lerp(ink.words, ink.paper, METAL)
        val step = (size.width + JOIN.dp.toPx()) / (joins.size + ONE)
        val radius = RING.dp.toPx()
        onDrawWithContent {
            drawContent()
            for (at in joins.indices) {
                val middle = Offset(step * (at + ONE) - JOIN.dp.toPx() * MIDDLE, size.height * MIDDLE)
                val apart = joins[at].value * PART.dp.toPx()
                halfRing(metal, middle.copy(x = middle.x - apart), radius, QUARTER, wire)
                halfRing(metal, middle.copy(x = middle.x + apart), radius, -QUARTER, wire)
            }
        }
    }

private fun DrawScope.halfRing(
    metal: Color,
    middle: Offset,
    radius: Float,
    from: Float,
    wire: Stroke,
) = drawArc(
    metal,
    from,
    QUARTER + QUARTER,
    false,
    middle - Offset(radius, radius),
    Size(radius + radius, radius + radius),
    style = wire,
)

private const val PLACE = "hearing.chain.place"
private const val EMPTY = "hearing.chain.empty"
private const val PROOF = "hearing.chain.proof"
private const val OUT = "hearing.chain.out"
private const val DIM = 0.76f
private const val FAINT = 0.4f
private const val MIDDLE = 0.5f
private const val WORD_LINES = 2
private const val JOIN = 10
private const val PART = 4
private const val SLIP_WIDTH = 7.4f
private const val BACK = 0.45f
private const val RING = 8
private const val WIRE = 2.5f
private const val METAL = 0.5f
private const val QUARTER = 90f
private const val DASH = 5
private const val OPENING_MS = 180
