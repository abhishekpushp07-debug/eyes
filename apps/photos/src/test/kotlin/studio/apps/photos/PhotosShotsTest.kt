package studio.apps.photos

import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.Photo
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // How many pictures, and on which days of May.
class PhotosShotsTest {
    private val looks =
        listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall).flatMap {
            listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))
        }

    /** One after the other: a burst, a screenshot, a clip, one that was never painted, and plain ones. */
    private fun pictures(count: Int): List<Picture> =
        List(count) { index ->
            val day = 28 - index / 8
            when (index % 11) {
                1 -> picture("p$index", day, frames = 5)
                2 -> picture("p$index", day, Photo.Kind.SCREENSHOT, aspect = "9:19")
                3 -> picture("p$index", day, Photo.Kind.CLIP, seconds = 12 + index)
                4 -> picture("p$index", day, placeholder = true)
                6 -> picture("p$index", day, aspect = "3:4")
                else -> picture("p$index", day)
            }
        }

    private fun gallery(count: Int): Gallery {
        val all = pictures(count)
        val family = AlbumShelf("family", "Family", PhotoRows(all.filterIndexed { index, _ -> index % 3 == 0 }))
        val work = AlbumShelf("work", "Things to print before the end of the month", PhotoRows(all.take(1)))
        return Gallery(PhotoRows(all), if (count > 1) persistentListOf(family, work) else persistentListOf())
    }

    private fun shoot(
        name: String,
        look: ShotConfig,
        gallery: Gallery,
        visit: Visit = Visit(),
        language: String = "en",
    ) = Shot.capture("photos-$name", look) {
        StudioTheme(dark = look.dark, reduceMotion = true) {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of(language)) {
                photosScreen(gallery, Seat(0).apply { move { visit } }, PaintedPictures)
            }
        }
    }

    @Test
    fun grid() {
        for (look in looks) for (count in listOf(1, 5, 200)) shoot("grid-$count", look, gallery(count))
        shoot("grid-200", ShotConfig.PhoneTall.copy(widthDp = 600, heightDp = 960), gallery(200))
        shoot("grid-none", ShotConfig.PhoneSmall, gallery(0), language = "hi-Latn")
    }

    @Test
    fun albums() {
        for (look in looks) shoot("albums", look, gallery(40), Visit(Place.Albums))
        shoot("album", ShotConfig.PhoneSmall, gallery(40), Visit(Place.Album("family")), "hi")
    }
}
