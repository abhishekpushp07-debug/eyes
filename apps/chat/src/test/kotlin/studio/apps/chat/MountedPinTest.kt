package studio.apps.chat

import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.live.ChatCues
import studio.apps.chat.timeline.saveMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class MountedPinTest {
    @Test
    fun cueFollowsTheConfirmedPinAndDoesNotRepeatAfterAnAlreadySavedOrDetachedTap() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val sounds = mutableListOf<String>()
            val touches = mutableListOf<String>()
            val cues =
                ChatCues(episode.title.manifest.phone, emptyMap(), { _, id -> sounds += id }, { _, id ->
                    touches +=
                        id
                })
            val row =
                time.director.state.value.view
                    .items(episode.context)
                    .single()
            val target = MessageTarget(episode.thread, row.seq.toLong())

            fun save() {
                val job = time.scope.launch { graph.host.saveMessage(target, cues) }
                time.advanceUntilIdle()
                assertTrue(job.isCompleted)
            }
            save()
            save()
            assertNull(time.director.state.value.lastRejection)
            graph.host.close()
            save()
            assertEquals(listOf("ui.pin"), sounds)
            assertEquals(listOf("confirm"), touches)
        }
    }
}
