package studio.surfaces.search

import studio.engine.search.DateTokens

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
