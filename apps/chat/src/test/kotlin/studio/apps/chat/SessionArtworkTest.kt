package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.SessionArtwork
import studio.engine.query.Timeline
import studio.engine.query.mediaOrigin
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic VM operation addresses, page and zero-delay virtual clock.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class SessionArtworkTest {
    private val episode = MediaSessionFixture()
    private val thread = episode.thread

    @Test
    fun onlyActualRevealedSelectorItemsCanReadCurrentAndLaterVmSteps() {
        episode.playing().use { time ->
            val session = time.director
            val artwork = SessionArtwork(session, episode.pack, episode.cast)
            val selections = mutableListOf<Timeline>()
            time.observe(session.selectors.timeline(episode.context)) { selections.add(it) }
            episode.unlock(time)
            val first = selections.last().items.single()
            assertEquals(3, session.mediaOrigin(thread, first)?.operation)
            assertEquals("wide", artwork.resolve(thread, first, 0)?.card?.assetId)
            assertNull(artwork.resolve(thread, first, 1))
            assertNull(session.mediaOrigin(ThreadId("elsewhere"), first))
            val foreign = SessionArtwork(session, episode.pack.withContentHash("wrong"), episode.cast)
            assertNull(foreign.resolve(thread, first, 0))
            session.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            val added = selections.last().items
            assertEquals(3, added.size)
            assertNull(session.mediaOrigin(thread, added[1]))
            assertEquals(5, session.mediaOrigin(thread, added.last())?.operation)
            assertEquals("tall", artwork.resolve(thread, added.last(), 0)?.card?.assetId)
            assertEquals("wide", artwork.resolve(thread, first, 0)?.card?.assetId)
            session.intent(Intent.Close)
            time.advanceUntilIdle()
            assertNull(session.mediaOrigin(thread, first))
        }
    }

    @Test
    fun restartRemovesTheCardAndRejectsTheOldItemAfterUnlock() {
        episode.playing().use { time ->
            val session = time.director
            val artwork = SessionArtwork(session, episode.pack, episode.cast)
            val timeline = mutableStateOf<Timeline?>(null)
            time.observe(session.selectors.timeline(episode.context)) { timeline.value = it }
            time.advanceUntilIdle()
            withConversation(content = {
                val item = timeline.value?.items?.singleOrNull()
                if (item != null) artwork.resolve(thread, item, 0)?.draw()
            }) { view ->
                assertFalse("PLACEHOLDER" in view.mediaLabels())
                episode.unlock(time)
                view.layoutChat()
                val old = checkNotNull(timeline.value).items.single()
                assertTrue("PLACEHOLDER" in view.mediaLabels())
                session.intent(Intent.StartEpisode(episode.pack.header.episode))
                time.advanceUntilIdle()
                view.layoutChat()
                assertFalse("PLACEHOLDER" in view.mediaLabels())
                assertNull(session.mediaOrigin(thread, old))
                episode.unlock(time)
                view.layoutChat()
                val fresh = checkNotNull(timeline.value).items.single()
                assertEquals(old, fresh)
                assertNotSame(old, fresh)
                assertNull(artwork.resolve(thread, old, 0))
                assertEquals("wide", artwork.resolve(thread, fresh, 0)?.card?.assetId)
                assertTrue("PLACEHOLDER" in view.mediaLabels())
            }
        }
    }
}
