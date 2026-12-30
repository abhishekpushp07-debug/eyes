package studio.script.compiler

import studio.kernel.SeasonId
import studio.script.model.TitleManifest

/**
 * A release for a round of invited players. It ends before the title does, and the owner may let a stand-in pass.
 * Every other rule of a release holds for it as well.
 */
public data class RoundRelease(
    /** The season in which the build ends. Without it, or with one the title does not have, the whole title counts. */
    val season: SeasonId? = null,
    /** The last episode of that season. What only a later one shows is cut out of it and may still be missing. */
    val through: Int = Int.MAX_VALUE,
    /** Each stand-in he said yes to, with the SHA-256 of the file he looked at. */
    val yes: Set<Pair<String, String>> = emptySet(),
) {
    /** The last episode of each season in the build. Every season counts from one, so a number alone says nothing. */
    internal fun last(title: TitleManifest): Map<SeasonId, Int> {
        val seasons = title.seasons.map { it.id }
        val end = if (season in seasons) seasons.indexOf(season) else seasons.size
        return seasons.withIndex().associate { (at, id) ->
            id to
                when {
                    at < end -> Int.MAX_VALUE
                    at == end -> through
                    else -> NONE
                }
        }
    }

    private companion object {
        const val NONE = 0
    }
}
