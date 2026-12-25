package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.SessionPhotos
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.EpisodePack
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // The test holds the mounted viewport and records the bucketed thumbnail dimensions.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class SessionPhotoPrefetchTest {
    private val episode = MediaSessionFixture(mixedAlbum = true)
    private val window = IntSize(640, 480)
    private val slot = SessionPhotosTest.RecordingImages()

    @Test
    fun reusingAnAssetAcrossRevealedRowsPrefetchesEachMountedSizeOnce() {
        val pack = repeatedPicturePack()
        episode.playing(pack).use { time ->
            val photos = SessionPhotos(time.director, pack, episode.cast, slot)
            val reads = mutableListOf<String>()
            time.scope.launch {
                photos.observe(episode.thread, window) { asset ->
                    reads.add(asset.id)
                    window
                }
            }
            episode.unlock(time)
            val first =
                time.director.state.value.view
                    .items(episode.context)
                    .single()
            val later = mutableStateOf<Item?>(null)
            withConversation(content = {
                Column {
                    photos.thumbnail(PhotoPage(episode.thread, first, 0), window)
                    later.value?.let { photos.thumbnail(PhotoPage(episode.thread, it, 0), window) }
                }
            }) { view ->
                view.layoutChat()
                assertEquals(1, view.mediaLabels().count { it == "real" })
                time.director.intent(Intent.Play(Input.Send))
                time.advanceUntilIdle()
                later.value =
                    time.director.state.value.view
                        .items(episode.context)
                        .last()
                view.layoutChat()
                assertEquals(2, view.mediaLabels().count { it == "real" })
                assertEquals(listOf("real" to IntSize(320, 224)), slot.prefetched)
                assertEquals(listOf("real"), slot.viewers)
                assertEquals(slot.viewers, reads)
            }
        }
    }

    private fun repeatedPicturePack(): EpisodePack {
        val original =
            episode.pack.header.assetRefs
                .single { it.id == "real" }
        val refs =
            episode.pack.header.assetRefs.map {
                if (it.id == "second") it.copy(id = original.id, hash = original.hash) else it
            }
        return episode.pack.withAssets(false, refs).withHashes()
    }
}
