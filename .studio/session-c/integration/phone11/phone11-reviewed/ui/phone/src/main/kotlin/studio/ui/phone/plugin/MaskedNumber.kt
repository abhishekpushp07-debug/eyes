package studio.ui.phone.plugin

private const val MAX_VISIBLE = 4
private const val MASK = "••••"
private const val MARKS = "•*"
private const val SEPARATORS = " +-().\u00A0\u202F"

/** Unknown contacts may show an already masked label. Never derive digits from an unmasked number. */
public fun maskedNumber(label: String): String {
    val safe =
        label.any { it in MARKS } &&
            label.count(Char::isDigit) <= MAX_VISIBLE &&
            label.all { it.isDigit() || it in MARKS || it in SEPARATORS }
    return if (safe) label else MASK
}
