package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import studio.script.model.story.PaperBox
import studio.ui.kit.Studio
import kotlin.math.roundToInt

/** Something on the page that can be touched now. It has no mark of its own until it is chosen. */
@Composable
public fun TouchPlace(
    place: PaperBox,
    says: String,
    chosen: Boolean,
    choose: () -> Unit,
) {
    val round = RoundedCornerShape(ROUND.dp)
    val colors = Studio.colors
    val ring = Modifier.background(colors.paper.copy(alpha = WASH), round).border(LINE.dp, colors.pen, round)
    Box(
        Modifier
            .lying(place)
            .then(if (chosen) ring else Modifier)
            .clickable(role = Role.Button, onClick = choose)
            .semantics {
                contentDescription = says
                selected = chosen
            },
    )
}

/** On its place of the page, and never too small for a finger. */
private fun Modifier.lying(place: PaperBox): Modifier =
    layout { measurable, room ->
        val least = TOUCH.dp.roundToPx()
        val width = (place.width * room.maxWidth).roundToInt().coerceAtLeast(least)
        val height = (place.height * room.maxHeight).roundToInt().coerceAtLeast(least)
        val body = measurable.measure(Constraints.fixed(width, height))
        layout(room.maxWidth, room.maxHeight) {
            val left = (place.x + place.width * HALF) * room.maxWidth - width * HALF
            val top = (place.y + place.height * HALF) * room.maxHeight - height * HALF
            body.place(left.roundToInt(), top.roundToInt())
        }
    }

private const val HALF = 0.5
private const val LINE = 1.5f
private const val WASH = 0.14f
private const val ROUND = 10
private const val TOUCH = 48
