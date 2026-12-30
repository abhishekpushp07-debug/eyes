package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.query.FilmQuestion.Ask
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.Target
import studio.script.model.story.FilmThing
import studio.script.model.story.ThingPlace
import studio.surfaces.film.FilmAnswer
import studio.surfaces.film.FilmAnswerBar
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.rememberFilmPage

/** The finger is a real one on a drawn page: what it can reach and what it gives are found the way he finds them. */
@Suppress("MagicNumber") // Frames and places of a made-up film.
internal abstract class AnswerHands {
    protected val cart = FilmThing("cart", "The cart", listOf(at(24, 0.1, 0.3, 0.2, 0.4), at(120, 0.5, 0.3, 0.2, 0.4)))
    protected val lamp =
        FilmThing(
            "lamp",
            "The lamp",
            listOf(at(0, 0.9, 0.1, 0.94, 0.1, 0.92, 0.2), at(239, 0.9, 0.1, 0.94, 0.1, 0.92, 0.2)),
        )
    protected var film = Yard.film.copy(things = listOf(cart, lamp))
    protected val given = mutableListOf<Target>()
    protected lateinit var answer: FilmAnswer
    protected val page get() = answer.page

    protected fun at(
        frame: Int,
        vararg place: Double,
    ) = ThingPlace(frame, place.toList())

    @Suppress("LongParameterList") // What a test does not name stands still.
    protected fun asks(
        vararg asks: Ask,
        places: FilmPlaces = FilmPlaces(),
        question: Int = 0,
        saved: SaveableStateRegistry = SaveableStateRegistry(null) { true },
        font: Float = 1f,
        play: FilmPhone.() -> Unit,
    ) {
        given.clear()
        val playback = FakeVideoEngine(SystemClock::uptimeMillis, 0).open(Yard.clip, ClipRole.MAIN)
        filmPhone(font, content = {
            CompositionLocalProvider(LocalSaveableStateRegistry provides saved) {
                val state = rememberFilmPage(playback, film, places)
                val asked = remember(state) { FilmAnswer(state, persistentSetOf(*asks), question) }.also { answer = it }
                FilmPage(state, answer = asked) { FilmAnswerBar(asked, given::add) }
            }
        }, play = play)
    }

    protected fun FilmPhone.find(label: String): Rect? = nodes().firstOrNull { it.said == label }?.boundsInRoot

    protected fun FilmPhone.press(label: String) = tap(checkNotNull(find(label)) { "no '$label'" }.center)

    protected fun FilmPhone.hold(
        label: String,
        turns: Int,
    ) {
        val at = checkNotNull(find(label)) { "no '$label'" }.center
        touch(MotionEvent.ACTION_DOWN, at.x, at.y)
        turn(turns)
        touch(MotionEvent.ACTION_UP, at.x, at.y)
        turn()
    }

    /** A point of the film on the screen. */
    protected fun FilmPhone.point(
        x: Float,
        y: Float,
    ): Offset {
        val picture = nodes().first { it.clickable }.boundsInRoot
        return Offset(picture.left + picture.width * x, picture.top + picture.height * y)
    }

    protected fun FilmPhone.drag(
        from: Offset,
        to: Offset,
    ) {
        touch(MotionEvent.ACTION_DOWN, from.x, from.y)
        for (part in 1..10) {
            turn()
            val now = from + (to - from) * (part / 10f)
            touch(MotionEvent.ACTION_MOVE, now.x, now.y)
        }
        turn()
        touch(MotionEvent.ACTION_UP, to.x, to.y)
        turn()
    }

    protected fun FilmPhone.mark(
        from: Int,
        to: Int,
    ) {
        page.go(from)
        press(HERE)
        page.go(to)
        press(THERE)
    }

    protected companion object {
        const val MOMENT = "This moment"
        const val HERE = "From here"
        const val THERE = "To here"
        const val REPLAY = "Play this part"
        const val GIVE = "This is my answer"
        const val SURE = "Confirm"
        const val BACK = "One frame back"
        const val ON = "One frame on"
    }
}
