package studio.apps.chat

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.BodyRenderer
import studio.apps.chat.media.BodyRenderers
import studio.apps.chat.media.MediaBodyServices
import studio.apps.chat.media.MediaPalette
import studio.apps.chat.media.MediaSlot
import studio.apps.chat.media.MediaTokens
import studio.apps.chat.media.PlaceholderPhoto
import studio.apps.chat.media.RevealedArtwork
import studio.apps.chat.media.mediaSlot
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.timeline.PixelSize
import studio.engine.director.RevealedWorld
import studio.kernel.Lexicon
import studio.script.model.Lexicons
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private typealias PhotoEntry = BodyRenderer<@Composable (PlaceholderPhoto) -> Unit, (PlaceholderPhoto) -> PixelSize>

private class ArtworkHost :
    PhoneHost<Unit, Unit, Unit, ChatRoute, Unit, MediaBodyServices<PlaceholderPhoto>>,
    MediaBodyServices<PlaceholderPhoto> {
    override val session = Unit
    override val title = Unit
    override val lex: Lexicon = Lexicons.defaults
    override val nav: PhoneNavigator<ChatRoute, Unit> get() = error("Unexpected navigation")
    override val services: MediaBodyServices<PlaceholderPhoto> get() = this
    private val photo = PhotoEntry({ it.draw() }, { it.reservation.measure() })
    private val fallback = PhotoEntry({ error("Unknown renderer") }, { error("Unknown size") })
    override val bodyRenderers =
        checkNotNull(
            BodyRenderers.build(fallback, standard = { if (it == "photo") photo else fallback }).getOrNull(),
        )

    override fun rendererKey(row: PlaceholderPhoto): String = row.reservation.key

    override fun intent(intent: Unit): Unit = error("Unexpected story input")

    override fun cue(id: String): Unit = error("Unexpected cue")
}

@Suppress("MagicNumber") // Test dimensions and delivered photo positions.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtPlaceholderShotsTest {
    private val episode = ArtworkEpisode()
    private val host = ArtworkHost()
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
        assertNull(PlaceholderPhoto.resolve(hidden, episode.events.first(), 400, 1f))
        assertNull(PlaceholderPhoto.resolve(scope, episode.events.last(), 400, 1f))
    }

    @Test
    fun bothThemesUseTheVerifiedAspectRatioAndKeepTheBriefOutOfSemantics() {
        val expected = listOf(PixelSize(288, 216), PixelSize(270, 360))
        for ((index, size) in expected.withIndex()) {
            val row = assertNotNull(PlaceholderPhoto.resolve(scope, episode.events[index], 400, 1f))
            val slot = host.mediaSlot(row)
            assertEquals(size, slot.size)
            val light = render(slot, MediaTokens.light, true)
            val dark = render(slot, MediaTokens.dark, true)
            assertFalse(light.sameAs(dark))
            assertFalse(light.sameAs(render(slot, MediaTokens.light, false)))
            assertFalse(dark.sameAs(render(slot, MediaTokens.dark, false)))
        }
    }

    private fun render(
        slot: MediaSlot<PlaceholderPhoto>,
        theme: MediaPalette,
        debug: Boolean,
    ): Bitmap {
        val info = RuntimeEnvironment.getApplication().applicationInfo
        val flags = info.flags
        val viewSize = ChatViewport(slot.size.width, slot.size.height)
        var capture: Bitmap? = null
        try {
            info.flags =
                if (debug) flags or ApplicationInfo.FLAG_DEBUGGABLE else flags and ApplicationInfo.FLAG_DEBUGGABLE.inv()
            withConversation(viewSize, { mediaTheme(theme, host.lex) { slot.draw() } }) { view ->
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
