package studio.kernel

/** Produce the ASCII form accepted by the identifier factories, including for non-Latin display names. */
public object Slug {
    private const val FALLBACK_DIGITS = 8
    private val separators = Regex("[^a-z0-9]+")

    public fun of(name: String): String {
        val words = Fold.normalize(name.filterNot { it in "'‘’ʼ＇" })
        val slug =
            words
                .replace(separators, "-")
                .trim('-')
                .take(MAX_SLUG_LENGTH)
                .trimEnd('-')
        return slug.ifEmpty { "x" + Hash.fnv1a64(name).toHexString().takeLast(FALLBACK_DIGITS) }
    }
}
