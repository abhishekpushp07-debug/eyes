package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.AlbumActions
import studio.apps.chat.media.OpenedPage
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.regionListener
import studio.apps.chat.media.singlePicture
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PictureMetadata
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.shell.LocalAnswerLead
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Two synthetic rectangles, a portrait phone and a stale second page.
class InstalledRegionsTest {
    private val episode = MediaSessionFixture()

    private val missed = mutableListOf<SessionState>()
    private val led = mutableListOf<Ctx>()

    @Composable
    private fun hearing(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalAnswerMiss provides missed::add, LocalAnswerLead provides { led += it }) {
            StudioTheme { content() }
        }

    private fun selection(): EpisodePack {
        val source = episode.pictureAction("wide")
        val asset = source.header.assetRefs.single()
        val regions =
            listOf(
                ImageRegion("left", "rect", listOf(0.1, 0.4, 0.2, 0.2), "Door handle"),
                ImageRegion("right", "rect", listOf(0.7, 0.4, 0.2, 0.2), "Window ledge"),
            )
        val picture = asset.copy(picture = PictureMetadata("Front porch", regions))
        val option = OptionDef("Inspect", targets = listOf(Target.Hotspot(AssetId(asset.id), "right")))
        val prompt = InteractionDef(Presentation.ACTION, null, Resolution.COMMIT, "Look", null, listOf(option))
        return EpisodePack(source.header, source.ops, listOf(prompt)).withAssets(false, listOf(picture)).withHashes()
    }

    @Test
    fun installedViewerOffersEveryLabelAndAcceptsOnlyTheRevealedChoice() {
        val pack = selection()
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val session = time.director
            val graph = InstalledChat(session, episode.title, pack)
            val host = graph.host
            val photos = assertNotNull(graph.services.media(host)).photos
            val state = session.state.value
            val item = state.view.items(episode.context).single() as Item.Bubble
            val page = OpenedPage(PhotoPage(episode.thread, item, 0))
            val actions = AlbumActions({}, {})
            withConversation(content = {
                hearing { host.singlePicture(photos, page, IntSize(360, 640), actions) }
            }) { view ->
                view.settleChat(12)
                view.layoutChat()
                val labels = view.mediaLabels()
                assertTrue("Door handle" in labels && "Window ledge" in labels)
                assertFalse("left" in labels || "right" in labels)
                val driver = SemanticDriver(view)
                driver.tap("Door handle")
                time.advanceUntilIdle()
                assertEquals(assertNotNull(state.interaction), session.state.value.interaction)
                assertEquals(listOf(state), missed, "He showed another place, and nobody tells him")
                driver.tap("Window ledge")
                time.advanceUntilIdle()
                view.settleChat(12)
                view.layoutChat()
                assertNull(session.state.value.interaction)
                assertEquals(
                    "Continue",
                    session.state.value.director.ready
                        ?.text,
                )
                assertFalse("Window ledge" in view.mediaLabels())
                assertEquals(listOf<Ctx>(episode.context), led, "The reply is told behind the picture")
            }
        }
    }

    @Test
    fun wrongPageLostFocusAndRetainedTapsCannotSelectTheAnswer() {
        val pack = selection()
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val session = time.director
            val graph = InstalledChat(session, episode.title, pack)
            val host = graph.host
            val photos = assertNotNull(graph.services.media(host)).photos
            val state = session.state.value
            val item = state.view.items(episode.context).single() as Item.Bubble
            val shown = PhotoPage(episode.thread, item, 0)
            val hidden = PhotoPage(episode.thread, item, 1)
            val stale = PhotoPage(episode.thread, item.copy(seq = item.seq + 1), 0)
            var listener: ((String) -> Unit)? = null
            withConversation(content = {
                listener = host.regionListener(photos, shown)
                assertNull(host.regionListener(photos, hidden))
                assertNull(host.regionListener(photos, stale))
            }) { view ->
                view.layoutChat()
                val tap = assertNotNull(listener)
                session.intent(Intent.Focus(null))
                time.advanceUntilIdle()
                tap("right")
                time.advanceUntilIdle()
                listener = tap
            }
            session.intent(Intent.Focus(episode.context))
            time.advanceUntilIdle()
            assertNotNull(listener)("right")
            time.advanceUntilIdle()
            assertEquals(assertNotNull(state.interaction), session.state.value.interaction)
            assertNull(session.state.value.lastRejection)
        }
    }
}
