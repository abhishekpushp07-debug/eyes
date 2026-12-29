package studio.script.compiler

/**
 * A release for a round of invited players. It ends before the season does, and the owner may let a stand-in pass. Every
 * other rule of a release holds for it as well.
 */
public data class RoundRelease(
    /** What only an episode after the round shows. It is cut out of the build, so it may still be open. */
    val later: Set<String> = emptySet(),
    /** Each stand-in he said yes to, with the SHA-256 of the file he looked at. */
    val yes: Set<Pair<String, String>> = emptySet(),
)
