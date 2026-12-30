package studio.surfaces

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.media.video.api.ClipRole
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** Films in the conversation of the app itself: one was sent to him, one he sent, and one nobody can show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Hours and places of made-up messages.
internal class FilmRowTest : FilmConversation() {
    @Test
    fun everyFilmSaysItsLengthWhoSentItAndWhen() {
        for (font in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
            for (dark in listOf(true, false)) {
                lateinit var seen: Bitmap
                conversation(font, dark) {
                    sends()
                    val rows = films()
                    assertEquals("${nodes().map { it.said }}", 2, rows.size)
                    val (his, own) = rows
                    for (word in listOf("The yard, last night.", "Nia", "22:41")) assertTrue(his.said, word in his.said)
                    for ((row, time) in listOf(his to "22:41", own to "22:43")) {
                        assertTrue(row.said, row.said.startsWith("Video 0:10") && time in row.said)
                        assertTrue("on the picture: ${row.label}", "0:10" in row.label && time in row.label)
                        assertEquals("Play", row.config[SemanticsActions.OnClick].label)
                    }
                    seen = draw()
                }
                Shot.capture("film-in-chat", ShotConfig(360, 640, dark, font)) { Image(seen.asImageBitmap(), null) }
            }
        }
    }

    /** A conversation full of films costs a phone their first pictures and nothing else. */
    @Test
    fun nobodyHasTouchedThemSoOnlyTheirFirstPicturesAreRead() =
        conversation {
            turn(60)
            assertEquals(setOf(Yard.poster.value), pictures)
            assertNull(engine.at(ClipRole.MAIN))
        }

    @Test
    fun oneThatNobodyCanShowIsStillSaid() =
        conversation {
            val lost = nodes().filter { "Video 0:10" in it.said }.map { it.id } - films().map { it.id }.toSet()
            assertEquals("${nodes().map { it.said }}", 1, lost.size)
        }
}
