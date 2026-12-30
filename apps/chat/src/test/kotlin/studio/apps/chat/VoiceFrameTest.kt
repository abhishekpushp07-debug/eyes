package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.LocalVoiceFrame
import studio.apps.chat.media.VoiceFrame
import studio.apps.chat.media.sessionVoice
import studio.engine.world.Item
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.VoiceTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What a title lays around the wave of a voice note. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class VoiceFrameTest {
    private val episode = MediaSessionFixture(voice = true)
    private val slot = SessionVoiceTest.RecordingVoice()

    @Test
    fun aFrameKnowsTheNoteAndLeavesItsWaveWhereItWas() {
        episode.playing().use { time ->
            episode.unlock(time)
            val host = SessionPhoneHost(time.director, episode.title, SessionVoiceTest.NoNavigation, slot) {}
            val voice = assertNotNull(host.sessionVoice(time.director, episode.pack))
            val note =
                time.director.state.value.view
                    .items(episode.context)
                    .single()
            val framed = mutableSetOf<Pair<VoiceTarget, AudioSlot>>()
            val around: VoiceFrame = { target, audio, wave ->
                framed += target to audio
                wave()
            }

            fun wave(frame: VoiceFrame?): Rect {
                lateinit var place: Rect
                withConversation(content = {
                    CompositionLocalProvider(LocalVoiceFrame provides frame) {
                        voice.bubble(episode.thread, note, expandedByDefault = true)
                    }
                }) { view ->
                    place = view.mediaNodes().single { SemanticsActions.SetProgress in it.config }.boundsInRoot
                }
                return place
            }
            assertEquals(wave(null), wave(around))
            assertEquals(
                listOf<Pair<Item, AudioSlot>>(note to slot),
                framed.map { (target, audio) ->
                    target.item to
                        audio
                },
            )
            host.close()
        }
    }
}
