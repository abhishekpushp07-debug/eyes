package studio.script.compiler.paper

import studio.kernel.Problem
import studio.script.model.story.TornEdge

/** What a sheet cannot know about itself: whether the other sheets of its episode leave the question fair. */
internal object PaperChecks {
    fun problems(records: List<PaperRecord>): List<Problem> = twice(records) + tears(records) + envelopes(records)

    private fun twice(records: List<PaperRecord>): List<Problem> =
        records.groupBy(PaperRecord::file).values.flatMap { same ->
            same.drop(ONE).map { PaperIssue.BIND_PAPER_INVALID.at(it.ref, "Paper ${it.file} is written twice") }
        }

    /** A torn piece has one other half. Between it and every other piece light must stay, wherever the player shoves it. */
    private fun tears(records: List<PaperRecord>): List<Problem> =
        records.flatMapIndexed { index, piece ->
            val edge = piece.sheet.torn ?: return@flatMapIndexed emptyList()
            val doubles = records.filter { it.sheet.torn?.fits(edge) == true }.drop(ONE)
            val strangers = records.drop(index.inc()).filter { it.sheet.torn?.nearlyFits(edge) == true }
            (doubles + strangers).map {
                val told = "Paper ${it.file} is not the one other half of ${piece.file} but closes on it, or nearly"
                PaperIssue.STORY_PAPER_FALSE_FIT.at(it.ref, told)
            }
        }

    private fun TornEdge.nearlyFits(other: TornEdge): Boolean =
        !fits(other) && (-SLIPS..SLIPS).any { step -> touch(other, step * SLIP)?.let { it.gap < OPEN } == true }

    private fun envelopes(records: List<PaperRecord>): List<Problem> {
        val insides = records.filter { it.sheet.envelope }.map { it.sheet.size }
        if (insides.isEmpty()) return emptyList()
        return records.mapNotNull { letter ->
            val packet = letter.sheet.folds?.folded(letter.sheet.size) ?: return@mapNotNull null
            if (insides.any { it.holds(packet) }) return@mapNotNull null
            val told = "Paper ${letter.file} goes into no envelope: folded it is ${packet.width} by ${packet.height} mm"
            PaperIssue.BIND_PAPER_INVALID.at(letter.ref, told)
        }
    }

    private const val ONE = 1
    private const val SLIP = 0.005
    private const val SLIPS = 20 // A tenth of the edge to either side.
    private const val OPEN = 3 * TornEdge.CLOSED
}
