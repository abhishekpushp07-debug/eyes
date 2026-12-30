package studio.ui.settings.panel

import studio.kernel.StoryDate
import studio.panel.MissKind
import studio.panel.PanelDay
import studio.panel.PanelLine
import studio.panel.PanelRecord
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import java.time.LocalDate

/** A sentence that is still to be said in his language, and what stands in its places. */
internal data class Said(
    val key: String,
    val places: List<Pair<String, String>> = emptyList(),
)

/** One thing that was written down, in the words of a person. */
internal data class PageRow(
    val at: PanelLine,
    val day: PanelDay,
    val said: List<Said>,
)

/** Written as every other date on this phone: `4 Oct 2024`. */
internal fun PanelDay.shown(): String =
    LocalDate.ofEpochDay(number.toLong()).run { StoryDate(year, monthValue, dayOfMonth) }.format()

/** Everything a record holds is said. Two records that differ never look the same on the page. */
internal fun PanelRecord.row(): PageRow = PageRow(at, day, sentences())

private fun PanelRecord.sentences(): List<Said> =
    when (this) {
        is PanelRecord.Left -> {
            listOf(Said(P57PageWords.ROW_LEFT))
        }

        is PanelRecord.Stop -> {
            listOf(Said(PanelKeys.of(away)))
        }

        is PanelRecord.Miss -> {
            misses()
        }

        is PanelRecord.Solved -> {
            listOf(solved())
        }

        is PanelRecord.Lost -> {
            listOfNotNull(P57PageWords.ROW_LOST, why?.let(PanelKeys::of)).map { Said(it) }
        }

        is PanelRecord.Answer -> {
            asked()
        }

        is PanelRecord.Broken -> {
            listOf(Said(PanelKeys.of(how)))
        }

        is PanelRecord.Finished -> {
            listOf(Said(P57PageWords.ROW_FINISHED))
        }
    }

private fun PanelRecord.Answer.asked(): List<Said> =
    listOf(PanelKeys.of(question), answer?.let(PanelKeys::of) ?: P57PageWords.ROW_PASSED).map { Said(it) }

private fun PanelRecord.Solved.solved(): Said =
    if (hint == NO_HINT) Said(P57PageWords.ROW_SOLVED) else Said(P57PageWords.ROW_SOLVED_HINT, places("hint" to hint))

private fun PanelRecord.Miss.misses(): List<Said> =
    listOfNotNull(miss(), option?.let { Said(P57PageWords.ROW_MISS_WHICH, places("option" to it.inc())) })

private fun PanelRecord.Miss.miss(): Said {
    val key =
        when (how) {
            MissKind.OPTION -> P57PageWords.ROW_MISS_OPTION
            MissKind.TOOL -> P57PageWords.ROW_MISS_TOOL
            MissKind.PROOF -> P57PageWords.ROW_MISS_PROOF
            MissKind.TYPED -> P57PageWords.ROW_MISS_TYPED
        }
    return Said(key, places("nth" to nth))
}

private const val NO_HINT = 0

private fun places(place: Pair<String, Int>) = listOf(place.first to "${place.second}")
