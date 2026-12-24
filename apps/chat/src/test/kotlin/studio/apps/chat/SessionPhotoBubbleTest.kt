package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.Receipts
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBounds
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.sessionPhotos
import studio.apps.chat.timeline.ThreadTicks
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.script.model.ir.AssetRef
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Single photo layout, authored time, sequence and animation frames.
class SessionPhotoBubbleTest :
    PhotoServices,
    PhotoSlot,
    PhoneNavigator<Unit, Unit> {
    private val episode = MediaSessionFixture(outgoing = true)
    private val frame = IntSize(320, 224)
    private var draws = 0
    private var prefetches = 0
    private val opened = mutableListOf<PhotoBounds>()
    private var selected = 0
    private val actions = PhotoActions({ opened.add(it) }, { selected++ })

    @Test
    fun outgoingReceiptUpdatesLeaveThePictureComposedAndDetachOnHostClose() {
        episode.playing().use { time ->
            episode.unlock(time)
            val frames = mutableListOf<DirectorState>()
            time.observe(time.director.state) { frames.add(it.director) }
            val item = sendPhoto(time)
            val seq = item.seq.toLong()
            val changed = frames.filter { it.revealed >= item.seq && it.receipts[item.seq] != null }
            assertTrue(changed.distinctBy { it.receipts[item.seq] }.size >= 2)
            val receipts = Receipts(ThreadTicks(), changed.first())
            receipts.sent(seq, assertNotNull(item.at))
            val prior = assertNotNull(receipts.attach(seq))
            val host = SessionPhoneHost(time.director, episode.title, this, this) {}
            val photos = assertNotNull(host.sessionPhotos(time.director, episode.pack))
            var scope: CoroutineScope? = null
            withConversation(content = {
                scope = rememberCoroutineScope()
                photos.bubble(PhotoPage(episode.thread, item, 0), frame, actions, receipts)
            }) { view ->
                assertTrue("Shared frame" in view.mediaLabels())
                assertTrue("Forwarded" in view.mediaLabels())
                assertTrue("outgoing" in view.mediaLabels())
                assertFalse(prior.hasReceipt)
                assertNull(receipts.attach(seq))
                val before = draws
                checkNotNull(scope).launch { receipts.update(changed.last()) }
                view.settleChat(15)
                assertEquals(before, draws)
                assertEquals(1, prefetches)
                host.close()
                view.layoutChat()
                assertFalse("Shared frame" in view.mediaLabels())
                assertFalse("outgoing" in view.mediaLabels())
                assertNotSame(prior, assertNotNull(receipts.attach(seq)))
                receipts.detach(seq)
            }
        }
    }

    @Test
    fun pauseDisablesRetainedPhotoActionsBeforeTheNextLayout() {
        episode.playing().use { time ->
            episode.unlock(time)
            val host = SessionPhoneHost(time.director, episode.title, this, this) {}
            val photos = assertNotNull(host.sessionPhotos(time.director, episode.pack))
            val item =
                time.director.state.value.view
                    .items(episode.context)
                    .single()
            withConversation(content = {
                photos.bubble(PhotoPage(episode.thread, item, 0), frame, actions)
            }) { view ->
                val open = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
                time.director.intent(Intent.Pause)
                time.advanceUntilIdle()
                assertFalse(open())
                view.layoutChat()
                assertFalse("Blue sky" in view.mediaLabels())
                time.director.intent(Intent.Resume)
                time.advanceUntilIdle()
                view.layoutChat()
                assertTrue("Blue sky" in view.mediaLabels())
                assertTrue(opened.isEmpty())
                val current = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
                assertTrue(current())
                assertEquals(1, opened.size)
            }
            host.close()
        }
    }

    @Test
    fun incomingPhotoOpensAtItsReservationAndRejectsRetainedTaps() {
        episode.playing().use { time ->
            episode.unlock(time)
            val host = SessionPhoneHost(time.director, episode.title, this, this) {}
            val photos = assertNotNull(host.sessionPhotos(time.director, episode.pack))
            val item =
                time.director.state.value.view
                    .items(episode.context)
                    .single()
            withConversation(content = {
                photos.bubble(PhotoPage(episode.thread, item, 0), frame, actions)
            }) { view ->
                assertTrue("Blue sky" in view.mediaLabels())
                assertTrue("PLACEHOLDER" in view.mediaLabels())
                assertFalse("Forwarded" in view.mediaLabels())
                val open = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
                val select =
                    view.mediaNodes().firstNotNullOf {
                        it.config
                            .getOrNull(
                                SemanticsActions.OnLongClick,
                            )?.action
                    }
                assertTrue(open())
                assertTrue(select())
                val origin = opened.single()
                assertEquals(frame.width.toFloat(), origin.width)
                assertEquals(frame.height.toFloat(), origin.height)
                host.close()
                assertFalse(open())
                assertFalse(select())
                assertEquals(1, selected)
                assertEquals(1, opened.size)
                assertEquals(0, prefetches)
            }
        }
    }

    private fun sendPhoto(time: MediaSession): Item {
        time.director.intent(Intent.SetPace(Pace.NORMAL))
        time.advance(0L)
        time.director.intent(Intent.Play(Input.Send))
        time.advanceUntilIdle()
        return time.director.state.value.view
            .items(episode.context)[1]
    }

    override val images: PhotoSlot get() = this

    override fun thumbnailSize(bounds: IntSize): IntSize = bounds

    override fun viewerSize(
        window: IntSize,
        source: IntSize,
    ): IntSize = source

    override suspend fun prefetchViewer(
        asset: AssetRef,
        sizePx: IntSize,
    ): Unit = error("Not observing the viewer")

    override fun prefetch(
        asset: AssetRef,
        sizePx: IntSize,
    ) {
        prefetches++
    }

    @Composable
    @Suppress("ktlint:standard:function-naming") // Matches the ImageSlot contract.
    override fun Image(asset: PhoneImage, sizePx: IntSize, modifier: Modifier, contentDescription: String?) {
        SideEffect { draws++ }
        assertEquals(frame, sizePx)
        Box(modifier.semantics { this.contentDescription = asset.ref.id })
    }

    override fun open(
        app: AppId,
        route: Unit,
    ): Unit = error("Unexpected navigation")

    override fun push(route: Unit): Unit = error("Unexpected push")

    override fun back(): Unit = error("Unexpected back")

    override fun home(): Unit = error("Unexpected home")

    override fun showSurface(request: Unit): Unit = error("Unexpected surface")
}
