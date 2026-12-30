package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import studio.script.model.story.PaperBox
import studio.ui.kit.Studio
import kotlin.math.roundToInt

/**
 * Something on the page that can be touched now. It has no mark of its own until it is chosen. Of two that lie over one another
 * the smaller one is on top. [sheet] says where in this room the whole page lies: a page that is brought closer grows, the line
 * around a place and the least room for a finger do not.
 */
@Composable
public fun TouchPlace(
    place: PaperBox,
    says: String,
    chosen: Boolean,
    sheet: (Size) -> Rect = { Rect(Offset.Zero, it) },
    choose: () -> Unit,
) {
    val round = RoundedCornerShape(ROUND.dp)
    val colors = Studio.colors
    val ring = Modifier.background(colors.paper.copy(alpha = WASH), round).border(LINE.dp, colors.pen, round)
    Box(
        Modifier
            .zIndex(WHOLE - (place.width * place.height).toFloat())
            .lying(place, sheet)
            .then(if (chosen) ring else Modifier)
            .clickable(role = Role.Button, onClick = choose)
            .semantics {
                contentDescription = says
                selected = chosen
            },
    )
}

/** On its place of the page, never too small for a finger and never over the edge, where the finger would lose a part of it. */
private fun Modifier.lying(
    place: PaperBox,
    sheet: (Size) -> Rect,
): Modifier =
    layout { measurable, room ->
        val page = sheet(Size(room.maxWidth.toFloat(), room.maxHeight.toFloat()))
        val least = TOUCH.dp.roundToPx()
        val width = (place.width * page.width).roundToInt().coerceAtLeast(least)
        val height = (place.height * page.height).roundToInt().coerceAtLeast(least)
        val body = measurable.measure(Constraints.fixed(width, height))
        layout(room.maxWidth, room.maxHeight) {
            val left = (place.x + place.width * HALF) * page.width - width * HALF
            val top = (place.y + place.height * HALF) * page.height - height * HALF
            body.place(
                (page.left + left.inside(page.width - width)).roundToInt(),
                (page.top + top.inside(page.height - height)).roundToInt(),
            )
        }
    }

/** A page can be narrower than a finger. Then the place begins where the page does. */
private fun Double.inside(room: Float): Double = coerceAtMost(room.toDouble()).coerceAtLeast(CORNER)

private const val HALF = 0.5
private const val WHOLE = 1f
private const val CORNER = 0.0
private const val LINE = 1.5f
private const val WASH = 0.14f
private const val ROUND = 10
private const val TOUCH = 48
