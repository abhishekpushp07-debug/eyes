package studio.script.model

import java.time.YearMonth
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
public data class DateForms(
    val months: Map<String, Int>,
    val separators: List<String>,
    val dayMarkers: List<String>,
)

/** One compiled vocabulary per title. Preserve punctuation until recognition. */
public class DateRecognizer(forms: DateForms) {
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

    public fun scan(text: String, emit: (day: Int, month: Int?, year: Int?) -> Unit) {
        for (match in pattern.findAll(text.lowercase(Locale.ROOT))) {
            val parts = match.groupValues
            val day = parts[1].toInt()
            val month = parts[3].toIntOrNull() ?: months[parts[5]]
            val digits = parts[4].ifEmpty { parts[6] }
            val year = digits.toIntOrNull()
            if (digits.isNotEmpty() && (digits.length != 4 || year == null || year == 0)) continue
            if (day !in 1..31 || month != null &&
                (month !in 1..12 || !YearMonth.of(year ?: 2000, month).isValidDay(day))) continue
            emit(day, month, year)
        }
    }
}
