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
)
