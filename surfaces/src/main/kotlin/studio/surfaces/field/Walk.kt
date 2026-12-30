package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.query.Field
import studio.kernel.Lexicon
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanPoint
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldRun
import studio.script.model.story.FieldRun.Event
import studio.script.model.story.Order
import studio.script.model.words.P65Words

/** A walk behind somebody. [next] is the engine: only it knows what a step sets off, and it takes no step back. */
@Stable
internal class Walk(
    first: Field.View,
    private val next: (Field.View, Order.Move) -> Field.View?,
) : FieldPlay {
    var view: Field.View by mutableStateOf(first)
        private set
    var way: String? by mutableStateOf(null)
        private set
    var near: Boolean? by mutableStateOf(null)
        private set
    override var given: Order? by mutableStateOf(null)
        private set
    override val order: Order get() = view.order

    /** What was said at the corners behind him is not said again. */
    override val voices: Voices = Voices(first.run.calls().size)

    override val left: List<Any?> get() = listOf(way, near) + voices.left
    val plan: String = (first.brief as FieldBrief.Follow).plan
    private val corners by derivedStateOf { (view.brief as FieldBrief.Follow).corners }

    /** Null when the walk is over. */
    val corner: FieldBrief.Corner? get() = corners.lastOrNull().takeIf { !view.run.over }

    /** What the last step set off. Nothing at the first corner. */
    val told: List<FieldRun.Step> by derivedStateOf {
        val steps = view.run.moments.map { it.step }
        steps.filter { it.minute == steps.last().minute }
    }
    val lost: Boolean get() = told.any { it.event == Event.LOST }

    /** What is still to be decided before he can go on, as the word on the button. */
    val asks: String
        get() =
            when {
                corner == null -> P65Words.ON
                way == null -> P65Words.WHICH
                near == null -> P65Words.HOW
                else -> P65Words.GO
            }

    /** How he walked here. It stays until he decides anew. */
    val close: Boolean? get() =
        near ?: view.order.moves
            .lastOrNull()
            ?.what
            ?.endsWith(".${FieldBrief.NEAR}")

    /** Where the man in front is, or was last seen. */
    val spot: String? get() = if (lost) told.first().at else corners.lastOrNull()?.at

    /** The names on the plan he has passed: each corner and the way out of it, then the corner where he stands. */
    val path: List<String> get() =
        view.order.moves.flatMap { listOf(it.at, "${it.at}.${it.what.substringBeforeLast('.')}") } +
            listOfNotNull(corner?.at)

    /** Which way and how near lie beside the order until he goes. */
    override fun goOn(left: List<Any?>) {
        (left.firstOrNull() as? String)?.let(::take)
        (left.getOrNull(HOW) as? Boolean)?.let(::keep)
        voices.goOn(left.drop(OWN))
    }

    fun take(way: String) {
        if (way in corner?.ways.orEmpty()) this.way = way
    }

    fun keep(near: Boolean) {
        if (corner != null) this.near = near
    }

    fun go() {
        val move = Order.Move(corner?.at ?: return, FieldBrief.step(way ?: return, near ?: return))
        view = next(view, move) ?: return
        way = null
        near = null
    }

    override fun give() {
        if (view.run.over) given = view.order
    }

    /** What happened on the last step, in words. Kept in sight says nothing until the walk is over. */
    fun lines(words: Lexicon): List<String> = told.mapNotNull { line(it, words) }

    private companion object {
        /** The places in what he left. */
        const val HOW = 1
        const val OWN = 2
    }

    private fun line(
        step: FieldRun.Step,
        words: Lexicon,
    ): String? {
        val over = view.run.over
        return when (step.event) {
            Event.LOST -> words.text(if (over) P65Words.GONE else if (step.behind) P65Words.BEHIND else P65Words.LOST)
            Event.NOTICED -> words.noticed(step.who)
            Event.LOOKED -> words.text(P65Words.LOOKED)
            Event.SEEN -> words.text(P65Words.SIGHT).takeIf { over }
            else -> null
        }
    }
}

private fun Lexicon.noticed(who: String?): String =
    who?.let { text(P65Words.SEEN_BY, "name" to it).replaceFirstChar(Char::titlecase) } ?: text(P65Words.SEEN)

/** A corner stands on the plan under its own name, and the end of a way out of it under `corner.way`. */
internal fun FloorPlan.spot(name: String): PlanPoint? = marks.firstOrNull { it.id == name }?.at
