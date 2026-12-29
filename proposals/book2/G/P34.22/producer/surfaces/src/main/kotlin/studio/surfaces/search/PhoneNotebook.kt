package studio.surfaces.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import studio.engine.search.PhoneDates
import studio.engine.search.RevealedDateField
import studio.surfaces.NotebookDays
import studio.surfaces.NotebookFields

internal typealias PhoneField = PhoneDates.Field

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
