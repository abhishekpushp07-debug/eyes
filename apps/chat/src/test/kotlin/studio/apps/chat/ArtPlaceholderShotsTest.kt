package studio.apps.chat

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.MediaPalette
import studio.apps.chat.media.MediaReservation
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.PackArtwork
import studio.apps.chat.media.RevealedArtwork
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.rendererKey
import studio.apps.chat.timeline.PixelSize
import studio.engine.director.RevealedWorld
import studio.engine.world.Item
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Test dimensions and delivered photo positions.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtPlaceholderShotsTest {
    private val episode = ArtworkEpisode()
    private val world = episode.step.world
    private val scope = visibleThrough(world.seq)

    private fun visibleThrough(seq: Int) = RevealedArtwork(episode.pack, world, RevealedWorld(world, seq, episode.pack))

    @Test
    fun aPrematureRevealAndAMixedAlbumCannotEnterTheSinglePhotoSlot() {
        val hidden =
            visibleThrough(
                episode.events
                    .first()
                    .item.seq
                    .dec(),
            )
        assertNull(hidden.resolve(episode.events.first(), 0))
        val album = episode.events.last().item as Item.Bubble
        assertEquals("album", album.body.rendererKey())
    }

    @Test
    fun bothThemesUseTheVerifiedAspectRatioAndKeepTheBriefOutOfSemantics() {
        val expected = listOf(PixelSize(288, 216), PixelSize(270, 360))
        for ((index, size) in expected.withIndex()) {
            val event = episode.events[index]
            val art = assertNotNull(scope.resolve(event, 0))
            val photo = event.item as Item.Bubble
            val source = PixelSize(art.card.widthPx, art.card.heightPx)
            val reservation = MediaReservation(photo.body, 400, 1f, source)
            assertEquals("photo", reservation.key)
            assertEquals(size, reservation.measure())
            val light = render(art, size, MediaTokens.light, true)
            val dark = render(art, size, MediaTokens.dark, true)
            assertFalse(light.sameAs(dark))
            assertFalse(light.sameAs(render(art, size, MediaTokens.light, false)))
            assertFalse(dark.sameAs(render(art, size, MediaTokens.dark, false)))
        }
    }

    private fun render(
        art: PackArtwork,
        size: PixelSize,
        theme: MediaPalette,
        debug: Boolean,
    ): Bitmap {
        val info = RuntimeEnvironment.getApplication().applicationInfo
        val flags = info.flags
        val viewSize = ChatViewport(size.width, size.height)
        var capture: Bitmap? = null
        try {
            info.flags =
                if (debug) flags or ApplicationInfo.FLAG_DEBUGGABLE else flags and ApplicationInfo.FLAG_DEBUGGABLE.inv()
            withConversation(viewSize, { mediaTheme(theme, Lexicons.defaults) { art.draw() } }) { view ->
                capture = view.captureChat()
                assertTrue(view.mediaLabels().containsAll(listOf("PHOTO", "PLACEHOLDER", "Artist · 12:30")))
                for (merged in listOf(false, true)) {
                    val semantics = view.mediaNodes(merged).map { it.config.toString() }
                    assertFalse(semantics.any { ArtworkEpisode.WIDE_CUE in it || ArtworkEpisode.TALL_CUE in it })
                }
            }
        } finally {
            info.flags = flags
        }
        return checkNotNull(capture)
    }
}
