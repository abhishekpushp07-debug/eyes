package studio.engine.search

import java.time.YearMonth
import java.util.Locale
import studio.script.model.DateForms

public data class DayKey(val day: Int, val month: Int?, val year: Int?)

/** One compiled vocabulary per title. Preserve punctuation until recognition. */
public class DateTokens(forms: DateForms) {
    private val months = buildMap {
        for ((name, number) in forms.months) {
            require(number in 1..12 && name.any(Char::isLetter))
            val previous = put(name.lowercase(Locale.ROOT), number)
            require(previous == null || previous == number)
        }
    }

    private fun choices(values: Collection<String>): String {
        if (values.isEmpty()) return "(?!)"
        return values.distinct().sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    }

    init {
        require(forms.separators.all { it.isNotBlank() && it.none(Char::isLetterOrDigit) })
        require(forms.dayMarkers.all { it.any(Char::isLetter) })
    }

    private val sep = choices(forms.separators)
    private val markers = choices(forms.dayMarkers.map { it.lowercase(Locale.ROOT) })
    private val boundary = """[\p{L}\p{M}\p{N}_]"""
    private val pattern = Regex(
        """(?<!$boundary)(?<![0-9](?:$sep|[-./]))([0-9]{1,2})(?:""" +
            """($sep)([0-9]{1,2})(?:\2([0-9]+))?(?![-/]|(?:$sep|[.])[0-9])|""" +
            """\h+(${choices(months.keys)})(?:\h+([0-9]+))?+|\h+(?:$markers)""" +
            """)(?!$boundary)""",
    )

    public fun keys(text: String): Set<DayKey> = buildSet {
        for (match in pattern.findAll(text.lowercase(Locale.ROOT))) {
            val parts = match.groupValues
            val day = parts[1].toInt()
            val month = parts[3].toIntOrNull() ?: months[parts[5]]
            val digits = parts[4].ifEmpty { parts[6] }
            val year = digits.toIntOrNull()
            if (digits.isNotEmpty() && (digits.length != 4 || year == null || year == 0)) continue
            if (day !in 1..31 || month != null &&
                (month !in 1..12 || !YearMonth.of(year ?: 2000, month).isValidDay(day))) continue
            add(DayKey(day, month, year))
        }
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
