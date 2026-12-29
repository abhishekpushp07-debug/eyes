package studio.apps.files.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonObject
import studio.apps.files.evidenceButton
import studio.apps.files.fileActionButton
import studio.apps.files.readerColumn
import studio.engine.query.selectors
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.LocalArgumentLinks

/** What the phone does with a touched row. Null where nothing of the kind is open. */
@Immutable
internal class CallActions(
    val keep: ((CallAct.Keep) -> Unit)? = null,
    val answer: ((Target) -> Unit)? = null,
    val room: Boolean = true,
)

@Composable
internal fun callRows(
    paper: FoldedPaper,
    kept: ImmutableSet<Int>,
    actions: CallActions,
) {
    val record = paper.record
    val asked = actions.answer != null || LocalArgumentLinks.current?.offer(record.target(FIRST)) != null
    val state = CallState(paper.touched, kept.takeIf { actions.keep != null }, asked, actions.room)
    val tick = tick()
    val perform: (CallAct) -> Unit = { act ->
        tick()
        when (act) {
            is CallAct.Fold -> paper.fold(act.cell)
            is CallAct.Keep -> actions.keep?.invoke(act)
            is CallAct.Hold -> paper.hold(act.row)
        }
    }
    readerColumn(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        tabs(paper) { perform(CallAct.Fold(it)) }
        inHand(paper, actions)
        strip(record, Modifier.weight(FILL, fill = false)) {
            headings(paper)
            LazyColumn(state = paper.list) {
                items(paper.left, key = CallRow::number) { callRow(paper, it, state, perform) }
            }
        }
        // Under the paper: next to the last row when few are left, under the thumb when many are.
        record.keepLeft(state)?.let { all ->
            fileActionButton(Studio.lexicon.text(all), null) { perform(all) }
        }
    }
}

/** One tick in the hand for every act, in the moment the paper moves. */
@Composable
private fun tick(): () -> Unit {
    val player = LocalHapticPlayer.current
    val fallback = LocalHapticFeedback.current
    val tick = Studio.haptics.tick
    return { player?.invoke(tick) ?: fallback.performHapticFeedback(HapticFeedbackType.SegmentTick) }
}

/** What he touched stands above the paper. A touch takes it off. */
@Composable
private fun tabs(
    paper: FoldedPaper,
    letGo: (Cell) -> Unit,
) {
    if (paper.touched.isEmpty()) return
    val space = Studio.dimens
    FlowRow(
        Modifier.fillMaxWidth().background(Studio.colors.surface2).padding(horizontal = space.space8),
        horizontalArrangement = Arrangement.spacedBy(space.space8),
    ) {
        for (cell in paper.touched) {
            val value = paper.record.value(cell)
            val face = Modifier.padding(vertical = space.space4).background(Studio.colors.paper, Studio.shapes.card)
            Pressable({ letGo(cell) }, face, description = paper.record.off(cell)) {
                Row(Modifier.padding(horizontal = space.space12), verticalAlignment = Alignment.CenterVertically) {
                    Text(value, style = Studio.type.mono, color = Studio.colors.onPaper)
                    Icon(Icons.Close, null, Modifier.padding(start = space.space8).size(space.space12), faded())
                }
            }
        }
    }
}

/** While a row is asked for, the one he took by its time waits here for his word. */
@Composable
private fun inHand(
    paper: FoldedPaper,
    actions: CallActions,
) {
    val row = paper.left.firstOrNull { it.number == paper.held } ?: return
    val target = paper.record.target(row.number)
    val line = row.printed
    Row(Modifier.fillMaxWidth().background(Studio.colors.surface2).padding(Studio.dimens.space12)) {
        Text(line, Modifier.weight(FILL), Studio.type.mono)
        val answer = actions.answer?.let { send -> { send(target) } }
        evidenceButton(LocalArgumentLinks.current?.offer(target), answer, line) { paper.held == row.number }
    }
}

/** Small print fits a narrow phone. Where the reader's letters are larger, the paper is pushed sideways as a whole. */
@Composable
private fun strip(
    record: CallRecord,
    modifier: Modifier,
    table: @Composable () -> Unit,
) {
    val letters = (record.widths + ORDER + CLOCK).sumOf { it.inc() }
    val minimum =
        Studio.dimens.minTouchTarget + with(LocalDensity.current) { smallPrint().fontSize.toDp() } * LETTER * letters
    BoxWithConstraints(modifier.fillMaxWidth().background(Studio.colors.paper)) {
        val wide = Modifier.horizontalScroll(rememberScrollState()).width(minimum)
        Column(if (minimum > maxWidth) wide else Modifier) { table() }
    }
}

/** The headings also say how many rows are left, for a reader who does not see the paper close. */
@Composable
private fun headings(paper: FoldedPaper) {
    val words = Studio.lexicon
    val names = listOf(words.text(LexKeys.SEARCH_TIME)) + paper.record.headings
    val heard = if (paper.touched.isEmpty()) names.joinToString() else words.left(paper.left.size)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = Studio.dimens.minTouchTarget)
            .padding(vertical = Studio.dimens.space8)
            .clearAndSetSemantics {
                contentDescription = heard
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        cell("", ORDER)
        cell(names.first(), CLOCK)
        names.drop(FIRST).forEachIndexed { column, name -> cell(name, paper.record.widths[column]) }
    }
}

private const val FIRST = 1
private const val FILL = 1f
private const val LETTER = 0.61f
