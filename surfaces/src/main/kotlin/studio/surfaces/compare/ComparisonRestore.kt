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
            val (scale, pan) = frame.pose.value
            val spot = frame.ring.value
            val ring = spot?.let { mapOf(X to it.x, Y to it.y, OTHER to frame.elsewhere) }.orEmpty()
            ring + mapOf(OWNER to question, CLOSE to scale, RIGHT to pan.x, DOWN to pan.y)
        },
        restore = { saved ->
            takeIf { question == saved[OWNER] }?.also { frame ->
                val point = saved.point(X, Y)
                val other = saved[OTHER] as? Boolean
                if (point != null && other != null) frame.restore(point, other)
                val scale = (saved[CLOSE] as? Float)?.takeIf(Float::isFinite)
                val pan = saved.point(RIGHT, DOWN)
                if (scale != null && pan != null) frame.pose.value = WHOLE.change(scale, pan.x, pan.y, WHOLE.pan)
            }
        },
    )

/** An older build may have saved less, and what is no number is no place. */
private fun Map<String, Any?>.point(
    x: String,
    y: String,
): ImagePoint? {
    val (right, down) = listOf(x, y).map { (this[it] as? Float)?.takeIf(Float::isFinite) ?: return null }
    return ImagePoint(right, down)
}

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
private const val CLOSE = "close"
private const val RIGHT = "right"
private const val DOWN = "down"
private const val NONE = 0f
private const val FITS = 1f
private val WHOLE = SharedTransform(FITS, ImagePoint(NONE, NONE))
