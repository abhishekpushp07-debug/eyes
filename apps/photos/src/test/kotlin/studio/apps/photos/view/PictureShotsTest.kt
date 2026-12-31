package studio.apps.photos.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.photos.Open
import studio.apps.photos.PaintedPictures
import studio.apps.photos.Picture
import studio.apps.photos.Seat
import studio.apps.photos.clip
import studio.apps.photos.gallery
import studio.apps.photos.photosScreen
import studio.apps.photos.picture
import studio.script.model.Words
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import studio.script.model.story.MomentMark
import studio.script.model.story.Photo
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.media.ZoomState
import studio.ui.phone.plugin.PhoneClip
import studio.ui.phone.plugin.VideoSlot
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** One picture, close: at rest, three times as large, a burst, and one whose file does not open. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // A day of May and the third frame of five.
class PictureShotsTest {
    private val looks =
        listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall).flatMap {
            listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))
        }

    private fun shoot(
        name: String,
        look: ShotConfig,
        page: @Composable () -> Unit,
    ) = Shot.capture("picture-$name", look) {
        StudioTheme(dark = look.dark, reduceMotion = true) {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), content = page)
        }
    }

    private fun opened(
        name: String,
        picture: Picture,
        frame: Int = 0,
    ) {
        val page = gallery(listOf(picture, picture("next", 9)))
        for (look in looks) {
            val seat = Seat().apply { move { it.look(Open(picture.key, frame)) } }
            shoot(name, look) { photosScreen(page, seat, PaintedPictures) }
        }
    }

    @Test
    fun rest() = opened("rest", picture("gate", 9))

    @Test
    fun upright() = opened("upright", picture("tree", 9, aspect = "3:4"))

    @Test
    fun close() {
        val shown = picture("gate", 9).held.cover
        for (look in looks) {
            shoot("close", look) {
                val zoom =
                    remember {
                        ZoomState(IntSize(400, 300), IntSize(look.widthDp, look.heightDp), CLOSEST).apply {
                            onGesture(Offset(look.widthDp * 0.3f, look.heightDp * 0.5f), Offset.Zero, 3f)
                        }
                    }
                val sight = Sight(checkNotNull(shown.art), "A gate", Prints(PaintedPictures, null), null)
                pictureView(sight, zoom, rememberFlight({ null }) {})
            }
        }
    }

    @Test
    fun burst() = opened("burst", picture("bus", 9, frames = 5), frame = 2)

    /** Without a player the words tell what the film shows. With one the same page has a button. */
    @Test
    fun film() {
        val words =
            FilmWords(
                seen = listOf(MomentMark(6, 9, "A van stops at the gate and its lights go out")),
                heard = listOf(HeardLine(10, 14, "Leave it open", "Guard"), HeardLine(2, 4, "A bell")),
            )
        opened("film-words", picture("yard", 9, Photo.Kind.CLIP, clip = clip("yard", 72, words)))
        opened("film-rest", picture("yard", 9, Photo.Kind.CLIP, clip = clip("yard", 72, words, NoPicture)))
    }

    /** The smallest glass, the largest letters, and words twice as long as ours. */
    @Test
    fun filmSmall() {
        val seen = "A van stops at the gate and its lights go out, and nobody gets out of it before the bell"
        val heard =
            listOf(HeardLine(10, 14, "Leave it open, somebody comes back tonight", "Guard"), HeardLine(2, 4, "A bell"))
        val words = FilmWords(listOf(MomentMark(6, 9, seen)), heard)
        for ((name, player) in listOf("words" to null, "rest" to NoPicture)) {
            val film = picture("yard", 9, Photo.Kind.CLIP, clip = clip("yard", 72, words, player))
            val seat = Seat().apply { move { it.look(Open(film.key, 0)) } }
            shoot("film-$name-long", ShotConfig.Smallest) { photosScreen(gallery(listOf(film)), seat, PaintedPictures) }
        }
    }

    private object NoPicture : VideoSlot {
        @Composable
        override fun Clip(
            clip: PhoneClip,
            running: Boolean,
            modifier: Modifier,
            contentDescription: String?,
        ) = Unit
    }

    @Test
    fun unopened() = opened("unopened", picture("lost", 9, placeholder = true))
}
