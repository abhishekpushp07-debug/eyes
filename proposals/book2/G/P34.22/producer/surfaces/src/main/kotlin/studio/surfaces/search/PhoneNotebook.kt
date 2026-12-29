package studio.surfaces.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import studio.engine.search.DateTokens
import studio.engine.search.DisplayedRow
import studio.engine.search.PhoneDates
import studio.engine.search.RevealedDateField
import studio.engine.session.HistoryItem
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.CaseA11y
import studio.surfaces.NotebookDays
import studio.surfaces.NotebookFields

internal typealias PhoneField = PhoneDates.Field

/** Mount above both the evidence renderer and notebook. Retire even an A to B to A language switch. */
@Composable
internal fun rememberPhoneDates(
    session: TitleSession,
    title: TitlePack,
    tokens: DateTokens,
    locale: String,
): PhoneDates {
    val dates = remember(session, title, tokens, locale) { PhoneDates(session, title, tokens) }
    DisposableEffect(dates) { onDispose { dates.close() } }
    return dates
}

/** One stable capture per renderer publication. Supply only rows the renderer has confirmed as displayed. */
@Composable
internal fun DisplayedDateRows(capture: PhoneDates.Render, rows: List<DisplayedRow>) {
    DisposableEffect(capture) {
        val accepted = capture(rows)
        onDispose { if (accepted) capture.withdraw() }
    }
}

/** Keep both speech and touch on the ordinary routes. Evidence posting numbers are never chat addresses. */
internal fun phoneOpen(
    label: String,
    navigation: SearchSurface<ThreadId>,
    history: (ThreadId, HistoryItem) -> Boolean,
    evidence: (Ctx, Target) -> Boolean,
) = CaseA11y.DayAction<PhoneField>(label) { field ->
    val context = field.shown.context
    field.target?.let { return@DayAction evidence(context, it) }
    val thread = (context as? OpContext.InThread)?.id ?: return@DayAction false
    field.earlier?.let { return@DayAction history(thread, it) }
    navigation.open(thread, field.shown.seq)
    true
}

/** Bind date rows to the exact phone grant, including transcript changes on the same frame. */
@Composable
internal fun PhoneNotebook(
    page: SearchResults,
    scope: SearchScope,
    actions: (FilterChip) -> SearchActions,
    input: TextFieldState,
    days: NotebookDays<PhoneField>,
    dates: PhoneDates,
    sourceLabel: (PhoneField) -> String,
    labels: NotebookDateLabels,
    nowMs: () -> Long,
) = key(dates, dates.updates.collectAsState().value) {
    NotebookSearch(page, scope, actions, input, days, { frame ->
        val read = withContext(Dispatchers.Default) { dates.read(frame) }
        val hits = buildList {
            for (field in read.fields) {
                if (!read.current()) break
                val source = when (field.shown.source) {
                    RevealedDateField.Source.MESSAGE -> DaySearch.Source.MESSAGE
                    RevealedDateField.Source.PAPER_LINE -> DaySearch.Source.PAPER_LINE
                    RevealedDateField.Source.PIN -> DaySearch.Source.PIN
                    RevealedDateField.Source.INFO -> DaySearch.Source.INFO
                }
                val row = DaySearch.Row(source, sourceLabel(field), field.shown.text, field)
                for (key in field.shown.keys) add(DaySearch.Hit(key.day, key.month, key.year, row))
            }
        }
        NotebookFields(hits, read.current)
    }, labels, nowMs)
}
