package studio.surfaces.search

import studio.engine.search.DateTokens
import studio.engine.search.RevealedDateField

/** Read and tokenize only currently revealed fields, in append order, inside the restore boundary. */
internal fun <T : Any> DaySearch<T>.replaceRevealed(
    tokens: DateTokens,
    readRevealed: () -> Iterable<DaySearch.Row<T>>,
): Boolean = replace {
    buildList {
        for (row in readRevealed()) {
            for (key in tokens.keys(row.text)) add(DaySearch.Hit(key.day, key.month, key.year, row))
        }
    }
}

/** The engine already recognized each original field. Localize only the label at this boundary. */
internal fun <C : Any> DaySearch<RevealedDateField<C>>.replaceFields(
    label: (RevealedDateField<C>) -> String,
    readRevealed: () -> List<RevealedDateField<C>>,
): Boolean = replace {
    buildList {
        for (field in readRevealed()) {
            val source = when (field.source) {
                RevealedDateField.Source.MESSAGE -> DaySearch.Source.MESSAGE
                RevealedDateField.Source.PIN -> DaySearch.Source.PIN
                RevealedDateField.Source.PAPER_LINE -> DaySearch.Source.PAPER_LINE
                RevealedDateField.Source.INFO -> DaySearch.Source.INFO
            }
            val row = DaySearch.Row(source, label(field), field.text, field)
            for (key in field.keys) add(DaySearch.Hit(key.day, key.month, key.year, row))
        }
    }
}
