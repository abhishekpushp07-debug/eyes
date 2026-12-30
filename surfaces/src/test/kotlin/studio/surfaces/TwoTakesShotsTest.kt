package studio.surfaces

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.FilmQuestion.Ask
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.media.video.host.rules.WindowPicture
import studio.surfaces.film.BothTakes
import studio.surfaces.film.FilmAnswer
import studio.surfaces.film.FilmAnswerBar
import studio.surfaces.film.FilmPage
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPlaces
import studio.surfaces.film.rememberFilmPage
import studio.ui.kit.components.Text
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** No window ever comes here, so the shot says who has a decoder. It has not drawn yet: its still stands before it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames and places of a made-up film.
internal class TwoTakesShotsTest {
    private class Waits(
        film: ClipPlayback,
        decoder: Boolean,
    ) : ClipPlayback by film,
        WindowPicture {
        override val live: StateFlow<Boolean> = MutableStateFlow(decoder)
        override val pictured: Int? = null

        override fun detach(surface: Surface) = Unit
    }

    private class Phone(
        private val count: Int,
        private val fake: VideoEngine = FakeVideoEngine(SystemClock::uptimeMillis, 0),
    ) : VideoEngine by fake {
        override fun open(
            clip: ClipRef,
            role: ClipRole,
        ): ClipPlayback = Waits(fake.open(clip, role), decoder = role.ordinal < count)
    }

    private fun shot(
        name: String,
        decoders: Int = 2,
        play: FilmPhone.() -> Unit = {},
    ) {
        for (dark in listOf(true, false)) {
            for (font in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                lateinit var seen: Bitmap
                lateinit var opened: FilmPageState
                filmPhone(font, dark, {
                    val both = remember { BothTakes(Phone(decoders), Yard.film, Yard.second) }
                    val page = rememberFilmPage(both, Yard.film, FilmPlaces())
                    val answer = remember(page) { FilmAnswer(page, persistentSetOf(Ask.THING), 0) }
                    FilmPage(page, answer = answer, above = {
                        Text(QUESTION, Modifier.padding(12.dp, 4.dp))
                    }) { FilmAnswerBar(answer) {} }
                    opened = page
                }) {
                    opened.go(100)
                    turn(120)
                    play()
                    seen = draw()
                }
                Shot.capture("takes-$name", ShotConfig(360, 640, dark, font)) { Image(seen.asImageBitmap(), null) }
            }
        }
    }

    @Test
    fun both() = shot("both")

    @Test
    fun oneOverTheOther() =
        shot("over") {
            val at =
                nodes()
                    .first { it.clickable }
                    .boundsInRoot
                    .center
            touch(MotionEvent.ACTION_DOWN, at.x, at.y)
            turn(60)
        }

    @Test
    fun oneOnStills() = shot("stills", decoders = 1)
}

private const val QUESTION = "What stands somewhere else the second time?"
