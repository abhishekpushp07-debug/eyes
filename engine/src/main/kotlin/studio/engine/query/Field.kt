package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.field.gave
import studio.engine.field.keptOrder
import studio.engine.field.openField
import studio.engine.session.SessionState
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldRun
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.RadioCall
import studio.script.model.story.calls
import studio.script.model.story.play

/**
 * A scene outside, as far as the player may know it. Before the order that is the brief. After it, what has happened up
 * to the minute he watches. How well it went has no name here: it shows in what happens.
 */
public object Field {
    /** The kind of tool a scene is. */
    public const val KIND: String = "field"

    /**
     * [order] is what he has decided so far. In a walk [brief] ends with the corner where he stands, and [run] is what
     * lies behind him. In the other scenes nothing happens before the order is given.
     */
    public data class View(
        val brief: FieldBrief,
        val order: Order,
        val run: Run,
    )

    /** [over]: nothing comes after the last of these moments. */
    public data class Run(
        val moments: PersistentList<Moment>,
        val over: Boolean,
    )

    public data class Moment(
        val step: FieldRun.Step,
        val calls: PersistentList<RadioCall>,
    )

    /**
     * The open scene of this frame, with the [order] as far as he had come: what he has kept, if nothing is named. Null
     * when he cannot have come there.
     */
    public fun view(
        frame: SessionState,
        order: Order = frame.keptOrder() ?: Order(emptyList()),
    ): View? {
        val scene = frame.openField() ?: return null
        if (scene.brief !is FieldBrief.Follow) {
            return if (scene.play(order) == null) null else View(scene.brief, order, NOTHING)
        }
        return order.moves.fold(scene.after(Order(emptyList()))) { view, move -> view?.let { scene.step(it, move) } }
    }

    /** One corner further. There is no way back. Null when the walk is over or this corner has no such way. */
    public fun walk(
        frame: SessionState,
        view: View,
        move: Order.Move,
    ): View? = frame.openField()?.step(view, move)

    /** What the order sets off up to this [minute]. Null until exactly this order is given with `Intent.KeepOrder`. */
    public fun run(
        frame: SessionState,
        order: Order,
        minute: Int = Int.MAX_VALUE,
    ): Run? {
        val scene = frame.openField()?.takeIf { frame.gave(order) } ?: return null
        return scene.play(order)?.let { scene.told(it.steps, minute) }
    }
}

private val NOTHING = Field.Run(emptyList<Field.Moment>().toPersistentList(), over = false)

private fun FieldScene.step(
    view: Field.View,
    move: Order.Move,
): Field.View? = if (view.run.over) null else after(Order(view.order.moves + move))

/** A walk that is as long as its order has the same steps, so nothing behind the next corner is asked. */
private fun FieldScene.after(walked: Order): Field.View? {
    val brief = brief as? FieldBrief.Follow ?: return null
    val truth = truth as? FieldTruth.Follow ?: return null
    val gone = walked.moves.size
    val part = copy(brief.copy(corners = brief.corners.take(gone)), truth.copy(corners = truth.corners.take(gone)))
    val steps = part.play(walked)?.steps ?: return null
    val over = play(walked) != null
    val seen = brief.corners.take(if (over) gone else gone.inc())
    return Field.View(brief.copy(corners = seen), walked, told(steps, Int.MAX_VALUE).copy(over = over))
}

private fun FieldScene.told(
    steps: List<FieldRun.Step>,
    minute: Int,
): Field.Run {
    val moments = steps.zip(calls(steps)) { step, calls -> Field.Moment(step, calls.toPersistentList()) }
    val seen = moments.filter { it.step.minute <= minute }
    return Field.Run(seen.toPersistentList(), over = seen.size == moments.size)
}
