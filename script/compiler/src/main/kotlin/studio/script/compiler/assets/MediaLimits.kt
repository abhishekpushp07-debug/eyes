package studio.script.compiler.assets

private const val KB = 1_000L
private const val MB = 1_000 * KB
private const val MIB = 1_048_576L

/** What a moving picture or a room may weigh. The table of docs/budgets.md is checked against [entries]. */
@Suppress("MagicNumber") // This is the table.
internal enum class MediaLimit(
    val label: String,
    val bytes: Long,
) {
    OBJECT("One object to turn, its model alone", 700 * KB),
    PLACE("One place with its rounds and stills", 3 * MB),
    FILM("One opening film", 12 * MB),
    SMALL_FILMS("Films of one episode in the small size", 8 * MIB),
    LARGE_FILMS("Films of one episode in the large size, never installed", 24 * MIB),
    EPISODE("Everything one episode installs", 16 * MIB),
    SEASON("Everything installed, for each episode on average", 8 * MIB),
}

/** Decimal kilobytes, rounded up, so that a file that is over never reads as if it fitted. */
internal fun kilobytes(bytes: Long): String = "%,d KB".format(java.util.Locale.ROOT, (bytes + KB.dec()) / KB)
