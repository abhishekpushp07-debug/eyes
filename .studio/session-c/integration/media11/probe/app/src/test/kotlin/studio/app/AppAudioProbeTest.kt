package studio.app

import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.AppDispatchers
import studio.platform.AssetPackSource
import studio.ui.phone.plugin.VoiceTarget
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic voice operation and playback speed.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class AppAudioProbeTest : LifecycleOwner {
    override val lifecycle = LifecycleRegistry(this)
    private val episode = MediaSessionFixture(voice = true)

    @Test
    fun realServicesRejectEqualCopiedAssetsAndPriorPlayback() {
        val app = RuntimeEnvironment.getApplication()
        lifecycle.currentState = Lifecycle.State.CREATED
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { worker ->
            val packs = AssetPackSource(app, AppDispatchers(worker, worker, worker), release = true)
            AppImages(app, packs, worker, floorTier = true).use { images ->
                episode.playing().use { time ->
                    episode.unlock(time)
                    val factory = AppAudio(app, lifecycle, packs, images)
                    checkServices(time, factory)
                }
            }
        }
        lifecycle.currentState = Lifecycle.State.DESTROYED
    }

    private fun checkServices(
        time: MediaSession,
        factory: AppAudio,
    ) {
        val session = time.director
        val services = factory.forSession(session, episode.title, episode.pack)
        val first = target(time)
        assertFalse(unavailable(services, first))
        assertTrue(unavailable(services, VoiceTarget(first.thread, first.item, first.asset.copy())))
        checkPause(time, services, first)
        session.intent(Intent.StartEpisode(episode.pack.header.episode))
        time.advanceUntilIdle()
        episode.unlock(time)
        val next = target(time)
        assertEquals(first.item, next.item)
        assertTrue(unavailable(services, next))
        assertTrue(unavailable(services, first))
        shadowOf(Looper.getMainLooper()).idle()
        services.toggle(first, 1f)
        services.close()
        factory.forSession(session, episode.title, episode.pack).use { fresh ->
            assertFalse(unavailable(fresh, next))
            assertTrue(unavailable(fresh, first))
            fresh.close()
            assertTrue(unavailable(fresh, next))
        }
        factory.forSession(session, episode.title.copy(assets = emptyMap()), episode.pack).use { foreign ->
            assertTrue(unavailable(foreign, next))
        }
    }

    private fun checkPause(
        time: MediaSession,
        services: SessionMedia,
        first: VoiceTarget,
    ) {
        time.director.intent(Intent.Pause)
        time.advanceUntilIdle()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(unavailable(services, first))
        services.toggle(first, 1f)
        assertEquals(0L, services.positionMs(first))
        time.director.intent(Intent.Resume)
        time.advanceUntilIdle()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(unavailable(services, first))
    }

    private fun target(time: MediaSession): VoiceTarget {
        val item =
            time.director.state.value.view
                .items(episode.context)
                .single() as Item.Bubble
        return VoiceTarget(
            episode.thread,
            item,
            episode.pack.header.assetRefs
                .single { it.op == 3 },
        )
    }

    private fun unavailable(
        owner: SessionMedia,
        target: VoiceTarget,
    ): Boolean = runBlocking { owner.updates(target).first().unavailable }
}
