package studio.script.model.story

/** What an order leads to. The picture, the voices and the words all read the same [steps], which stand in time. */
public data class FieldRun(
    val degree: Degree,
    val steps: List<Step>,
) {
    /**
     * [who] did it or was seen at [at]: a door of the plan, a corner of the walk, the clip of a watch.
     * Null where the title gives no name. [unit] is the one that does it or that stands in his way.
     * In a walk [minute] is the number of the corner, the first is 0. In a watch it is the frame. [behind]: he was lost on
     * the right way, because the player kept too far back in a crowd.
     */
    public data class Step(
        val minute: Int,
        val event: Event,
        val who: String?,
        val at: String,
        val unit: String? = null,
        val behind: Boolean = false,
    ) {
        /** A call waits for this name: `left.one`, `reached.gate`. */
        public val name: String get() = "${event.name.lowercase()}.${who?.takeIf { event.ofWho } ?: at}"
    }

    /** [ofWho]: the step is named after the person if he has a name, else after the place. */
    public enum class Event(
        public val ofWho: Boolean = false,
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
public fun FieldScene.play(order: Order): FieldRun? =
    when (val truth = truth) {
        is FieldTruth.Raid -> (brief as? FieldBrief.Raid)?.play(truth, order)
        is FieldTruth.Follow -> (brief as? FieldBrief.Follow)?.play(truth, order)
        is FieldTruth.Watch -> (brief as? FieldBrief.Watch)?.play(truth, order)
    }

/**
 * The calls that each of [steps] sets off, in their order. A call is said once, however often its step happens. Where a
 * unit does it or stands there, this unit says it, so the sign of the call counts only for the other steps.
 */
public fun FieldScene.calls(steps: List<FieldRun.Step>): List<List<RadioCall>> {
    val open = calls.toMutableList()
    val signs = (brief as? FieldBrief.Raid)?.units.orEmpty().associate { it.id to it.sign }
    return steps.map { step ->
        val now = open.filter { it.on == step.name }
        open -= now.toSet()
        now.map { it.copy(sign = signs[step.unit] ?: it.sign) }
    }
}
