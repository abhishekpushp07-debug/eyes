package studio.surfaces.timeline

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import studio.script.model.story.LaneId

/** One thread as it hangs in this frame. [words] is the ink of its captions. */
internal class HungThread(
    val column: Int,
    val strand: Strand,
    val captions: List<Caption>,
    val spot: ThreadSpot,
    val words: Float,
)

/** Draws one frame from what the view says now. Nothing is remembered here but the view and the desk. */
internal fun DrawScope.night(
    view: NightView,
    desk: NightDesk,
) {
    val axis = view.axis ?: return
    val strands = view.strands(axis, desk.room)
    val threads =
        view.shown(desk.columns.count).mapIndexed {
            column,
            lane,
            ->
            hang(view, desk, strands, column to lane)
        }
    with(desk.writing) {
        dayLine(axis, threads)
        rail(axis, desk.line)
    }
    with(desk.threads) { for (hung in threads) thread(hung.strand, hung.spot) }
    with(desk.writing) { for (hung in threads) captions(hung) }
    hand(view, desk, strands, threads)
}

/** What he holds or marks lies over everything else. */
private fun DrawScope.hand(
    view: NightView,
    desk: NightDesk,
    strands: Strands,
    threads: List<HungThread>,
) {
    val held =
        view.marks.holding.asked
            .map(view.turns::now)
    for (hung in threads) rings(strands, hung, held, desk.style.inks.mark)
    val mark = view.marks.silence?.let(view.turns::now) ?: return
    val hung = threads.firstOrNull { it.strand.lane.lane.id == mark.lane } ?: return
    with(desk.bracket) { bracket(mark, strands, hung, view.marks) }
}

/** While a silence is held its own words make room for the number, and the other threads step back. */
private fun DrawScope.hang(
    view: NightView,
    desk: NightDesk,
    strands: Strands,
    at: Pair<Int, LaneId>,
): HungThread {
    val (column, lane) = at
    val strand = strands.lanes.first { it.lane.lane.id == lane }
    val shift = view.axis?.top?.let(strands::height) ?: SILL
    val mark = view.marks.silence
    val back = mark?.nearness(view.marks.grown)?.toFloat() ?: NOTHING
    val (ink, words) = if (lane == mark?.lane) NOTHING to SOLID else FAR_INK to FAR_WORDS
    val hung = view.hung(strands, strand, shift)
    return HungThread(
        column,
        hung.strand,
        hung.captions,
        ThreadSpot(
            desk.columns
                .thread(column)
                .dp
                .toPx(),
            shift,
            SOLID - back * ink,
        ),
        SOLID - back * words,
    )
}

private const val SOLID = 1f
private const val NOTHING = 0f
private const val FAR_WORDS = 0.7f
private const val FAR_INK = 0.55f
private const val SILL = 0.0
