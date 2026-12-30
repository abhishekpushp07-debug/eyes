package studio.surfaces

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.FilmQuestion.Ask
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.story.FilmThing
import studio.script.model.story.ThingPlace
import studio.surfaces.film.FilmAnswer
import studio.surfaces.film.FilmAnswerBar
import studio.surfaces.film.FilmMarks
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPlace
import studio.surfaces.film.FilmZoom
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** Drawn by a phone whose clock the test holds, because a held button fills with time. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames and places of a made-up film.
internal class FilmAnswerShotsTest {
    private val box = FilmThing("box", "The box", listOf(at(0, 0.0), at(239, 0.7125)))
    private val film = Yard.film.copy(things = listOf(box))

    private fun at(
        frame: Int,
        left: Double,
    ) = ThingPlace(frame, listOf(left, 0.667, 0.0875, 0.245))

    private fun shot(
        name: String,
        ask: Ask,
        place: FilmPlace,
        play: FilmPhone.() -> Unit = {},
    ) {
        for (dark in listOf(true, false)) {
            for (font in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                lateinit var seen: Bitmap
                val playback = FakeVideoEngine(SystemClock::uptimeMillis, 0).open(Yard.clip, ClipRole.MAIN)
                val page = FilmPageState(playback, film, place)
                val answer = FilmAnswer(page, persistentSetOf(ask), 0)
                filmPhone(font, dark, {
                    LaunchedEffect(page) { page.follow() }
                    FilmPage(page, answer = answer, above = {
                        Text("When does the van stand at the gate?", Modifier.padding(12.dp, 4.dp))
                    }) { FilmAnswerBar(answer) {} }
                }) {
                    turn(120)
                    play()
                    seen = draw()
                }
                Shot.capture("answer-$name", ShotConfig(360, 640, dark, font)) { Image(seen.asImageBitmap(), null) }
            }
        }
    }

    @Test
    fun aMoment() = shot("moment", Ask.MOMENT, FilmPlace(131))

    @Test
    fun aStretch() = shot("stretch", Ask.STRETCH, FilmPlace(66, marks = FilmMarks(0, 66, 150)))

    @Test
    fun aRingedThing() =
        shot("thing", Ask.THING, FilmPlace(108, FilmZoom(1.5f, Offset(0.4f, 0.6f)), FilmMarks(0, thing = "box")))

    @Test
    fun aHeldAnswer() =
        shot("held", Ask.MOMENT, FilmPlace(131)) {
            val button = nodes().single { it.said == "This moment" }.boundsInRoot.center
            touch(MotionEvent.ACTION_DOWN, button.x, button.y)
            turn(24)
        }
}
