package studio.script.compiler.assets

private const val KB = 1_000L
private const val MB = 1_000 * KB

/**
 * What a moving picture or a room may weigh, in decimal megabytes as Book 2 counts them (decision 74). Films have a budget
 * of their own beside the rest. The table of docs/budgets.md is checked against [entries].
 */
@Suppress("MagicNumber") // This is the table.
internal enum class MediaLimit(
    val label: String,
    val bytes: Long,
) {
    OBJECT("One object to turn, its model alone", 700 * KB),
    PLACE("One place with its rounds and stills", 3 * MB),
    FILM("One opening film", 12 * MB),
    SMALL_FILMS("Films of one episode in the small size", 8 * MB),
    LARGE_FILMS("Films of one episode in the large size, never installed", 24 * MB),
    EPISODE("Everything else one episode installs", 12 * MB),
    SEASON("The same, for each episode on average", 8 * MB),
}

/** Decimal kilobytes, rounded up, so that a file that is over never reads as if it fitted. */
internal fun kilobytes(bytes: Long): String = "%,d KB".format(java.util.Locale.ROOT, (bytes + KB.dec()) / KB)
