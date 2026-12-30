package studio.surfaces.film

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import studio.engine.query.FilmQuestion.Ask
import studio.kernel.Lexicon
import studio.script.model.story.FilmThing
import studio.script.model.story.SpokenLine
import studio.script.model.story.spoken
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** Read before what lies above it on the page, the least [index] first: a picture tells a listener nothing. */
internal fun Modifier.readAt(index: Float): Modifier =
    semantics {
        isTraversalGroup = true
        traversalIndex = index
    }

/** First what this is and how long, then what a touch does, then the lines. */
@Composable
internal fun SpokenList(
    what: String,
    modifier: Modifier = Modifier,
    lines: @Composable ColumnScope.() -> Unit,
) {
    val space = Studio.dimens
    Column(modifier.readAt(SOON).verticalScroll(rememberScrollState()).padding(vertical = space.space4)) {
        val head =
            Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                }.padding(horizontal = space.space16, vertical = space.space4)
        Column(head) {
            Text(what, style = Studio.type.label)
            val how = Studio.lexicon.text(P54Words.LIST_HOW)
            Text(how, style = Studio.type.meta, color = Studio.colors.onSurfaceMedium)
        }
        lines()
    }
}

/** Where a line of a list lies, in frames or milliseconds, and [at] what the picture stands. */
@Stable
internal class SpokenPlace(
    private val range: LongRange,
    val at: () -> Long,
    val go: (Long) -> Unit,
    val time: (Long) -> String,
) {
    val here by derivedStateOf { at() in range }

    /** Where the next touch goes: to its beginning, and from there to its end. */
    val next by derivedStateOf { if (at() == range.first) range.last else range.first }
    val lasts: String get() = listOf(range.first, range.last).map(time).distinct().joinToString(" – ")
}

/** Said until he has touched a line. Its place stays, so that the second touch finds the same line as the first. */
@Composable
private fun HowToChoose(gone: Boolean) {
    val seen = if (gone) Modifier.alpha(NONE).clearAndSetSemantics {} else Modifier
    val inside = Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space16)
    Text(Studio.lexicon.text(P54Words.LIST_THING), seen.then(inside), Studio.type.meta, Studio.colors.onSurfaceHigh)
}

/** What is seen or heard, and when. A touch moves the picture and answers nothing. */
@Composable
internal fun SpokenRow(
    place: SpokenPlace,
    text: String,
    runs: Boolean,
    touched: () -> Unit = {},
) {
    val sight = remember { BringIntoViewRequester() }
    val here = place.here
    LaunchedEffect(here, runs) {
        // At the very beginning what stands above the lines is read first.
        if (!here || (!runs && place.at() == BEGIN)) return@LaunchedEffect
        withFrameNanos {} // Before its first frame it has no place yet.
        sight.bringIntoView()
    }
    val colors = Studio.colors
    val space = Studio.dimens
    val goes = place.time(place.next)
    Pressable(
        {
            touched()
            place.go(place.next)
        },
        Modifier.fillMaxWidth().bringIntoViewRequester(sight).semantics {
            selected = here
            // Not while it runs, or a listener would hear every frame.
            if (here && !runs) stateDescription = place.time(place.at())
            onClick(goes, null)
        },
    ) {
        val bar = Modifier.drawBehind { if (here) drawRect(colors.accent, size = Size(BAR.dp.toPx(), size.height)) }
        Column(bar.fillMaxWidth().padding(horizontal = space.space16, vertical = space.space4)) {
            Text(place.lasts, style = Studio.type.meta, color = colors.onSurfaceMedium)
            Text(text, style = Studio.type.body, color = if (here) colors.onSurfaceHigh else colors.onSurfaceMedium)
        }
    }
}

/** What can be pointed at in the line above it: a thing, a way out, a camera, a hole. */
@Composable
internal fun SpokenChoice(
    label: String,
    chosen: Boolean,
    press: () -> Unit,
) {
    val color = Studio.colors.accent
    Pressable(press, Modifier.fillMaxWidth().semantics { selected = chosen }) {
        val inside = Modifier.fillMaxWidth().padding(start = INSIDE.dp, end = Studio.dimens.space16)
        val bar = Modifier.drawBehind { if (chosen) drawRect(color, size = Size(BAR.dp.toPx(), size.height)) }
        Text(label, bar.then(inside), Studio.type.label, color)
    }
}

/** The film of a page as a list. Things are chosen in the line in which they are seen. */
@Composable
internal fun FilmSpoken(
    state: FilmPageState,
    answer: FilmAnswer?,
    trouble: String? = null,
) {
    val lines = remember(state) { state.spoken() }
    val words = Studio.lexicon
    val seconds = -(-state.film.size.frames).floorDiv(state.film.size.fps)
    val things = if (answer != null && Ask.THING in answer.asks) lines.withThings() else emptyList()
    var touched by remember(answer) { mutableStateOf(false) }
    SpokenList(words.text(P54Words.LIST_FILM, "seconds" to seconds.toString())) {
        if (trouble != null) Trouble(trouble, Modifier.padding(horizontal = Studio.dimens.space16))
        if (answer != null && Ask.THING in answer.asks) HowToChoose(gone = touched)
        for (line in lines) {
            SpokenRow(line.place, line.text(words), state.playing) { touched = true }
            if (answer == null || line !in things) continue
            for (thing in line.things) {
                val chosen by remember(answer, thing) { derivedStateOf { line.rings(answer, thing) } }
                SpokenChoice(thing.label, chosen) { line.point(answer, thing) }
            }
        }
    }
}

/** Lines can lie over one another. A thing is there once for each film, in the last line that has begun. */
private fun List<TakeLine>.withThings() =
    filter { it.things.isNotEmpty() && it.place.here }.groupBy { it.take }.map { (_, lines) -> lines.last() }

internal fun SpokenLine.said(words: Lexicon): String =
    who?.let { words.text(P54Words.SAYS, "name" to it, "text" to text) } ?: text

/** A line of one of the films, in frames of the first. With two takes the [number] of its film stands before it. */
private class TakeLine(
    private val state: FilmPageState,
    val take: FilmTake,
    private val line: SpokenLine,
    private val number: Int?,
) {
    val begins = state.leading(take, line.frames.first)
    val things: List<FilmThing> get() = line.things
    val place =
        SpokenPlace(
            begins.toLong()..maxOf(begins, state.leading(take, line.frames.last, late = false)),
            { state.frame.toLong() },
            { state.go(it.toInt()) },
            { state.film.size.time(it.toInt()) },
        )

    fun text(words: Lexicon): String {
        val said = line.said(words)
        return if (number == null) said else words.text(P54Words.SAYS, "name" to number.toString(), "text" to said)
    }

    fun rings(
        answer: FilmAnswer,
        thing: FilmThing,
    ): Boolean = answer.marks.thing == thing.id && answer.ringed(take) != null

    /** What comes later in this line is looked for: nobody has to find the frame in which it is there. */
    fun point(
        answer: FilmAnswer,
        thing: FilmThing,
    ) {
        state.stand()
        if (rings(answer, thing)) return answer.ring(take, null)
        if (thing.at(state.at(take)) == null) {
            line.frames.firstOrNull { thing.at(it) != null }?.let { state.go(state.leading(take, it)) }
        }
        answer.ring(take, thing.id)
    }
}

private fun FilmPageState.spoken(): List<TakeLine> =
    takes
        .flatMapIndexed { index, take ->
            val number = index.inc().takeIf { takes.size > ALONE }
            take.film.spoken().map { TakeLine(this, take, it, number) }
        }.sortedBy { it.begins }

/** The frame of the first film with which [take] stands on [frame], or right after it when [late], else before it. */
private fun FilmPageState.leading(
    take: FilmTake,
    frame: Int,
    late: Boolean = true,
): Int {
    val own = take.film.size.clock
    val first = film.size.clock
    if (take === takes.first() || own == null || first == null) return frame
    val near = first.frameAt(own.millisAt(frame))
    return if (late && own.frameAt(first.millisAt(near)) < frame) near.inc() else near
}

private const val SOON = -1f
private const val BEGIN = 0L
private const val ALONE = 1
private const val BAR = 3
private const val INSIDE = 32
private const val NONE = 0f
