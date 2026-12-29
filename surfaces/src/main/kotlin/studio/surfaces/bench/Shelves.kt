package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.words.P62Words
import studio.ui.kit.Studio

/** From top to bottom. Only the [tools], which the thumb moves, may scroll. */
internal class Shelves(
    val recording: @Composable () -> Unit,
    val words: @Composable () -> Unit,
    val map: @Composable () -> Unit,
    val tools: @Composable () -> Unit,
    val key: @Composable () -> Unit,
)

/**
 * Where the glass is too low for everything, the recording shrinks first, down to [least]. Then the tools scroll in what is
 * left. The words keep their place and the key stays whole, for whoever needs large letters and hears nothing has no other way.
 */
@Composable
internal fun shelves(
    least: Dp,
    parts: Shelves,
    modifier: Modifier = Modifier,
) {
    val contents =
        listOf(parts.recording, parts.words, parts.map, parts.tools, parts.key).map<_, @Composable () -> Unit> { part ->
            { Box { part() } }
        }
    Layout(contents, modifier) { shelves, room ->
        val (recording, words, map, tools, key) = shelves.map { it.single() }
        val wide = Constraints.fixedWidth(room.maxWidth)

        fun upTo(high: Int) = wide.copy(maxHeight = high.coerceAtLeast(FIRST))
        val peek = PEEK.dp.roundToPx()
        val answers = key.measure(wide)
        val whole = map.measure(wide)
        val free = room.maxHeight - answers.height - whole.height
        val spare = free - least.roundToPx()
        val said = words.measure(upTo(spare - peek))
        val moved = tools.measure(upTo(maxOf(spare - said.height, peek)))
        val high = maxOf(free - said.height - moved.height, least.roundToPx())
        val tape = recording.measure(Constraints.fixed(room.maxWidth, high))
        layout(room.maxWidth, room.maxHeight) {
            var top = FIRST
            for (part in listOf(tape, said, whole, moved)) {
                part.place(FIRST, top)
                top += part.height
            }
            answers.place(FIRST, room.maxHeight - answers.height)
        }
    }
}

/** A place for the words that is as high as the fullest moment of the recording, so that nothing moves and no line is cut. */
@Composable
internal fun Modifier.wordsPlace(bench: SoundBench): Modifier {
    val measurer = rememberTextMeasurer()
    val style = Studio.type.body
    val hidden = Studio.lexicon.text(P62Words.SOMETHING)
    val margin = Studio.dimens.space12
    val place = remember(bench, measurer, style, hidden) { WordsPlace(bench, measurer, style, hidden) }
    return layout { words, room ->
        val lines = place.high(room.maxWidth, margin.roundToPx())
        val high = (lines + GAPS * GAP.dp.roundToPx()).coerceAtMost(room.maxHeight)
        val said = words.measure(Constraints.fixed(room.maxWidth, high))
        layout(said.width, said.height) { said.place(FIRST, FIRST) }
    }
}

private class WordsPlace(
    private val bench: SoundBench,
    private val measurer: TextMeasurer,
    private val style: TextStyle,
    private val hidden: String,
) {
    private var width: Int? = null
    private var high = FIRST

    fun high(
        width: Int,
        margin: Int,
    ): Int {
        if (width == this.width) return high
        this.width = width

        fun lines(
            text: String,
            beside: Int = NEXT,
        ) = measurer
            .measure(
                text,
                style,
                constraints = Constraints(maxWidth = width / beside - margin - margin),
            ).size.height
        val moments = bench.marks.flatMap { listOf(it.fromMs, it.toMs) }.distinct()
        high = maxOf(moments.maxOfOrNull { fullest(it, ::lines) } ?: FIRST, lines(hidden) + lines(LEAST_LINES))
        return high
    }

    /** The voice with everything that sounds beside it, or with the one line that stands for all of it. */
    private fun fullest(
        atMs: Long,
        lines: (String, Int) -> Int,
    ): Int {
        val lanes = bench.readable(atMs).groupBy { bench.layer(it)?.kind }

        fun lane(kind: LayerKind?) =
            lanes[kind].orEmpty().let { all ->
                all.maxOfOrNull { lines(it.text, all.size) }
                    ?: FIRST
            }
        val beside = lane(LayerKind.ROOM) + lane(LayerKind.BEHIND)
        return lane(null) + lane(LayerKind.VOICE) + maxOf(beside, if (beside > FIRST) lines(hidden, NEXT) else FIRST)
    }
}

/** A thumb finds the tools when at least one of them shows, with the edge of the next. */
private const val PEEK = 72

/** Between the voice, the room, what lies behind and the bar of something hidden. */
private const val GAPS = 3
private const val LEAST_LINES = "\n\n"
