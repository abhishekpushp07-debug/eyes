package studio.engine.query

import kotlinx.collections.immutable.PersistentList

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
     * What he [chose] on that [day] of the story. From here [roads] roads went on, his own among them.
     * [alike] is the share in a hundred of players who chose as he did, only when he agreed to share and enough did.
     */
    public data class Turn(
        val chose: CaseFile.Answer,
        val day: Int,
        val roads: Int,
        val alike: Int? = null,
    )
}
