package studio.apps.photos.view

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.photos.Open
import studio.apps.photos.PaintedPictures
import studio.apps.photos.Seat
import studio.apps.photos.clip
import studio.apps.photos.gallery
import studio.apps.photos.may
import studio.apps.photos.photosScreen
import studio.apps.photos.picture
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.Words
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.PackHeader
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import studio.script.model.story.MomentMark
import studio.script.model.story.Photo
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.PhoneClip
import studio.ui.phone.plugin.VideoSlot
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Places on the glass, seconds and frames of films.
internal class ClipPageTest {
    private val frames = ViewFrames()
    private val seat = Seat()
    private val reel = Reel()
    private val answers = mutableListOf<Pair<AssetId, String?>>()
    private val words =
        FilmWords(
            seen = listOf(MomentMark(6, 9, "A van stops at the gate")),
            heard = listOf(HeardLine(10, 14, "Leave it open", "Guard"), HeardLine(2, 4, "A bell")),
        )

    /** Opens and closes a film as the slot of the app does, in the player of Phase 54 over decoders that need no file. */
    private class Reel : VideoSlot {
        private val engine = FakeVideoEngine({ 0L })
        val log = mutableListOf<String>()

        /** The film that has the one decoder. */
        val held: String? get() = log.lastOrNull().takeIf { engine.at(ClipRole.MAIN) != null }

        @Composable
        override fun Clip(
            clip: PhoneClip,
            running: Boolean,
            modifier: Modifier,
            contentDescription: String?,
        ) {
            DisposableEffect(clip, running) {
                val film = if (running) engine.open(clip.ref(), ClipRole.MAIN) else null
                if (film != null) log += clip.film.id
                film?.play()
                onDispose { film?.close() }
            }
            Box(modifier)
        }

        private fun PhoneClip.ref() = ClipRef(AssetId(film.id), true, false, frames, fps)
    }

    private class Life : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private val life = Life()

    private fun film(
        id: String,
        player: VideoSlot?,
        regions: List<ImageRegion> = emptyList(),
    ) = picture(id, 9, Photo.Kind.CLIP, clip = clip(id, 12, words, player, regions))

    @Test
    fun `one film runs at a time and a turned page gives its decoder back`() =
        opened(reel) {
            assertNull(reel.held, "Nothing runs by itself")
            press(PLAY)
            assertEquals("a", reel.held)
            swipe()
            assertEquals(Open("b"), seat.visit.open)
            assertNull(reel.held)
            press(PLAY)
            assertEquals("b", reel.held)
            assertEquals(listOf("a", "b"), reel.log)
        }

    @Test
    fun `stop and back and a pause give the decoder back`() =
        opened(reel) {
            press(PLAY)
            press("Stop")
            assertNull(reel.held)
            press(PLAY)
            life.lifecycle.currentState = Lifecycle.State.STARTED
            frames.advance(64)
            assertNull(reel.held)
            life.lifecycle.currentState = Lifecycle.State.RESUMED
            frames.advance(64)
            assertNull(reel.held, "It does not start again by itself")
            press(PLAY)
            assertEquals("a", reel.held)
            press("Back")
            assertNull(reel.held)
            assertNull(seat.visit.open)
        }

    @Test
    fun `a film that is put back gives its decoder back before it has flown away`() =
        opened(reel, still = false) {
            press(PLAY)
            assertEquals("a", reel.held)
            press("Back", 48)
            assertEquals(Open("a", running = true), seat.visit.open, "It is still on its way")
            assertNull(reel.held)
        }

    @Test
    fun `nobody is asked for a place in a film while it moves`() =
        opened(reel, asked = true) {
            press(PLAY)
            ViewHand(this).tap(middle())
            frames.advance(900)
            assertFalse("Confirm" in texts())
            press("Stop")
            ViewHand(this).tap(middle())
            frames.advance(900)
            assertTrue("Confirm" in texts())
        }

    @Test
    fun `without a player the words tell all of it and the same place answers`() {
        val gate = ImageRegion("gate", "circle", listOf(0.5, 0.5, 0.2), "Gate")
        for (player in listOf(null, reel)) {
            answers.clear()
            opened(player, regions = listOf(gate), asked = true) {
                val told = texts().filter { it in listOf("A bell", "A van stops at the gate", "Guard: Leave it open") }
                val all = listOf("A bell", "A van stops at the gate", "Guard: Leave it open")
                assertEquals(if (player == null) all else all - all[1], told)
                assertEquals(player != null, PLAY in texts())
                assertTrue("0:12" in texts())
                assertEquals(player != null, nodes().flatMap { it.said() }.any { "A van stops" in it })
                ViewHand(this).tap(middle())
                frames.advance(900)
                press("Confirm")
                assertEquals(listOf<Pair<AssetId, String?>>(AssetId("a") to "gate"), answers)
            }
            seat.move { it.look(null) }
        }
    }

    @Test
    fun `the films of an episode come with their posters and one without a file does not run`() {
        val size = FilmSize(24, 2, 16, 9)
        val defs = listOf("a", "b").map { FilmDef(AssetId(it), size, stills("$it-poster"), words) }
        val files = listOf("a" to "clip", "a-poster" to "image").map { (id, kind) -> AssetRef(id, kind, false) }
        val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Sample", may(9), "")
        val clips = pack(header.copy(assetRefs = files), FilmTable.TABLE.encode(FilmTable(defs))).clips(reel)
        assertEquals(listOf(12, 12), clips.values.map(Clip::seconds))
        assertEquals(files.last(), clips.getValue(AssetId("a")).film.poster)
        assertEquals(listOf(true, false), clips.values.map { it.player != null })
        assertEquals(emptyMap(), pack(header, JsonObject(mapOf("films" to JsonPrimitive(3)))).clips(reel))
        assertEquals(emptyMap(), pack(header, null).clips(reel))
    }

    private fun stills(poster: String) = FilmStills(AssetId(poster), FilmStrip(AssetId("strip"), 1, 1))

    private fun pack(
        header: PackHeader,
        films: JsonObject?,
    ) = EpisodePack(header, emptyList())
        .withTables(emptyMap(), listOfNotNull(films?.let { FilmTable.TABLE.name to it }).toMap())

    private fun opened(
        player: VideoSlot?,
        regions: List<ImageRegion> = emptyList(),
        asked: Boolean = false,
        still: Boolean = true,
        play: ComposeView.() -> Unit,
    ) = frames.mount { view ->
        val page = gallery(listOf(film("a", player, regions), film("b", player)))
        val spot: (AssetId, String?) -> Unit = { asset, region -> answers += asset to region }
        val links = StoryLinks(spot = spot.takeIf { asked })
        view.setContent {
            StudioTheme(reduceMotion = still) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of("en"),
                    LocalLifecycleOwner provides life,
                ) {
                    photosScreen(page, seat, PaintedPictures, links)
                }
            }
        }
        frames.advance(64)
        seat.move { it.look(Open("a")) }
        frames.advance(400)
        (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
        view.play()
    }

    private fun ComposeView.swipe() {
        val hand = ViewHand(this)
        hand.down(Offset(300f, 250f))
        hand.moves(Offset(60f, 254f))
        hand.up()
        frames.advance(1_200)
    }

    private fun ComposeView.nodes() =
        (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)

    /** The words under a film push it up. A finger goes where the picture is. */
    private fun ComposeView.middle() =
        nodes()
            .single { it.config.getOrNull(SemanticsProperties.Role) == Role.Image && it.said().isNotEmpty() }
            .boundsInRoot.center

    private fun ComposeView.texts() =
        nodes().flatMap { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }
        }

    private fun ComposeView.press(
        label: String,
        wait: Long = 200,
    ) {
        val button =
            nodes().single { node ->
                SemanticsActions.OnClick in node.config &&
                    label in node.said() +
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .map { it.text }
            }
        assertEquals(true, button.config[SemanticsActions.OnClick].action?.invoke())
        frames.advance(wait)
    }

    private fun SemanticsNode.said() = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private companion object {
        const val PLAY = "Play"
    }
}
