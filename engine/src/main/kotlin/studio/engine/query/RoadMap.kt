package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import studio.kernel.StoryInstant

/**
 * After the end: where his road turned, and that there were others. The other roads have no names here.
 * What they were is for another evening, not for a list.
 */
public data class RoadMap(
    /** The writer's name for the ending he reached. */
    val ending: String,
    val turns: PersistentList<Turn>,
) {
    /**
     * He was asked [asked] and said [said]. From here [roads] roads went on, his own among them.
     * [alike] is the share in a hundred of players who chose as he did, only when he agreed to share and enough did.
     */
    public data class Turn(
        val episode: Int,
        val interaction: Int,
        val day: Int,
        val asked: String,
        val said: String,
        val roads: Int,
        val at: StoryInstant?,
        val alike: Int? = null,
    )
}
