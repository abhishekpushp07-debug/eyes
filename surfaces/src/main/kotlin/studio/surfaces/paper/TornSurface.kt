package studio.surfaces.paper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import studio.script.model.ir.Target
import studio.script.model.story.TornEdge
import studio.script.model.words.P59Words
import studio.surfaces.answer.answerAction
import studio.surfaces.answer.answerBar
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.a11y.say
import studio.ui.kit.components.LocalHapticPlayer
import kotlin.math.abs

/** The piece on the table and where it lies when the page opens. */
@Immutable
internal class TornOpening(
    val piece: String? = null,
    val pose: TornPose = TornPose.DROPPED,
)

/** One piece is held, the others lie in the tray. No word says whether a piece is right: the light between the edges does. */
@Composable
internal fun PaperDesk.tornSurface(
    mine: TornEdge,
    opened: TornOpening = TornOpening(),
) {
    val held = question.held
    var chosen by rememberSaveable(key) { mutableStateOf(opened.piece) }
    val hand = remember(key) { TornHand() }
    val scope = rememberCoroutineScope()
    val time = if (Studio.reduceMotion) NOW else SETTLE_MS
    val pieces = question.others.map { drawn(it) }.toImmutableList()
    val loose = pieces.firstOrNull { it.sheet.file.value == chosen }
    paperTable {
        if (loose == null) {
            Box(Modifier.weight(UNIT).fillMaxWidth(), Alignment.Center) {
                drawn(held).cut(TornPiece(mine, held.size), HELD.dp, image, hand.aside.alone(time))
            }
            val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
            BasicText(Studio.lexicon.text(P59Words.START_TEAR), style = body)
        } else {
            key(loose.sheet.file) {
                val pair = TornPiece(mine, held.size) to TornPiece(checkNotNull(loose.sheet.torn), loose.sheet.size)
                val table =
                    rememberSaveable(key, saver = TornTable.saver(pair.first, pair.second)) {
                        TornTable(pair.first, pair.second, opened.pose)
                    }
                pair(table, drawn(held) to loose, hand, image) { submit(Target.File(loose.sheet.file)) }
            }
        }
        paperTray(pieces, chosen, { if (!hand.holds) chosen = it }) { paper, scale ->
            val piece = TornPiece(checkNotNull(paper.sheet.torn), paper.sheet.size)
            val id = paper.sheet.file.value
            val taken =
                Modifier
                    .tornTaken(hand, id) {
                        chosen = id
                        scope.launch { hand.grow(time) }
                    }.tornLed()
            paper.cut(piece, scale * paper.sheet.size.run { if (piece.level) width else height }, image, taken)
        }
    }
}

/** The button that laid the piece goes away with the touch. How it lies is said wherever the reader stands then. */
@Composable
private fun told(state: String) = Box(Modifier.say(state).liveRegion(polite = true).size(DOT.dp))

/** The two pieces share one scale, so that a tear of the same length looks the same. */
@Composable
private fun ColumnScope.pair(
    table: TornTable,
    papers: Pair<DrawnPaper, DrawnPaper>,
    hand: TornHand,
    image: @Composable (String) -> ImageBitmap?,
    submit: () -> Unit,
) {
    val (held, loose) = papers
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    val time = if (Studio.reduceMotion) NOW else SETTLE_MS

    fun hands(move: suspend TornTable.() -> Unit) {
        if (hand.holds) return
        table.moves(scope.launch { if (table.closes(move)) haptics?.invoke(tick) })
    }
    LaunchedEffect(hand) { hand.aside.go(time) }
    BoxWithConstraints(
        Modifier.weight(UNIT).fillMaxWidth().zIndex(hand.height),
        if (table.held.level) Alignment.TopCenter else Alignment.CenterStart,
    ) {
        val length = table.held.length(DpSize(maxWidth, maxHeight), table.loose)
        val (px, near) = with(LocalDensity.current) { length.toPx() to REACH.dp.toPx() }

        fun letGo() = hands { hand.rest { release(near / px, time) } }
        val start = if (table.held.level) START.dp else (maxWidth - length * table.whole) * MIDDLE
        val side = Modifier.along(table.held, start + length * table.place(table.held)).then(hand.aside.beside())
        held.cut(table.held, length, image, side)
        val state = table.says(near / px)
        loose.cut(
            table.loose,
            length,
            image,
            Modifier
                .along(table.loose, start + length * table.place(table.loose))
                .onPlaced {
                    val place = TornPlace(loose.sheet.file.value, table, it.positionInRoot(), it.size.toSize(), ::letGo)
                    hand.lies(place)
                }.tornPose(table, px, hand)
                .tornHands(table, px, hand) { reach -> hands { release(reach, time) } }
                .semantics { stateDescription = state },
        )
        told(state)
    }
    if (table.lies) {
        answerBar(loose.title, lex.text(P59Words.THIS_PIECE), body, submit)
    } else {
        answerAction(lex.text(P59Words.LAY), body) { hands { lay(time) } }
    }
}

private fun Modifier.along(
    piece: TornPiece,
    distance: Dp,
): Modifier = if (piece.level) offset(y = distance) else offset(x = distance)

/** The longest tear at which both pieces and a hand's breadth between them stay on the table. */
private fun TornPiece.length(
    room: DpSize,
    other: TornPiece,
): Dp {
    val across = depth + other.depth + AIR
    return if (level) {
        minOf(room.width * SIDE, room.height / across)
    } else {
        minOf(room.height * SIDE, room.width / across)
    }
}

/** Read at every step of the finger. Only another word is drawn and said anew. */
@Composable
private fun TornTable.says(reach: Float): String {
    val now by remember(this, reach) { derivedStateOf { word(reach) } }
    return Studio.lexicon.text(now)
}

/**
 * Where the light is says something of a piece that lies straight and in its place. A piece that lies otherwise lets light through
 * for that alone, the true half as well as a strange one, and then the words tell how it lies. [reach] is how far a hand may miss.
 */
private fun TornTable.word(reach: Float): String =
    when {
        !lies -> P59Words.PIECE_APART
        light == TornLight.NONE -> P59Words.EDGES_MEET
        crooked -> P59Words.PIECE_CROOKED
        abs(pose.slip) > reach -> P59Words.PIECE_ASIDE
        light == TornLight.MIDDLE -> P59Words.LIGHT_MIDDLE
        light == TornLight.START -> if (loose.level) P59Words.LIGHT_LEFT else P59Words.LIGHT_TOP
        else -> if (loose.level) P59Words.LIGHT_RIGHT else P59Words.LIGHT_BOTTOM
    }

@Composable
private fun DrawnPaper.cut(
    piece: TornPiece,
    length: Dp,
    image: @Composable (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val across = length * piece.depth
    val box = if (piece.level) DpSize(length, across) else DpSize(across, length)
    val name = says
    tornPiece(piece, modifier.semantics { contentDescription = name }.size(box)) { Face(image, Modifier.fillMaxSize()) }
}

private const val UNIT = 1f
private const val START = 0
private const val MIDDLE = 0.5f
private const val SIDE = 0.86f
private const val AIR = 0.12f
private const val HELD = 260
private const val NOW = 0
private const val SETTLE_MS = 180
private const val DOT = 4
