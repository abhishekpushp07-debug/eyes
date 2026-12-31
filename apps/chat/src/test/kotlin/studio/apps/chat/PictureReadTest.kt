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
import studio.engine.director.Gate
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PictureDetails
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.media.readDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    /** Nobody refuses it aloud either: he has only read a page. */
    @Test
    fun aStoryThatStandsStillHearsNothing() =
        reads { read, time ->
            time.director.intent(Intent.Pause)
            time.advance(0L)
            read()
            time.advance(0L)
            assertNotNull(time.director.state.value.interaction)
            assertNull(time.director.state.value.lastRejection)
            time.director.intent(Intent.Resume)
            time.advanceUntilIdle()
            read()
            time.advanceUntilIdle()
            assertNull(time.director.state.value.interaction, "control")
        }

    /** The phone locks itself in the middle of the evening, and a question is asked behind the lock. Nobody refuses it aloud. */
    @Test
    fun aLockedPhoneHearsNothing() {
        val asks = episode.pictureAction("wide")
        val ops = asks.ops.take(4) + Op.Lock("Night", false) + asks.ops.drop(4)
        val pack =
            EpisodePack(
                asks.header,
                ops,
                asks.interactions,
            ).withAssets(false, asks.header.assetRefs).withHashes()
        episode.playing(pack).use { time ->
            episode.unlock(time)
            assertTrue(time.director.state.value.director.locked)
            assertNotNull(time.director.state.value.interaction, "control: the question is there")
            time.readsNothing(pack) {
                time.director.intent(Intent.Unlock())
                time.advanceUntilIdle()
            }
        }
    }

    /** The question stands first and the phone is open: only the gate is before it. What nobody has asked takes no answer. */
    @Test
    fun aGateHearsNothing() {
        val asks = episode.pictureAction("wide")
        val pack =
            EpisodePack(
                asks.header,
                listOf(Op.Ask(0)),
                asks.interactions,
            ).withAssets(false, emptyList()).withHashes()
        episode.playing(pack, Gate(Long.MAX_VALUE, "Later")).use { time ->
            time.director.intent(Intent.Unlock())
            // It waits by the clock on the wall. Going on until all is still would wait it out.
            time.advance(0L)
            val screen = time.director.state.value.director
            assertNotNull(screen.gate)
            assertFalse(screen.locked)
            time.readsNothing(pack) {
                time.director.intent(Intent.ClearGate)
                time.advance(0L)
            }
        }
    }

    private fun MediaSession.readsNothing(
        pack: EpisodePack,
        opens: () -> Unit,
    ) {
        val host = InstalledChat(director, episode.title, pack).host
        host.readDetails(director, AssetId("wide"))
        advance(0L)
        assertNull(director.state.value.lastRejection)
        opens()
        assertNotNull(director.state.value.interaction, "It was heard too early")
        host.close()
    }

    /** Nobody says which picture of the set he means. The first one is a guess. */
    @Test
    fun aSetWithoutAChosenPictureIsSilent() {
        val set = MediaSessionFixture(mixedAlbum = true)
        val pack = set.pictureAction("real")
        set.playing(pack).use { time ->
            set.unlock(time)
            val host = InstalledChat(time.director, set.title, pack).host
            val row =
                time.director.state.value.view
                    .items(set.context)
                    .single() as Item.Bubble
            host.readPicture(set.thread, row)
            time.advanceUntilIdle()
            assertNotNull(time.director.state.value.interaction)
            host.readPicture(set.thread, row, 0)
            time.advanceUntilIdle()
            assertNull(time.director.state.value.interaction, "control")
            host.close()
        }
    }

    /** A page may live on behind the one he looks at. The photos have a conversation of their own here, and its list is another. */
    @Test
    fun aPageHeHasLeftIsSilent() {
        val elsewhere =
            listOf(OpContext.InThread(ThreadId("other")), OpContext.InApp(AppId("photos")), OpContext.InScene, null)
        for (place in elsewhere) {
            reads { read, time ->
                time.director.intent(Intent.Focus(place))
                time.advanceUntilIdle()
                read()
                time.advanceUntilIdle()
                assertNotNull(time.director.state.value.interaction, "He looks at $place")
            }
        }
    }

    private fun withNeighbour(): Cast {
        val own = episode.cast.threads.single()
        val other = ThreadDef(ThreadId("other"), "Other", own.kind, "Other", AppId("photos"), own.members)
        return Cast(episode.cast.contacts, listOf(own, other))
    }

    private fun reads(check: (() -> Unit, MediaSession) -> Unit) {
        val pack = episode.pictureAction("wide", wants = Details(Target.File(AssetId("wide"))))
        episode.playing(pack).use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title.copy(cast = withNeighbour()), pack)
            val row =
                time.director.state.value.view
                    .items(episode.context)
                    .single() as Item.Bubble
            check({ graph.host.readPicture(episode.thread, row) }, time)
            graph.host.close()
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
    wants: Target = Target.File(AssetId(asset)),
): EpisodePack {
    val option = OptionDef("Read", targets = listOf(wants))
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
