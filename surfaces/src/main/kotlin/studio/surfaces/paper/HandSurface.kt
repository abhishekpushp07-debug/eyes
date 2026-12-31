package studio.surfaces.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import studio.kernel.Lexicon
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.paper.Cut
import studio.ui.phone.paper.PairLooks
import studio.ui.phone.paper.PairStripView

/**
 * Two pages of handwriting. The player cuts a character out of one and the same out of the other, lays them on one another
 * and says whether one hand wrote both. Nothing on a page tells which letters can be cut out before he touches them.
 */
@Composable
internal fun PaperDesk.handSurface(table: HandTable = handTable()) {
    val papers = listOf(drawn(question.held), drawn(question.others.first()))
    val flights = remember(table) { Flights() }
    val words = looks(papers, table)
    var told by remember { mutableStateOf<String?>(null) }
    // A reader lifts a letter without a touch.
    LaunchedEffect(table.strip) { told = null }
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { flights.table = it.positionInRoot() }
            .everyTouch { told = null },
    ) {
        paperTable {
            BoxWithConstraints(Modifier.weight(UNIT).fillMaxWidth()) {
                if (maxWidth >= WIDE.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(BETWEEN.dp)) {
                        for (paper in papers) note(paper, table, flights, Modifier.weight(UNIT)) { told = it }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(BETWEEN.dp)) {
                        for (paper in papers) note(paper, table, flights, Modifier.weight(UNIT)) { told = it }
                    }
                }
                answered(told)
            }
            PairStripView(table.strip, words, table::takeOff) { cut, size ->
                inkCut(papers[if (cut.second) LATER else EARLIER], table.box(cut), size.landing(flights, cut))
            }
            answerPlace { verdict(table.proof(), P59Words.ONE_HAND, P59Words.TWO_HANDS) }
        }
        flights.now?.let { flight -> flying(papers[if (flight.cut.second) LATER else EARLIER], flight, flights) }
    }
}

/** What the strip says of the letters on it, and how much room each of them takes. */
@Composable
private fun PaperDesk.looks(
    papers: List<DrawnPaper>,
    table: HandTable,
): PairLooks<String> {
    val lex = Studio.lexicon
    val lying = lying(papers, table)
    val sheets = papers.map { it.ratio(image) }
    return remember(table, lex, sheets) {
        PairLooks(
            lex.text(P59Words.SAME_LETTER),
            table::name,
            { table.trait(it).look },
            { table.wide(it, sheets) },
            lying::of,
        )
    }
}

/** One of the two pages in its window. */
@Composable
private fun PaperDesk.note(
    paper: DrawnPaper,
    table: HandTable,
    flights: Flights,
    modifier: Modifier,
    tell: (String) -> Unit,
) {
    val lex = Studio.lexicon
    val second = paper.sheet === question.others.first()
    val pose = rememberSaveable(table, saver = SheetPose.Saver) { SheetPose() }
    val spots = remember(table) { table.spots(second) }
    val reach = with(LocalDensity.current) { FINGER.dp.toPx() }
    val still = Studio.reduceMotion
    val haptics = LocalHapticPlayer.current
    val (felt, back) = Studio.haptics.run { tick to soft }
    val away = flights.now?.takeIf { !it.stays && it.cut.second == second }
    val holes = (table.holes(second) + listOfNotNull(away?.place)).toImmutableList()
    val actions = table.actions(second, lex)
    sheetView(
        paper,
        pose,
        holes,
        modifier
            .fillMaxSize()
            .onGloballyPositioned { pose.corner = it.positionInRoot() }
            .semantics {
                contentDescription = paper.says
                customActions = actions
            },
    ) { finger ->
        val awaited =
            table.strip.open
                ?.takeIf { it.second != second }
                ?.id
        val spot = pose.nearest(finger, spots, reach, awaited)
        val stays = table.touched(spot, second) { word, name -> tell(lex.text(word, "name" to name)) }
        if (spot == null || stays == null) return@sheetView false
        haptics?.invoke(if (stays) felt else back)
        if (!still) {
            flights.now =
                Flight(Cut(spot.trait, second), spot.box, pose.box(spot.box).translate(pose.corner), stays)
        }
        stays || !still
    }
}

/** Whether the letter under the finger stays on the strip. Null when nothing is lifted out. [tell] says why it does not stay. */
private fun HandTable.touched(
    spot: Spot?,
    second: Boolean,
    tell: (word: String, name: String) -> Unit,
): Boolean? {
    if (spot == null || spot.box in holes(second)) {
        tell(if (spot == null) P59Words.LIFT_NOTHING else P59Words.LIFT_GONE, "")
        return null
    }
    val stays = lift(spot, second)
    if (!stays) strip.open?.let { tell(P59Words.LIFT_OTHER, name(it.id)) }
    return stays
}

/** Why a touch did nothing, over the foot of the papers, so that none of them moves for it. */
@Composable
private fun BoxScope.answered(told: String?) {
    val slip = Modifier.background(Studio.colors.surface3, Studio.shapes.card).padding(SLIP.dp)
    BasicText(
        told.orEmpty(),
        Modifier
            .align(Alignment.BottomCenter)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .then(if (told == null) Modifier else slip),
        Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
    )
}

/** [touched] is told of a finger as soon as it comes down, wherever it is and whoever takes it. */
private fun Modifier.everyTouch(touched: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touched()
        }
    }

/** The same game by words: each says what a trait looks like, and only what holds on the strip is offered. */
private fun HandTable.actions(
    second: Boolean,
    lex: Lexicon,
): List<CustomAccessibilityAction> =
    loose(second).map { trait ->
        val label = lex.text(P59Words.LIFT_LETTER, "name" to trait.name, "look" to trait.look)
        CustomAccessibilityAction(label) { lift(spots(second).first { it.trait == trait.id }, second) }
    }

private const val EARLIER = 0
private const val LATER = 1
private const val UNIT = 1f
private const val WIDE = 480
private const val BETWEEN = 12
private const val SLIP = 8
