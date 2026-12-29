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
                3 -> picture("p$index", day, Photo.Kind.CLIP, clip = clip("p$index", 12 + index))
                4 -> picture("p$index", day, placeholder = true)
                6 -> picture("p$index", day, aspect = "3:4")
                else -> picture("p$index", day)
            }
        }

    private val bin =
        listOf(picture("x", 27).thrown(29), picture("y", 3, frames = 3).thrown(1), picture("z", 1).thrown(0))

    private fun gallery(count: Int): Gallery {
        val family = (0 until count).filter { it % 3 == 0 }
        val albums =
            mapOf(
                "Family" to family,
                "Things to print before the end of the month" to listOf(1),
                "Private" to null,
            )
        return gallery(pictures(count), if (count > 1) albums else emptyMap(), bin.takeIf { count > 1 }.orEmpty())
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
                photosScreen(gallery, Seat().apply { move { visit } }, PaintedPictures)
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
        shoot("album", ShotConfig.PhoneSmall, gallery(40), Visit(Place.Album("Family")), "hi")
    }

    @Test
    fun bin() {
        for (look in looks) shoot("bin", look, gallery(5), Visit(Place.Bin))
        shoot("bin-hindi", ShotConfig.PhoneSmall, gallery(5), Visit(Place.Bin), "hi")
        shoot("bin-none", ShotConfig.PhoneSmall, gallery(1), Visit(Place.Bin), "hi-Latn")
    }
}
