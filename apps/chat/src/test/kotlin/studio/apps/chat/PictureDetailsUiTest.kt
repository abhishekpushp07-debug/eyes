package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.FileInfo
import studio.apps.chat.media.OpenedPage
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.photoViewer
import studio.apps.chat.media.pictureDetails
import studio.apps.chat.media.pictureInfo
import studio.engine.query.pictureFacts
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PictureDetails
import studio.script.model.ir.SayMeta
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.PictureFacts
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// A single still taken before midnight, dispatched after midnight and delivered one minute later.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class PictureDetailsUiTest {
    private val episode = MediaSessionFixture()
    private val details = PictureDetails(StoryClock(1438), StoryClock(1), "Rear camera")
    private val route =
        AppRoute(
            episode.cast.threads
                .single()
                .host,
            episode.thread,
        )
    private val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }

    @Test
    fun revealedStillAnchorsBothClocksAndTheViewerAgreesWithItsMessage() {
        val pack = episode.pictureAction("wide", StoryClock(2), details)
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, pack)
            val state = time.director.state.value
            val row = state.view.items(episode.context).single() as Item.Bubble
            val host = graph.host
            val thread = episode.thread
            val info = assertNotNull(host.pictureInfo(thread, row))
            val midnight = StoryInstant(pack.header.date, StoryClock(0))
            assertEquals(midnight + -2L, info.taken)
            assertEquals(midnight + 1L, info.sent)
            assertEquals("Rear camera", info.device)
            assertNull(host.pictureInfo(thread, row.copy(seq = row.seq + 1)))
            val asset = assertNotNull(graph.services.media(host)).photos.pages(thread, row).single()
            val panel = host.pictureDetails(OpenedPage(PhotoPage(thread, row, 0)), row, asset)
            val size = IntSize(360, 640)
            val zoom = mutableStateOf(ZoomState(size, size))
            withConversation(content = {
                StudioTheme { photoViewer(zoom.value, panel, ViewerActions({}, {})) {} }
            }) { view ->
                SemanticDriver(view).tap("Info")
                view.layoutChat()
                val visible = view.chatTexts().joinToString()
                assertTrue("23:58" in visible && "00:01" in visible && "Rear camera" in visible)
                zoom.value = ZoomState(size, IntSize(360, 650))
                view.layoutChat()
                assertTrue(view.chatTexts().any { "Rear camera" in it })
            }
        }
    }

    @Test
    fun theTableOfTheEpisodeSpeaksForAPictureInAMessageToo() {
        val plain = episode.pictureAction("wide", StoryClock(2), details)
        val made = StoryInstant(plain.header.date, StoryClock(0)) + -90L
        val said = PictureFacts(made = made, device = "Old camera", place = "The yard", edited = true)
        val photo = Photo(AssetId("wide"), made = made, device = said.device, place = said.place, edited = true)
        val table = PhotoTable.TABLE.encode(PhotoTable(emptyList(), listOf(photo)))
        val pack = plain.withTables(plain.tables, mapOf(PhotoTable.TABLE.name to table)).withHashes()
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, pack)
            val row =
                time.director.state.value.view
                    .items(episode.context)
                    .single() as Item.Bubble
            val photos = assertNotNull(graph.services.media(graph.host)).photos
            val asset = photos.pages(episode.thread, row).single()
            assertEquals(said.copy(sent = row.at), photos.pack.pictureFacts(asset, row.at))
            assertEquals(FileInfo(made, row.at, "Old camera"), graph.host.pictureInfo(episode.thread, row))
        }
    }

    @Test
    fun theViewerAndMessageSheetDistinguishDateOnlyFromExactMidnight() {
        val source = episode.pictureAction("wide", StoryClock(0))
        for (dated in listOf(true, false)) {
            val operations = source.ops.toMutableList()
            val photo = operations[3] as Op.Say
            operations[3] = photo.copy(meta = SayMeta(dated = dated))
            val pack =
                EpisodePack(source.header, operations, source.interactions)
                    .withAssets(false, source.header.assetRefs)
                    .withHashes()
            episode.playing(pack).use { time ->
                episode.unlock(time)
                val graph = InstalledChat(time.director, episode.title, pack)
                val state = time.director.state.value
                val row = state.view.items(episode.context).single() as Item.Bubble
                val asset = assertNotNull(graph.services.media(graph.host)).photos.pages(episode.thread, row).single()
                val page = OpenedPage(PhotoPage(episode.thread, row, 0))
                assertEquals(if (dated) "" else "00:00", graph.host.pictureDetails(page, row, asset).time)
                withConversation(content = {
                    StudioTheme { plugin.Screen(route, graph.host) }
                }) { view ->
                    view.settleChat(28)
                    view.layoutChat()
                    val image = view.chatNodes().first { it.config.contains(SemanticsActions.OnLongClick) }
                    assertTrue(assertNotNull(image.config[SemanticsActions.OnLongClick].action).invoke())
                    view.settleChat(24)
                    view.layoutChat()
                    SemanticDriver(view).tap("Message info")
                    view.settleChat(24)
                    view.layoutChat()
                    val labels = view.chatTexts()
                    assertEquals(!dated, labels.any { "00:00" in it })
                    assertTrue(labels.any { pack.header.date.format() in it })
                }
            }
        }
    }

    @Test
    fun messageInfoReportsTheFileEvenWhenItsMessageHasNoTime() {
        val pack = episode.pictureAction("wide", details = details)
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, pack)
            val state = time.director.state.value
            val row = state.view.items(episode.context).single() as Item.Bubble
            assertNull(row.at)
            assertNotNull(state.interaction)
            val info = assertNotNull(graph.host.pictureInfo(episode.thread, row))
            assertNull(info.taken)
            assertNull(info.sent)
            withConversation(ChatViewport(scale = 1.3f), {
                StudioTheme { plugin.Screen(route, graph.host) }
            }) { view ->
                view.settleChat(28)
                view.layoutChat()
                val image =
                    view.chatNodes().first {
                        it.config.contains(SemanticsActions.OnLongClick) && it.boundsInRoot.height > 140f
                    }
                assertTrue(assertNotNull(image.config[SemanticsActions.OnLongClick].action).invoke())
                view.settleChat(24)
                view.layoutChat()
                SemanticDriver(view).tap("Message info")
                view.settleChat(24)
                view.layoutChat()
                val visible = view.chatTexts()
                assertTrue(visible.any { "Rear camera" in it })
                assertFalse(visible.any { it.endsWith("· ") || "23:58" in it || "00:01" in it })
                time.advanceUntilIdle()
                assertNull(time.director.state.value.interaction)
                assertEquals(
                    "Continue",
                    time.director.state.value.director.ready
                        ?.text,
                )
            }
        }
    }
}
