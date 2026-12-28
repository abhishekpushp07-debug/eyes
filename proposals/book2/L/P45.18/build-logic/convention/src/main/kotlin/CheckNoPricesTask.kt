import java.text.Normalizer
import java.util.Currency

/** Predicate for checkNoPrices. Supply repository-relative paths and decoded text. */
object CheckNoPricesTask {
    private val codes = Currency.getAvailableCurrencies().map { it.currencyCode }.sorted().joinToString("|")
    private val currency = """(?:\p{Sc}|(?<!\p{L})(?:$codes)(?!\p{L}))"""
    private const val gap = """[\p{Zs}\p{Cf}\t]*"""
    private val price = Regex("""$currency$gap[+−-]?[.,]?\p{Nd}|\p{Nd}$gap$currency""", RegexOption.IGNORE_CASE)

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
            val normalized = Normalizer.normalize(line, Normalizer.Form.NFKC)
            check(!price.containsMatchIn(normalized) || (path to line) in storyLines) {
                "$path:${index + 1} contains a currency amount"
            }
        }
    }
}
