package studio.surfaces.wall

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.script.model.ir.Target
import studio.script.model.story.FeedPicture
import studio.script.model.story.WallSpec
import studio.script.model.words.P54Words
import studio.surfaces.answer.Asked
import studio.surfaces.answer.forgets
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** One camera large, its seconds, five controls, and every camera on one line of time. */
@Composable
internal fun WallPage(
    question: String,
    state: WallState,
    look: WallLook,
    modifier: Modifier = Modifier,
    give: ((Target) -> Unit)? = null,
) {
    val motion = remember { WayMotion() }
    val asked = remember { Asked() }
    MoveAlong(state, motion)
    LaunchedEffect(state.playing) {
        if (!state.playing) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            withFrameMillis { now ->
                state.tick((now - last).coerceAtMost(LONGEST_TICK))
                last = now
            }
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .background(Studio.colors.surface0)
            .onPlaced { motion.page = it }
            .forgets(asked),
    ) {
        Column {
            Column(Modifier.padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space4)) {
                Text(question, style = Studio.type.body)
                TrailBar(state, look, asked, give)
            }
            FrontCamera(state, look, motion)
            CameraStrip(state, look)
            WallControls(state, Modifier.padding(vertical = Studio.dimens.space4))
            CameraLanes(state, look, motion, Modifier.weight(WHOLE))
        }
        ComingCamera(state, look, motion)
    }
}

@Composable
internal fun WallSpec.said(): String {
    val ends = span.starts + span.lengthMs / MINUTE_MS
    return Studio.lexicon.text(
        P54Words.CAMERAS,
        "count" to feeds.size.toString(),
        "from" to span.starts.clock.format(),
        "to" to ends.clock.format(),
    )
}

/** The camera in front. Where it has no picture it says so, and nothing turns or waits. */
@Composable
private fun FrontCamera(
    state: WallState,
    look: WallLook,
    motion: WayMotion,
) {
    val feed = (state.walk.now as? Way.Into)?.from ?: state.front
    val reduced = Studio.reduceMotion
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(SHAPE)
            .onPlaced { motion.front = it }
            .graphicsLayer { with(motion) { stepBack(reduced) } }
            .pointerInput(state) { detectTapGestures { state.walk.stay() } }
            .semantics { contentDescription = feed.label },
    ) {
        Spacer(
            Modifier.matchParentSize().graphicsLayer().drawBehind {
                val place = state.place
                camera(look, state.clock, feed, place, size.toRect())
                with(look.large) { print(state.clock, feed, place, INSET.dp.toPx(), state.hurrying) }
            },
        )
        Text(
            feed.label,
            Modifier
                .align(Alignment.TopEnd)
                .padding(INSET.dp)
                .background(Color.Black.copy(alpha = SHADE), Studio.shapes.pill)
                .padding(horizontal = INSET.dp),
            style = Studio.type.label,
            color = Color.White,
            maxLines = SINGLE,
        )
        if (state.walk.now is Way.Into) return@Box
        WaysOut(state)
        state.blind?.let { Unseen(it, Modifier.align(Alignment.Center)) }
    }
}

/** In its own words if the title gives some. Nobody taps on a dark picture and wonders. */
@Composable
private fun Unseen(
    picture: FeedPicture,
    modifier: Modifier,
) {
    val word = if (picture is FeedPicture.Dark) P54Words.DARK else P54Words.NO_RECORD
    Text(
        (picture as? FeedPicture.Dark)?.text ?: Studio.lexicon.text(word),
        modifier.padding(horizontal = Studio.dimens.space32),
        style = Studio.type.body.copy(textAlign = TextAlign.Center),
        color = Color.White,
    )
}

private const val SHAPE = 16f / 9f
private const val INSET = 8
private const val SHADE = 0.6f
private const val MINUTE_MS = 60_000L
private const val LONGEST_TICK = 100L
private const val SINGLE = 1
private const val WHOLE = 1f
