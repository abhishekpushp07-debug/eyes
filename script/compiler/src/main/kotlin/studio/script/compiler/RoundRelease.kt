package studio.script.compiler

/**
 * A release for a round of invited players. It ends before the season does, and the owner may let a stand-in pass. Every
 * other rule of a release holds for it as well.
 */
public data class RoundRelease(
    /** The last episode of the build. What only a later one shows is cut out of it and may still be missing. */
    val through: Int = Int.MAX_VALUE,
    /** Each stand-in he said yes to, with the SHA-256 of the file he looked at. */
    val yes: Set<Pair<String, String>> = emptySet(),
)
