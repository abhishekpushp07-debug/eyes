package studio.apps.photos

import androidx.compose.runtime.CompositionLocalProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.audit.JourneyAudit
import kotlin.test.AfterTest
import kotlin.test.Test

/** The pages of the app on the smallest glass, in letters of twice their size: nothing cut, nothing too small for a finger. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
@Suppress("MagicNumber") // Days of May, days that are left.
internal class PhotosLargeTest {
    private val frames = ViewFrames()
    private val before = RuntimeEnvironment.getFontScale()

    @AfterTest
    fun back() = RuntimeEnvironment.setFontScale(before)

    @Test
    fun `every page can be read and touched`() {
        val pictures = List(12) { picture("p$it", 9 - it / 3) }.toMutableList()
        pictures[1] = picture("p1", 9, frames = 12)
        pictures[2] = picture("p2", clip = clip("p2", seconds = 754))
        val albums = mapOf("Family at the lake house" to pictures.indices.toList(), "Paper" to null)
        val page = gallery(pictures, albums, listOf(picture("gone", 3).thrown(29)))
        val bare = gallery(emptyList(), bin = listOf(picture("gone", 3).thrown(1)))
        val places =
            mapOf(
                "newest" to (page to Place.Newest),
                "albums" to (page to Place.Albums),
                "album" to (page to Place.Album("Family at the lake house")),
                "bin" to (page to Place.Bin),
                "nothing" to (bare to Place.Newest),
                "nothing thrown" to (gallery(emptyList()) to Place.Bin),
            )
        for (letters in listOf(1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(letters)
            val audit = JourneyAudit(places.keys, letters)
            for (language in listOf("en", "hi", "hi-Latn")) {
                for ((name, shown) in places) {
                    frames.mount { view ->
                        view.setContent {
                            StudioTheme(reduceMotion = true) {
                                CompositionLocalProvider(LocalStudioLexicon provides Words.of(language)) {
                                    photosScreen(
                                        shown.first,
                                        Seat().apply { move { it.go(shown.second) } },
                                        PaintedPictures,
                                    )
                                }
                            }
                        }
                        frames.advance(64)
                        audit.observe(name, view, dark = true)
                    }
                }
            }
            audit.verify(emptyMap())
        }
    }
}
