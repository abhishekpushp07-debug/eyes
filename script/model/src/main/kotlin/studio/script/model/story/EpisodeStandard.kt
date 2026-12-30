package studio.script.model.story

import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer

private const val ENDS = 2
private const val NOTHING = 0

/**
 * What the episodes of a title measure up to: the numbers of its first one, not taste. The table `standard`.
 * Time is that of somebody who reads along and answers at once. What is left out is not compared.
 */
@Suppress("LongParameterList") // One number for each thing that is compared.
@Serializable
public data class EpisodeStandard(
    /** Seconds until somebody asks him something. The first episode may not take longer. */
    val first: Int? = null,
    /** The longest stretch, in seconds, in which nobody asks him anything. */
    val quiet: Int? = null,
    /** How long an episode lasts, from and to. */
    @Serializable(with = FrozenListSerializer::class)
    val minutes: List<Int> = emptyList(),
    /** How many sounds an hour, from and to. */
    @Serializable(with = FrozenListSerializer::class)
    val sounds: List<Int> = emptyList(),
    /** How many pictures and films an hour, from and to. */
    @Serializable(with = FrozenListSerializer::class)
    val pictures: List<Int> = emptyList(),
    /** What its pictures, sounds and films weigh, without the large copies of the films. */
    val megabytes: Int? = null,
) {
    init {
        require(listOfNotNull(first, quiet, megabytes).all { it > NOTHING }) { "A limit is more than nothing" }
        require(
            listOf(minutes, sounds, pictures).all { it.isEmpty() || (it.size == ENDS && it.first() <= it.last()) },
        ) {
            "A band has two numbers, the smaller one first"
        }
    }

    public companion object {
        public val TABLE: StoryTable<EpisodeStandard> = StoryTable("standard", serializer())
    }
}
