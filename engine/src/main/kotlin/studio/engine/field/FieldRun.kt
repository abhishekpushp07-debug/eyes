package studio.engine.field

import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order

/** What an order leads to. The picture, the voices and the words all read the same [steps], which stand in time. */
internal data class FieldRun(
    val degree: Degree,
    val steps: List<Step>,
) {
    /**
     * [who] did it or was seen at [at]: a door of the plan, a corner of the walk, the clip of a watch.
     * Null where the title gives no name.
     * In a walk [minute] is the number of the corner, the first is 0. In a watch it is the frame.
     */
    data class Step(
        val minute: Int,
        val event: Event,
        val who: String?,
        val at: String,
    ) {
        /** A call waits for this name: `left.one`, `reached.gate`. */
        val name: String get() = "${event.name.lowercase()}.${who?.takeIf { event.ofWho } ?: at}"
    }

    /** [ofWho]: the step is named after the person if he has a name, else after the place. */
    enum class Event(
        val ofWho: Boolean = false,
    ) {
        /** A unit is on its way. One that cannot reach its door has no other step. */
        LEFT(ofWho = true),
        REACHED,

        /** A runner goes through a door where nobody stands. This is seen before anybody says it. */
        OPEN,

        /** A unit reaches a door after a runner went through it. */
        GONE,

        /** A runner is stopped. */
        HELD,

        /** The units that stopped him were too few. */
        HURT(ofWho = true),

        /** At this corner he stays in sight and nobody notices the player. */
        SEEN,

        /** Still in sight, but somebody noticed the player. */
        NOTICED(ofWho = true),

        /** After the first notice the man in front looks back. */
        LOOKED,

        /** Out of sight. */
        LOST,

        /** The player kept a picture. */
        KEPT,
    }
}

/** Null when the order does not belong to this scene: an unknown name, a broken move, too many or too few of them. */
internal fun FieldScene.play(order: Order): FieldRun? =
    when (val truth = truth) {
        is FieldTruth.Raid -> (brief as? FieldBrief.Raid)?.play(truth, order)
        is FieldTruth.Follow -> (brief as? FieldBrief.Follow)?.play(truth, order)
        is FieldTruth.Watch -> (brief as? FieldBrief.Watch)?.play(truth, order)
    }
