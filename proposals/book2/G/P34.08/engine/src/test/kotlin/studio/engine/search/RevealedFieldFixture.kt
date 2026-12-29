package studio.engine.search

import studio.script.model.DateForms

/** Exercise the public projection across the module boundary without exposing SearchEntry. */
public fun syntheticFields(limit: Int): List<RevealedDateField<String>> {
    val fields = listOf(
        SearchField.MESSAGE to "  29/2/2004… 29 D\n",
        SearchField.DOCUMENT_LINE to "29 M 2000",
        SearchField.INFO_ROW to "29/2/2008",
        SearchField.PIN_TITLE to "29/2/2004",
        SearchField.PIN_DESCRIPTION to "29 D",
        SearchField.MESSAGE to "29 2 2004 and 29 D",
        SearchField.MESSAGE to "7/3/2009",
    )
    val revealed = fields.asSequence().take(limit).map { (field, text) ->
        SearchEntry(Location("A", 7L, field), null) to text
    }.constrainOnce()
    val tokens = DateTokens(DateForms(mapOf("M" to 2), listOf("/"), listOf("D")))
    val (ordinary, dates) = SearchIndex.rebuildWithDates(revealed, tokens)
    check(ordinary.localCount == limit)
    return dates
}
