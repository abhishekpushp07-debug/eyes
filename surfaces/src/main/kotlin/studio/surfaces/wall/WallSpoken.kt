package studio.surfaces.wall

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import studio.kernel.Lexicon
import studio.script.model.story.FeedPicture
import studio.script.model.story.LanePart
import studio.script.model.story.SpokenPart
import studio.script.model.story.WallFeed
import studio.script.model.story.WallSpec
import studio.script.model.story.minutes
import studio.script.model.story.spoken
import studio.script.model.words.P54Words
import studio.surfaces.film.SpokenChoice
import studio.surfaces.film.SpokenList
import studio.surfaces.film.SpokenPlace
import studio.surfaces.film.SpokenRow
import studio.surfaces.film.said
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

/**
 * The camera in front as a list: what is seen by time, the ways out where the picture stands, and its clock. The times
 * are those of the line, so that two cameras can be compared once a clock is set.
 */
@Composable
internal fun WallSpoken(
    state: WallState,
    modifier: Modifier,
) {
    val words = Studio.lexicon
    val front = state.front
    val clock = state.clock
    val lines = remember(state, clock, front, words) { state.told(words) }
    val now by remember(lines) { derivedStateOf { lines.indexOfLast { it.hole == null && it.from <= state.place } } }
    val ends = clock.places.run { listOf(first, last.inc()) }.map(state.wall::time)
    val what =
        words.text(P54Words.LIST_CAMERA, "name" to front.label, "from" to ends.first(), "to" to ends.last())
    SpokenList(what, modifier) {
        Cameras(state)
        lines.forEachIndexed { index, line ->
            if (line.hole != null) {
                SpokenChoice(line.text, state.marked == line.hole) { state.mark(line.hole) }
            } else {
                SpokenRow(line.place, line.text, state.playing)
            }
            if (index == now) WaysOn(state)
        }
        ClockSteps(state, front)
    }
}

/** Every way out, whether anybody goes or not, and behind the one that is open the cameras he can come into. */
@Composable
private fun WaysOn(state: WallState) {
    val open = (state.walk.now as? Way.Out)?.exit
    for (exit in state.front.exits) {
        val name = Studio.lexicon.text(P54Words.WAY_OUT, "name" to exit.label)
        SpokenChoice(name, exit == open) { state.walk.leave(exit) }
        if (exit != open) continue
        for (feed in state.walk.behind) {
            val look = Studio.lexicon.text(P54Words.LOOK_IN, "name" to feed.label)
            SpokenChoice(look, chosen = false) { state.walk.choose(feed) }
        }
    }
}

/** Another view of the same moment. While a way out is open the next camera is chosen there. */
@Composable
private fun Cameras(state: WallState) {
    if (state.walk.now is Way.Out) return
    FlowRow(Modifier.padding(horizontal = Studio.dimens.space4)) {
        for (feed in state.wall.feeds) {
            val chosen = feed == state.front
            val color = if (chosen) Studio.colors.onSurfaceHigh else Studio.colors.accent
            Pressable(
                { state.walk.choose(feed) },
                Modifier.semantics { selected = chosen },
                description = Studio.lexicon.text(P54Words.LOOK_IN, "name" to feed.label),
            ) {
                Text(feed.label, Modifier.padding(horizontal = Studio.dimens.space12), Studio.type.label, color)
            }
        }
    }
}

/** The clock of this camera, a minute or a second at a time. What it says now is heard after every step. */
@Composable
private fun ClockSteps(
    state: WallState,
    feed: WallFeed,
) {
    val words = Studio.lexicon
    val space = Studio.dimens
    Column(Modifier.fillMaxWidth().padding(space.space16, space.space8)) {
        val said =
            Modifier.semantics(mergeDescendants = true) {
                heading()
                liveRegion = LiveRegionMode.Polite
            }
        Column(said) {
            Text(words.text(P54Words.CLOCK), style = Studio.type.label)
            SetBy(state, feed)
            // On the lanes everybody sees a hole the moment it is there, so it is heard at once.
            for (hole in state.lanes.holes) Text(state.wall.unseen(words, hole.minutes()), style = Studio.type.meta)
        }
        FlowRow {
            for (seconds in listOf(MINUTE, -MINUTE, SECOND, -SECOND)) {
                QuietButton(words.setBy(seconds), { state.slide.step(feed, seconds * SECOND_MS) })
            }
            QuietButton(words.text(P54Words.CLOCK_AS_IS), { state.slide.asItIs(feed) })
        }
    }
}

/** A line of the list with its place. A [hole] is no moment of this camera: a touch marks it on all of them. */
private class ToldLine(
    val from: Long,
    val text: String,
    val place: SpokenPlace,
    val hole: LanePart? = null,
)

private fun WallState.told(words: Lexicon): List<ToldLine> {
    val seen =
        clock.spoken(front).flatMap { part ->
            when (part) {
                is SpokenPart.Film -> told(part, words)
                is SpokenPart.Still -> listOf(line(part.from, part.until, still(part, words)))
            }
        }
    val holes = lanes.holes.map { line(it.from, it.until, wall.unseen(words, it.minutes()), it) }
    return (seen + holes).sortedBy { it.from }
}

/** A film without words is still somebody who moves, so it has a line that says what it is. */
private fun WallState.told(
    part: SpokenPart.Film,
    words: Lexicon,
): List<ToldLine> {
    val lane = lanes[front].first { it.holds(part.from) }
    val film = clock.films[lane.film] ?: return emptyList()
    val opens = lane.from - lane.cut
    val time = film.size.clock
    if (time == null || part.lines.isEmpty()) {
        // Where the wall begins or ends only a blink of it may be left, but it is there.
        val seconds = maxOf(SECOND, (part.until - part.from) / SECOND_MS)
        return listOf(line(part.from, part.until, words.text(P54Words.LIST_FILM, "seconds" to seconds.toString())))
    }
    return part.lines.map { (at, line) ->
        line(at, minOf(part.until, opens + time.millisAt(line.frames.last).inc()), line.said(words))
    }
}

private fun WallState.line(
    from: Long,
    until: Long,
    text: String,
    hole: LanePart? = null,
): ToldLine {
    val go = { to: Long ->
        pause()
        go(to)
    }
    return ToldLine(from, text, SpokenPlace(from..<maxOf(until, from.inc()), { place }, go, wall::time), hole)
}

private fun WallState.still(
    part: SpokenPart.Still,
    words: Lexicon,
): String {
    val until = wall.time(part.until)
    return when (val picture = part.picture) {
        is FeedPicture.Dark -> picture.text ?: words.text(P54Words.DARK_UNTIL, "time" to until)
        FeedPicture.Outside -> words.text(P54Words.NO_RECORD)
        else -> words.text(P54Words.QUIET_UNTIL, "time" to until)
    }
}

/** To the second, as on the line and not as this camera prints it. */
private fun WallSpec.time(place: Long): String {
    val seconds = (span.starts.epochMinute * MINUTE + place / SECOND_MS).mod(DAY)
    return listOf(seconds / HOUR, seconds / MINUTE % MINUTE, seconds % MINUTE).joinToString(":") {
        it.toString().padStart(TWO, '0')
    }
}

private const val SECOND = 1L
private const val MINUTE = 60L
private const val HOUR = 3_600L
private const val DAY = 86_400L
private const val SECOND_MS = 1_000L
private const val TWO = 2
