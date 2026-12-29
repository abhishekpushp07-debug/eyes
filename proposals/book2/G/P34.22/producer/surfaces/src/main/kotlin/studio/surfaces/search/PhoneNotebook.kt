package studio.surfaces.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import studio.engine.search.PhoneDates
import studio.engine.search.RevealedDateField
import studio.engine.world.Ctx
import studio.surfaces.NotebookDays
import studio.surfaces.NotebookFields

internal typealias PhoneField = RevealedDateField<Ctx>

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
) {
    NotebookSearch(page, scope, actions, input, days, { frame ->
        val read = dates.read(frame)
        val hits = buildList {
            for (field in read.fields) {
                if (!read.current()) break
                val source = when (field.source) {
                    RevealedDateField.Source.MESSAGE -> DaySearch.Source.MESSAGE
                    RevealedDateField.Source.PAPER_LINE -> DaySearch.Source.PAPER_LINE
                    RevealedDateField.Source.PIN -> DaySearch.Source.PIN
                    RevealedDateField.Source.INFO -> DaySearch.Source.INFO
                }
                val row = DaySearch.Row(source, sourceLabel(field), field.text, field)
                for (key in field.keys) add(DaySearch.Hit(key.day, key.month, key.year, row))
            }
        }
        NotebookFields(hits, read.current)
    }, labels, nowMs)
}
