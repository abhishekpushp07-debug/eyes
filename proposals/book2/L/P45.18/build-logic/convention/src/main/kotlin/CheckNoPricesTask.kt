import java.text.Normalizer
import java.util.Currency

/** Predicate for checkNoPrices. Supply repository-relative paths and original source lines. */
object CheckNoPricesTask {
    private val codes = Currency.getAvailableCurrencies().map { it.currencyCode }.sorted().joinToString("|")
    private val currency = """(?:\p{Sc}|(?<!\p{L})(?:$codes)(?!\p{L}))"""
    private const val gap = """[\p{Zs}\p{Cf}\t]*"""
    private val price = Regex(
        """$currency$gap(?:[+−-]$gap)?[.,]?\p{Nd}|\p{Nd}$gap$currency""", RegexOption.IGNORE_CASE,
    )
    private val escapes = Regex("""\\(?:\\|t|u[0-9a-fA-F]{4}|U[0-9a-fA-F]{8})""")

    private fun containsPrice(line: String) = price.containsMatchIn(Normalizer.normalize(line, Normalizer.Form.NFKC))

    // Decode once. A doubled backslash protects the following literal u or U.
    private fun decode(line: String) = escapes.replace(line) { match ->
        val token = match.value
        when (token[1]) {
            '\\' -> token
            't' -> "\t"
            else -> token.substring(2).toIntOrNull(16)?.takeIf(Character::isValidCodePoint)
                ?.let { String(Character.toChars(it)) } ?: token
        }
    }

    // Only reviewed story lines may be exempted, by exact path and complete original line.
    private val storyLines = emptySet<Pair<String, String>>()

    // The JDK checksum type also spells a currency code followed by digits. Keep quoted text visible.
    private const val checksum = "CRC" + "32"
    private const val checksumImport = "import java.util.zip.$checksum"
    private val kotlinTokens = Regex(
        "\"\"\"[\\s\\S]*?\"\"\"|" +
            """"(?:\\.|[^"\\\r\n])*+"|'(?:\\.|[^'\\\r\n])*+'|//[^\r\n]*|/\*[\s\S]*?\*/|""" +
            """(?m:^${Regex.escape(checksumImport)}$)|(?<== )$checksum(?=\(\)\.)""",
    )

    fun checkNoPrices(path: String, text: String) {
        var imported = false
        val source = if (!path.endsWith(".kt") || checksumImport !in text) text else kotlinTokens.replace(text) {
            when (it.value) {
                checksumImport -> {
                    imported = true
                    ""
                }
                checksum -> if (imported) "" else it.value
                else -> it.value
            }
        }
        source.lineSequence().forEachIndexed { index, line ->
            val decoded = if ('\\' in line) decode(line) else line
            val amount = containsPrice(line) || (decoded != line && containsPrice(decoded))
            check(!amount || (path to line) in storyLines) {
                "$path:${index + 1} contains a currency amount"
            }
        }
    }
}
