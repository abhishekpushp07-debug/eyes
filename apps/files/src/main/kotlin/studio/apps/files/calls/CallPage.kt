package studio.apps.files.calls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import studio.engine.files.canKeepRows
import studio.engine.query.selectors
import studio.engine.session.TitleSession
import studio.kernel.AssetId
import studio.script.model.Cast
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import java.util.WeakHashMap

/** A log as its file shows it: its record, and the row a search has [found]. */
internal class CallSource(
    val file: AssetId,
    val log: JsonObject?,
    val found: Int?,
)

/** A call record, and for any other log the page it had before. With [answer] a row of it can be handed in. */
@Composable
internal fun callPage(
    session: TitleSession,
    cast: Cast,
    source: CallSource,
    answer: ((Target) -> Unit)?,
    otherwise: @Composable () -> Unit,
) {
    val words = Studio.lexicon
    val scope = rememberCoroutineScope()
    val frame by session.state.collectAsState()
    val selectors = remember(session) { session.selectors }
    val threads by selectors.threadRows.collectAsState(persistentListOf())
    val people = remember(cast, threads) { cast.people(threads.map { it.id }) }
    val record =
        remember(source.file, source.log, words, people) { CallRecord.read(source.file, source.log, words, people) }
    if (record == null) return otherwise()
    val marks = remember(session) { visits.getOrPut(session, ::mutableMapOf) }
    key(source.file) {
        val paper = laid(record, source.found, marks[source.file]) { marks[source.file] = it }
        val keep: (CallAct.Keep) -> Unit = { act -> scope.launch { session.keep(act) } }
        val actions = CallActions(keep, answer, selectors.canSavePin()) { session.canKeepRows(frame, it) }
        callRows(paper, record.kept(frame.viewState.player.rowPins), actions)
    }
}

/** One row after the other, each on the frame that the last one made. A row that is there already changes nothing. */
internal suspend fun TitleSession.keep(act: CallAct.Keep) {
    for (row in act.rows) setRowPin(state.value, row, act.keep)
}

/** He narrows sixty rows to four, looks something up in another app and comes back. An app he leaves is taken down. */
private val visits = WeakHashMap<TitleSession, MutableMap<AssetId, PaperMark>>()
