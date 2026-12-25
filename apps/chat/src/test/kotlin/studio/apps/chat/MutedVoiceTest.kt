package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.liveConversation
import studio.apps.chat.media.LocalVoiceMuted
import studio.apps.chat.media.liveAttachment
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.VoicePlayback
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val ROW_WIDTH = 288

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class MutedVoiceTest {
    private val episode = MediaSessionFixture(voice = true)

    @Test
    fun mutingAnAvailableVoiceRevealsTextWithoutPlayingAndKeepsPausePrivate() {
        episode.playing().use { time ->
            episode.unlock(time)
            val chat = InstalledChat(time.director, episode.title, episode.pack)
            chat.services.transcripts = false
            val note =
                time.director.state.value.view
                    .items(episode.context)
                    .single() as Item.Bubble
            val muted = mutableStateOf(false)
            withConversation(content = {
                CompositionLocalProvider(LocalVoiceMuted provides muted.value) {
                    StudioTheme {
                        liveConversation(chat.host, episode.thread) {
                            liveAttachment(chat.host, episode.thread, note, ROW_WIDTH)
                        }
                    }
                }
            }) { view ->
                assertFalse("Spoken words" in view.mediaLabels())
                assertTrue(view.mediaLabels().containsAll(CONTROLS))
                assertFalse(OFF in view.mediaLabels())
                muted.value = true
                view.layoutChat()
                assertTrue("Spoken words" in view.mediaLabels())
                assertTrue(view.mediaLabels().none(CONTROLS::contains))
                assertTrue(OFF in view.mediaLabels())
                view.verifyPauseResumeAndUnmute(time, muted)
                muted.value = true
                chat.voices.playback.value = VoicePlayback(unavailable = true)
                view.layoutChat()
                assertTrue("Unavailable" in view.mediaLabels())
                assertFalse(OFF in view.mediaLabels())
                assertTrue(chat.voices.toggles.isEmpty())
                assertTrue(chat.voices.seeks.isEmpty())
            }
            chat.host.close()
        }
    }

    private fun ComposeView.verifyPauseResumeAndUnmute(
        time: MediaSession,
        muted: MutableState<Boolean>,
    ) {
        time.director.intent(Intent.Pause)
        time.advanceUntilIdle()
        layoutChat()
        assertFalse("Spoken words" in mediaLabels())
        time.director.intent(Intent.Resume)
        time.advanceUntilIdle()
        layoutChat()
        assertTrue("Spoken words" in mediaLabels())
        muted.value = false
        layoutChat()
        assertFalse("Spoken words" in mediaLabels())
        assertTrue(mediaLabels().containsAll(CONTROLS))
    }

    private companion object {
        val CONTROLS = listOf("Play", "Seek", "1×")
        const val OFF = "Sound is off"
    }
}
