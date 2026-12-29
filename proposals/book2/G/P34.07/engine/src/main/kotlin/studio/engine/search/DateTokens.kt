package studio.engine.search

import java.time.YearMonth
import studio.script.model.DateForms
import studio.script.model.DateRecognizer

public data class DayKey(val day: Int, val month: Int?, val year: Int?)

public class DateTokens(forms: DateForms) {
    private val recognizer = DateRecognizer(forms)

    public fun keys(text: String): Set<DayKey> = buildSet {
        recognizer.scan(text) { day, month, year -> add(DayKey(day, month, year)) }
    }
}

/** Feed only revealed fields. Rebuild from that projection on rollback. */
internal class DateIndex<C : Any> private constructor(
    private val tokens: DateTokens,
    private val index: SearchIndex<Match<C>>,
) {
    constructor(tokens: DateTokens) : this(tokens, SearchIndex.empty())
    data class Match<C : Any>(val key: DayKey, val entry: SearchEntry<C>)

    private fun DayKey.token() = "d${day}m${month ?: 0}"

    fun plus(entry: SearchEntry<C>, text: String): DateIndex<C> {
        var next = index
        for (key in tokens.keys(text)) {
            val at = entry.location
            val location = Location(Match(key, entry), at.seq, at.field)
            val words = key.token() + (key.year?.let { " ${key.token()}y$it" } ?: "")
            next = next.plus(SearchEntry(location, entry.at, entry.sender), words)
        }
        return if (next === index) this else DateIndex(tokens, next)
    }

    fun query(day: Int, month: Int): List<Match<C>> = buildList {
        if (month !in 1..12 || !YearMonth.of(2000, month).isValidDay(day)) return@buildList
        index.candidates(DayKey(day, month, null).token(), false) { add(it.entry.location.context) }
        if (isEmpty()) return@buildList
        sortBy { it.key.year ?: Int.MAX_VALUE }
        val shown = mapTo(mutableSetOf()) { it.entry.location }
        index.candidates(DayKey(day, null, null).token(), false) {
            val hit = it.entry.location.context
            if (shown.add(hit.entry.location)) add(hit)
        }
    }
}
