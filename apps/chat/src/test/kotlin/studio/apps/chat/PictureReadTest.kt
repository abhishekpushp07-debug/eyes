package studio.apps.chat

import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.photoViewer
import studio.apps.chat.media.readPicture
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PictureDetails
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// First four synthetic operations enter, jump, skip a photo and then emit one real viewer target.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class PictureReadTest {
    private val episode = MediaSessionFixture()

    @Test
    fun openingDetailsReportsOnlyTheOfferedRevealedFileOnce() {
        val pack = episode.pictureAction("wide")
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, pack)
            val state = time.director.state.value
            val row = state.view.items(episode.context).single() as Item.Bubble
            val size = IntSize(360, 640)
            val zoom = ZoomState(size, size)
            val detail = ViewerDetails("Artist", "12:30", "4:3")
            val controls = ViewerActions({}, {}, readInfo = { graph.host.readPicture(episode.thread, row) })
            withConversation(content = { StudioTheme { photoViewer(zoom, detail, controls) {} } }) { view ->
                val driver = SemanticDriver(view)
                graph.host.readPicture(episode.thread, row.copy(seq = row.seq + 1))
                time.advance(0L)
                assertEquals(assertNotNull(state.interaction), time.director.state.value.interaction)
                driver.tap("Info")
                time.advanceUntilIdle()
                view.layoutChat()
                val accepted = time.director.state.value
                assertNull(accepted.interaction)
                assertEquals("Continue", accepted.director.ready?.text)
                driver.tap("Info")
                view.layoutChat()
                driver.tap("Info")
                time.advanceUntilIdle()
                assertEquals(accepted, time.director.state.value)
                assertNull(time.director.state.value.lastRejection)
            }
        }
    }

    @Test
    fun aDifferentFileTargetCannotBeConsumedByThisPhoto() {
        val pack = episode.pictureAction("other")
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, pack)
            val state = time.director.state.value
            val row = state.view.items(episode.context).single() as Item.Bubble
            graph.host.readPicture(episode.thread, row)
            time.advance(0L)
            assertEquals(assertNotNull(state.interaction), time.director.state.value.interaction)
            assertNull(time.director.state.value.lastRejection)
        }
    }
}

@Suppress("MagicNumber") // The same first four operations back the viewer and the message menu.
internal fun MediaSessionFixture.pictureAction(
    asset: String,
    clock: StoryClock? = null,
    details: PictureDetails? = null,
): EpisodePack {
    val option = OptionDef("Read", targets = listOf(Target.File(AssetId(asset))))
    val prompt = InteractionDef(Presentation.ACTION, null, Resolution.COMMIT, "Inspect", null, listOf(option))
    val photo = pack.ops[3] as Op.Say
    val timed = photo.copy(at = clock?.let { StoryInstant(pack.header.date, it) })
    val ops = pack.ops.take(3) + timed + Op.Ask(0) + pack.ops.drop(4)
    val refs =
        pack.header.assetRefs.filter { it.op == 3 }.map {
            if (it.id == asset) it.copy(details = details) else it
        }
    return EpisodePack(pack.header, ops, listOf(prompt)).withAssets(false, refs).withHashes()
}
