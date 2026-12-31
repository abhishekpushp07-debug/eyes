package studio.surfaces.film

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentSet
import studio.engine.query.FilmQuestion.Ask
import studio.kernel.AssetId
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.words.P54Words
import studio.surfaces.answer.AnswerChoices
import studio.surfaces.answer.Asked
import studio.surfaces.answer.HeldAnswer
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton

/**
 * What he has pointed at for one [question]. One thing at a time: a [thing] in one [film] takes the ends away, and an
 * end the ring. No [film] means the first, in whose time moments and ends are always told.
 */
internal data class FilmMarks(
    val question: Int = NOBODY,
    val from: Int? = null,
    val to: Int? = null,
    val thing: String? = null,
    val film: AssetId? = null,
)

/** What a question wants from a film, and what he has pointed at so far. It is given as it stands on the screen. */
internal class FilmAnswer(
    val page: FilmPageState,
    val asks: PersistentSet<Ask>,
    private val question: Int,
) {
    private val film = page.film
    val asked = Asked()

    /** What was left behind by another question about the same film is not his answer to this one. */
    val marks: FilmMarks get() = page.marks.takeIf { it.question == question } ?: FilmMarks(question)

    /** A ringed thing while it is in the picture, or a stretch with both its ends. */
    val ready: Boolean by derivedStateOf { pointed() != null }

    fun moment(): Target = Moment(film.id, page.frame)

    fun pointed(): Target? {
        val (_, from, to, thing) = marks
        val take = page.takes.firstOrNull { it.film.id == (marks.film ?: film.id) } ?: return null
        return when {
            thing != null -> ringed(take)?.let { RegionAt(take.film.id, page.at(take), thing) }
            from != null && to != null -> Stretch(film.id, from, to)
            else -> null
        }
    }

    /** Where the ring is in this picture now, in parts of it. */
    fun ringed(take: FilmTake): Rect? =
        marks.thing?.takeIf { take.film.id == (marks.film ?: film.id) }?.let { take.film.place(it, page.at(take)) }

    /** An end put behind the other one begins anew. */
    fun from() {
        val at = page.frame
        mark(FilmMarks(question, at, marks.to?.takeIf { it >= at }))
    }

    fun to() {
        val at = page.frame
        mark(FilmMarks(question, marks.from?.takeIf { it <= at }, at))
    }

    private fun mark(marks: FilmMarks) {
        page.marks = marks
        show()
    }

    /** The marked part runs once by itself, so he sees what he is about to give. */
    fun show() {
        val (_, from, to) = marks
        if (from != null && to != null) page.play(from..to)
    }

    /** An end under a finger. It stops at the other one, and the picture shows where it is. */
    fun pull(
        end: StretchEnd,
        frame: Int,
    ) {
        val (_, from, to) = marks
        val at = if (end == StretchEnd.FROM) minOf(frame, to ?: frame) else maxOf(frame, from ?: frame)
        page.marks = if (end == StretchEnd.FROM) marks.copy(from = at) else marks.copy(to = at)
        page.go(at)
    }

    /** The film stands and the ring is around what he touched [at] this place of it, or around nothing. */
    fun touch(
        take: FilmTake,
        at: Offset,
        reach: Size,
    ) {
        page.stand()
        ring(take, take.film.thingAt(page.at(take), at, reach))
    }

    fun ring(
        take: FilmTake,
        thing: String?,
    ) {
        val second = take.film.id.takeIf { thing != null && it != film.id }
        if (thing != null || marks.thing != null) page.marks = FilmMarks(question, thing = thing, film = second)
    }
}

/** The rectangle around a thing, in parts of the picture. Null while it is not there. */
internal fun FilmDef.place(
    thing: String,
    frame: Int,
): Rect? = things.firstOrNull { it.id == thing }?.at(frame)?.around()

/** What lies under a finger that covers [reach] to each side. The nearest, and of two that lie there the smaller. */
private fun FilmDef.thingAt(
    frame: Int,
    at: Offset,
    reach: Size,
): String? =
    things
        .mapNotNull { thing -> thing.at(frame)?.around()?.let { thing.id to it } }
        .filter { (_, place) -> place.beside(at).let { it.x <= reach.width && it.y <= reach.height } }
        .minWithOrNull(compareBy({ (_, place) -> place.beside(at).getDistance() }, { (_, place) -> place.area() }))
        ?.first

private fun Rect.beside(at: Offset) =
    Offset(maxOf(left - at.x, at.x - right, NO_WAY), maxOf(top - at.y, at.y - bottom, NO_WAY))

private fun Rect.area() = width * height

private fun ImageRegion.around(): Rect {
    val (left, top) = coords.map(Double::toFloat)
    if (shape == RECTANGLE) {
        val (wide, high) = coords.takeLast(PAIR).map(Double::toFloat)
        return Rect(Offset(left, top), Size(wide, high))
    }
    val corners = coords.chunked(PAIR) { (x, y) -> Offset(x.toFloat(), y.toFloat()) }
    return Rect(corners.minOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.x }, corners.maxOf { it.y })
}

/** Where the thumb is. Every row keeps its height, so nothing moves away under it. */
@Composable
internal fun FilmAnswerBar(
    answer: FilmAnswer,
    give: (Target) -> Unit,
) {
    val space = Studio.dimens
    val size = answer.page.film.size
    Column(Modifier.fillMaxWidth().padding(space.space12, NO_WAY.dp, space.space12, space.space8)) {
        if (Ask.STRETCH in answer.asks) {
            StretchEnds(answer)
            Row {
                val (_, from, to) = answer.marks
                val half = Modifier.weight(HALF)
                QuietButton(Studio.lexicon.text(P54Words.FROM), answer::from, half.says(from?.let(size::time)))
                QuietButton(Studio.lexicon.text(P54Words.TO), answer::to, half.says(to?.let(size::time)))
            }
        }
        AnswerChoices(Modifier.heightIn(min = GIVING.dp)) {
            if (Ask.MOMENT in answer.asks) ThisMoment(answer, give)
            if (answer.ready) {
                val label = Studio.lexicon.text(P54Words.GIVE)
                HeldAnswer(label, answer.marks, answer.asked) { answer.pointed()?.let(give) }
            }
        }
    }
}

/** The line above it shows where an end is, and this tells it. */
private fun Modifier.says(at: String?): Modifier = if (at == null) this else semantics { stateDescription = at }

/** The first touch stops the film, so the moment he answers for is the one he saw. */
@Composable
private fun ThisMoment(
    answer: FilmAnswer,
    give: (Target) -> Unit,
) {
    val page = answer.page
    LaunchedEffect(answer.asked.about) { if (answer.asked.about == page.film.id) page.stand() }
    val stops =
        Modifier.pointerInput(page) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
                page.stand()
            }
        }
    HeldAnswer(Studio.lexicon.text(P54Words.MOMENT), page.film.id, answer.asked, stops) { give(answer.moment()) }
}

private const val NOBODY = -1
private const val NO_WAY = 0f
private const val PAIR = 2
private const val RECTANGLE = "rect"
private const val HALF = 1f
private const val GIVING = 60
