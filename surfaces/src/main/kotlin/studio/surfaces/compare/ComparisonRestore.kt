package studio.surfaces.compare

import androidx.compose.runtime.saveable.mapSaver
import studio.engine.query.ArgumentView
import studio.engine.session.SessionState

/** One question of one evening, whatever he does on the way. That a story begun again finds nothing is the work of ToolMemory. Save only the player's pending choice. Consult the current question and visible sources again on restore. */
internal fun SessionState.comparisonKey(
    index: Int,
    view: ArgumentView,
): String {
    val page = episode
    val anchor = view.fields.label("reference").ifBlank { view.fields.label("tapOn") }
    return "${page.title.value}/${page.season.value}/${page.episode}/$index/$anchor"
}

internal fun ComparisonFrame.spotSaver(question: String) =
    mapSaver<ComparisonFrame>(
        save = { frame ->
            val spot = frame.ring.value
            if (spot == null) {
                emptyMap()
            } else {
                mapOf(OWNER to question, X to spot.x, Y to spot.y, OTHER to frame.elsewhere)
            }
        },
        restore = { saved ->
            val x = saved[X] as? Float
            val y = saved[Y] as? Float
            val other = saved[OTHER] as? Boolean
            if (question != saved[OWNER] || x == null || y == null || other == null) {
                null
            } else {
                takeIf { it.restore(ImagePoint(x, y), other) }
            }
        },
    )

internal fun ComparisonSelection.pickSaver(question: String) =
    mapSaver<ComparisonSelection>(
        save = { selection ->
            val id =
                selection.picker.selected
                    ?.item
                    ?.label()
                    ?.id
            if (id == null) emptyMap() else mapOf(OWNER to question, ITEM to id)
        },
        restore = { saved ->
            val item = picker.candidates.singleOrNull { it.label().id == saved[ITEM] }
            takeIf { question == saved[OWNER] && left != null && item != null && picker.pick(item) }
        },
    )

private const val OWNER = "prompt"
private const val ITEM = "candidate"
private const val X = "x"
private const val Y = "y"
private const val OTHER = "elsewhere"
