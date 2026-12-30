package studio.surfaces

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.story.WallClock
import studio.surfaces.film.FilmPictures
import studio.surfaces.film.FilmRow
import studio.surfaces.film.KeptLook
import studio.surfaces.film.KeptPart
import studio.surfaces.film.LocalFilmPictures
import studio.surfaces.film.WallRow
import studio.ui.kit.Studio
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** Without the proof of P54.11: its title is not in this tree yet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames and minutes of made-up films.
internal class KeptPartTest {
    private val wall = WallSample.clock(5)
    private val start = wall.wall.span.starts
    private val frame = KeptLook.Frame(Yard.film, 131)
    private val part = KeptLook.Part(Yard.film, 66, 150)
    private val hole = KeptLook.Hole(wall, start + 7, start + 12)
    private val film =
        WallSample.films.films
            .first()
            .run { copy(stills = stills.copy(poster = AssetId("yard-quiet"))) }
    private var opened = 0

    @Composable
    private fun Page(
        pictures: FilmPictures = Yard.pictures,
        content: @Composable () -> Unit,
    ) {
        CompositionLocalProvider(LocalFilmPictures provides pictures) {
            Column(
                Modifier.fillMaxSize().background(Studio.colors.surface0).padding(12.dp),
                Arrangement.spacedBy(12.dp),
            ) { content() }
        }
    }

    @Composable
    private fun Kept() = Page { for (look in listOf(frame, part, hole)) KeptPart(look, Modifier.width(240.dp)) }

    @Composable
    private fun Rows() =
        Page(FilmPictures(WallSample.stills::get)) {
            FilmRow(film, Modifier.width(260.dp))
            WallRow(wall, 405_000, { opened += 10 }, Modifier.width(260.dp))
        }

    private fun FilmPhone.words() = nodes().map { "${it.said} ${it.label}" }

    @Test
    fun everyKeptThingSaysItsTime() =
        filmPhone(content = { Kept() }) {
            val words = words()
            for (time in listOf("0:05.11", "0:02.18 – 0:06.06", "22:07 to 22:12: no camera has a picture")) {
                assertEquals("$words", 1, words.count { time in it })
            }
        }

    @Test
    fun aRowSaysHowLongItIsAndAWallOpens() =
        filmPhone(content = { Rows() }) {
            val words = words()
            assertTrue("$words", words.any { "0:08" in it })
            assertTrue("$words", words.any { "5 cameras, 22:00 to 22:20" in it })
            for (row in nodes().filter { it.clickable }) tap(row.boundsInRoot.center)
            assertEquals("the touch on a film belongs to its message", 10, opened)
        }

    @Test
    fun aWallThatEndsWithinAMinuteNamesTheNextOne() {
        val spec = wall.wall.run { copy(span = span.copy(lengthMs = span.lengthMs + 30_000)) }
        val longer = WallClock(spec, WallSample.films)
        filmPhone(content = { Page { WallRow(longer, 0, {}) } }) {
            assertTrue("${words()}", words().any { "22:00 to 22:21" in it })
        }
    }

    @Test
    fun aHoleLiesWhereItIsInTheWall() {
        filmPhone(content = { Page { KeptPart(hole, Modifier.width(200.dp)) } }) {
            val seen = draw()
            val row = (12..211).map { seen.getPixel(it, 30) }
            val dark = row.indices.filter { row[it] == Color.BLACK }
            assertEquals("from the 7th to the 12th of 20 minutes", 72..117, dark.first()..dark.last())
        }
    }

    private fun shot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        for (dark in listOf(true, false)) {
            for (font in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                lateinit var seen: Bitmap
                filmPhone(font, dark, content) { seen = draw() }
                Shot.capture("kept-$name", ShotConfig(360, 640, dark, font)) { Image(seen.asImageBitmap(), null) }
            }
        }
    }

    @Test
    fun theThreeKeptThings() = shot("things") { Kept() }

    @Test
    fun bothRows() = shot("rows") { Rows() }
}
