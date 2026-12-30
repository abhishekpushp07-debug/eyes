package studio.surfaces.hearing

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon
import studio.surfaces.bench.goesOn
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.shell.PageBackHandler
import kotlin.math.roundToInt

/** What he has in his hands and before his eyes during one sitting. Nothing in here knows whether the room waits for something. */
@Stable
internal class HearingState(
    settled: Int,
) {
    val pen = RecordPen(settled)
    val table = Table()
    val hush = Hush(pen)

    /** The line of the record he answers. Without one it is what was just said. */
    var held: Int? by mutableStateOf(null)
        private set

    /** What the bench says to a paper that it does not take. */
    var word: String? by mutableStateOf(null)

    /** How long the record was when the bench said that something had passed. The page may not have drawn that line yet. */
    private var spokenAt = NONE

    /** What he meant to answer is over. He hears it, or he would think that the phone had not felt his finger. */
    fun passed(
        lexicon: Lexicon,
        lines: Int,
    ) {
        word = lexicon.text(PASSED)
        spokenAt = lines
    }

    /** The record is so long now: whatever the bench said before is over. */
    fun heard(lines: Int) {
        if (lines > spokenAt) word = null
    }

    /** The places under a claim that takes more than one proof. */
    var chain: Chain? by mutableStateOf(null)

    fun take(line: Int) {
        held = line.takeIf { it != held }
    }

    fun release() {
        held = null
    }
}

@Immutable
internal class HearingActs(
    /** The marked line of a paper, or all of it, put to one line of the record. */
    val lay: (paper: String, mark: Int?, line: Int?) -> Unit,
    val fetch: () -> Unit,
    val takeOut: (place: Int) -> Unit = {},
    /** Set while they speak and nobody asks him anything: a touch on the page lets them go on. */
    val goOn: (() -> Unit)? = null,
)

/** The room, the record and his table, always in this order and always all three. */
@Suppress("LongParameterList")
@Composable
internal fun hearing(
    sheet: RecordSheet,
    plan: RoomPlan,
    state: HearingState,
    acts: HearingActs,
    still: (@Composable () -> Unit)? = null,
    wall: WallTime? = null,
    /** A question of the phone lies over the lower part: what is left belongs to the words. */
    covered: Boolean = false,
    /** Which question the words belong to. Another one is read from its beginning. */
    asked: Int? = null,
    words: @Composable () -> Unit = {},
) {
    // Whoever has to hear the question lets the paper sink. It is in his hand again when the breath is over.
    val reading = state.table.reading.takeIf { sheet.breath == null }
    var rail by remember { mutableIntStateOf(NONE) }
    // The window is the first guess. From its first picture on the page knows how much of it is left.
    val window = LocalWindowInfo.current.containerSize.height
    var height by remember { mutableIntStateOf(window) }
    val folded = reading != null || covered || !hasPlace(height)
    Box(Modifier.fillMaxSize().onSizeChanged { height = it.height }.background(Studio.colors.surface0)) {
        Column {
            Box(
                Modifier.onSizeChanged { rail = it.height },
            ) { room(plan, folded, wall = wall, still = still) }
            Box(Modifier.weight(END).onlyMeant(reading?.id to asked)) {
                // A screen reader does not wander into what the paper covers.
                threeParts(
                    if (reading == null) Modifier else Modifier.clearAndSetSemantics {},
                    record = {
                        Column {
                            val place = Modifier.weight(END).padding(horizontal = SIDE.dp)
                            recordPage(sheet, state.pen, state.held, state::take, place, acts.goOn)
                        }
                    },
                    said = {
                        val open = asked != null || state.chain != null
                        if (open && !covered) whatHeCanSay(sheet, state, acts, asked, words)
                    },
                    edge = { if (!covered) lowerEdge(state, acts.fetch, sheet.breath) },
                )
                if (reading != null) paperInHand(reading, sheet.answered(state.held), state, acts)
            }
        }
        state.hush.paper?.let {
            // Leaving now would take back what he has laid down.
            PageBackHandler {}
            paperOnItsWay(it, state.table.markOn(it.id), state.hush) { rail }
        }
    }
}

/** The answers in words and the places for his proofs. The way down is shown where they go on. */
@Composable
private fun whatHeCanSay(
    sheet: RecordSheet,
    state: HearingState,
    acts: HearingActs,
    asked: Int?,
    words: @Composable () -> Unit,
) {
    val scroll = remember(asked) { ScrollState(NONE) }
    Column(Modifier.goesOn(scroll).verticalScroll(scroll)) {
        words()
        state.chain?.let { chainRow(sheet.answered(state.held), it, state.word, acts.takeOut) }
    }
}

/**
 * The [edge] with his papers has its place first. What can be [said] takes no more than its share of what is left and is scrolled
 * beyond that, and the [record] has the rest, so that he can always read, speak and lay down.
 */
@Composable
private fun threeParts(
    modifier: Modifier,
    record: @Composable () -> Unit,
    said: @Composable () -> Unit,
    edge: @Composable () -> Unit,
) = Layout({
    for (part in listOf(record, said, edge)) Box(propagateMinConstraints = true) { part() }
}, modifier.fillMaxSize()) { (record, said, edge), page ->
    val free = page.copy(minHeight = NONE)
    val foot = edge.measure(free)
    val left = page.maxHeight - foot.height
    val words = said.measure(free.copy(maxHeight = (left * SAID).roundToInt()))
    val lines = record.measure(Constraints.fixed(page.maxWidth, left - words.height))
    layout(page.maxWidth, page.maxHeight) {
        lines.place(NONE, NONE)
        words.place(NONE, lines.height)
        foot.place(NONE, page.maxHeight - foot.height)
    }
}

/** What lies under his thumb: his papers, over them the word of the bench, and for the length of one breath the word that stops it. */
@Composable
private fun lowerEdge(
    state: HearingState,
    fetch: () -> Unit,
    breath: Breath?,
) = Column {
    // Another word is another line. The reader is not told of words that changed under the paper in his hand.
    state.word?.let { key(it) { benchWord(it) } }
    Box {
        tableEdge(state.table, state.chain, fetch, if (breath == null) Modifier else Modifier.clearAndSetSemantics {})
        overHisPapers(breath)
    }
}

@Composable
private fun paperInHand(
    paper: TablePaper,
    against: RecordRow?,
    state: HearingState,
    acts: HearingActs,
) {
    val table = state.table
    val hands =
        remember(paper.id, against, state, acts) {
            PaperActs(table::mark, { acts.lay(paper.id, table.markOn(paper.id), against?.number) }, table::putBack)
        }
    PageBackHandler(table::putBack)
    openPaper(paper, table.markOn(paper.id), against, hands, Modifier.fillMaxSize().padding(horizontal = SIDE.dp))
}

/** Dry words on the edge of the table. No colour and no sign tells what they mean for him. */
@Composable
private fun benchWord(words: String) =
    Text(
        words,
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.onPaper)
            .padding(start = EDGE_ROOM.dp, top = COLUMN.dp, end = EDGE_ROOM.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        Studio.type.bodySmall,
        Studio.colors.paper,
    )

internal const val SIDE = 8
private const val PASSED = "hearing.bench.passed"

/** What he can say never takes more than this of the height that his papers leave. */
private const val SAID = 0.6f
