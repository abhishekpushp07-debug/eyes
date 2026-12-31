package studio.surfaces.wall

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import studio.script.model.story.TrailStep
import studio.script.model.words.P54Words
import studio.surfaces.answer.Asked
import studio.surfaces.answer.HeldAnswer
import studio.ui.kit.Studio
import studio.ui.kit.a11y.say
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/**
 * The way so far, a row of small pictures at the moments in which he was left, and the place kept free for the next
 * one. An arrow beside it takes the last off: a cross on the picture would read as a verdict. Until there is a way it says what the wall is, and it is as high as with one.
 */
@Composable
internal fun TrailBar(
    state: WallState,
    look: WallLook,
    asked: Asked,
    answers: WallAnswers,
) {
    val out = state.walk.now is Way.Out
    val walks =
        state.wall.feeds
            .any { it.exits.isNotEmpty() }
    val way = state.walk.trail.answer
    val answer = answers.camera(state)
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (walks) HIGH.dp else NONE.dp),
        Arrangement.spacedBy(GAP.dp),
        Alignment.CenterVertically,
    ) {
        if (way == null && !out) {
            val room = Modifier.weight(ALL, fill = false)
            Text(state.wall.said(), room, style = Studio.type.meta, color = Studio.colors.onSurfaceMedium)
        } else {
            Trail(state, look, Modifier.weight(ALL))
        }
        if (answer == null || out) return@Row
        if (way != null) {
            Pressable(state.walk::back, description = Studio.lexicon.text(P54Words.TRAIL_BACK)) {
                Icon(Icons.Reply, null, tint = Studio.colors.onSurfaceMedium)
            }
        }
        val give = answers.give ?: return@Row
        HeldAnswer(Studio.lexicon.text(P54Words.GIVE), answer, asked, Modifier.widthIn(max = GIVING.dp), give)
    }
}

@Composable
private fun Trail(
    state: WallState,
    look: WallLook,
    modifier: Modifier,
) {
    val out = state.walk.now is Way.Out
    val walked = state.walk.trail.steps
    val steps = if (out && walked.lastOrNull()?.feed != state.front) listOf(TrailStep(state.front)) else walked
    // Opens at its end. From then on it moves there with every step.
    val scroll = rememberScrollState(Int.MAX_VALUE)
    LaunchedEffect(scroll.maxValue) { scroll.animateScrollTo(scroll.maxValue) }
    Row(
        modifier.horizontalScroll(scroll).say(Studio.lexicon.text(P54Words.TRAIL)),
        Arrangement.spacedBy(GAP.dp),
        Alignment.CenterVertically,
    ) {
        steps.forEachIndexed { index, step ->
            if (index > FIRST) Next()
            TrailPicture(state, look, step)
        }
        if (out) {
            Next()
            FreePlace()
        }
    }
}

@Composable
private fun Next() {
    Icon(Icons.Chevron, null, Modifier.size(MARK.dp), Studio.colors.onSurfaceMedium)
}

@Composable
private fun TrailPicture(
    state: WallState,
    look: WallLook,
    step: TrailStep,
) {
    Spacer(
        Modifier
            .size(WIDE.dp, TALL.dp)
            .clip(Round)
            .drawBehind { camera(look, state.clock, step.feed, step.left ?: state.place, size.toRect()) }
            .say(step.feed.label),
    )
}

@Composable
private fun FreePlace() {
    val color = Studio.colors.accent
    Spacer(
        Modifier.size(WIDE.dp, TALL.dp).drawBehind {
            val dash = PathEffect.dashPathEffect(floatArrayOf(DASH.dp.toPx(), DASH.dp.toPx()))
            val line = Stroke(LINE.dp.toPx(), pathEffect = dash)
            drawRoundRect(color, cornerRadius = CornerRadius(ROUND.dp.toPx()), style = line)
        },
    )
}

private const val ROUND = 5
private val Round = RoundedCornerShape(ROUND.dp)
private const val NONE = 0
private const val FIRST = 0
private const val ALL = 1f
private const val HIGH = 48
private const val GAP = 6
private const val WIDE = 54
private const val GIVING = 150
private const val TALL = 30
private const val MARK = 16
private const val DASH = 3
private const val LINE = 1
