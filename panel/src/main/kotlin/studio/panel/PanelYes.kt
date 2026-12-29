package studio.panel

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Three separate yeses. Each holds the version of the words it was given to, and nothing when it was not given or was
 * taken back. The game is the same with and without the last two.
 */
@Serializable
@SerialName("yes")
public data class PanelYes(
    /** Not to tell the story to anybody. Without it nobody comes in. */
    val promise: Int? = null,
    /** What happened may be written down and counted together with other players. */
    val counts: Int? = null,
    /** The writer may read this one road through the story, alone. */
    val road: Int? = null,
    /** When he said so. A file from before this was written down has none. */
    val day: PanelDay? = null,
) {
    internal companion object {
        /**
         * What he says now, whatever order his files came in. The latest day holds, and a yes with a day holds against
         * one without. What he said on one and the same day stands in no order, so there a no is a no. Whoever is not
         * counted shows no road either.
         */
        fun last(said: List<PanelYes>): PanelYes {
            val day = said.mapNotNull { it.day }.maxOrNull()
            val latest = said.filter { it.day == day }

            fun all(yes: (PanelYes) -> Int?) = latest.map(yes).takeIf { null !in it }?.minOfOrNull { it ?: NONE }
            val counts = all { it.counts }
            return PanelYes(all { it.promise }, counts, all { it.road }.takeIf { counts != null }, day)
        }

        private const val NONE = 0
    }
}
