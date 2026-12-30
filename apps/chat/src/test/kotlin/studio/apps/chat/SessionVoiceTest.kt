package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.AssetFault
import studio.apps.chat.media.sessionVoice
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.ui.phone.plugin.AudioServices
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic clip duration, speed and seek fraction.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class SessionVoiceTest {
    private val episode = MediaSessionFixture(voice = true)
    private val slot = RecordingVoice()

    @Test
    fun clippedVoiceControlsCannotBorrowVisibilityFromTheTranscript() {
        episode.playing().use { time ->
            episode.unlock(time)
            val host = SessionPhoneHost(time.director, episode.title, NoNavigation, slot) {}
            val voice = assertNotNull(host.sessionVoice(time.director, episode.pack))
            val note = first(time)
            slot.playback.value = VoicePlayback(selected = true)
            slot.checkVoicePress({
                val progress = seek()
                listOf(play(), textAction("1×"), { progress(0.5f) })
            }) { voice.bubble(episode.thread, note, expandedByDefault = true) }
            host.close()
        }
    }

    @Test
    fun pausedPlaybackRejectsRetainedVoiceControlsAndResumesWithoutAutoPlay() {
        episode.playing().use { time ->
            episode.unlock(time)
            val host = SessionPhoneHost(time.director, episode.title, NoNavigation, slot) {}
            val voice = assertNotNull(host.sessionVoice(time.director, episode.pack))
            val note = first(time)
            withConversation(content = { voice.bubble(episode.thread, note, expandedByDefault = true) }) { view ->
                val play = view.play()
                val seek = view.seek()
                time.director.intent(Intent.Pause)
                time.advanceUntilIdle()
                assertFalse(play())
                assertFalse(seek(0.5f))
                view.layoutChat()
                assertFalse("Spoken words" in view.mediaLabels())
                time.director.intent(Intent.Resume)
                time.advanceUntilIdle()
                view.layoutChat()
                assertTrue("Spoken words" in view.mediaLabels())
                assertTrue(slot.toggles.isEmpty())
                assertTrue(slot.seeks.isEmpty())
                assertTrue(view.play()())
                assertEquals(listOf("clip"), slot.toggles)
            }
            host.close()
        }
    }

    @Test
    fun restartRetiresPlayAndSeekEvenForAValueEqualRevealedItem() {
        episode.playing().use { time ->
            episode.unlock(time)
            val host = SessionPhoneHost(time.director, episode.title, NoNavigation, slot) {}
            val voice = assertNotNull(host.sessionVoice(time.director, episode.pack))
            val old = first(time)
            withConversation(content = { voice.bubble(episode.thread, old, expandedByDefault = true) }) { view ->
                assertTrue("Spoken words" in view.mediaLabels())
                val toggle = view.play()
                val seek = view.seek()
                assertTrue(toggle())
                assertTrue(seek(0.4f))
                assertEquals(listOf("clip"), slot.toggles)
                assertEquals(listOf(24_000L), slot.seeks)
                time.director.intent(Intent.StartEpisode(episode.pack.header.episode))
                time.advanceUntilIdle()
                episode.unlock(time)
                val fresh = first(time)
                assertEquals(old, fresh)
                assertNotSame(old, fresh)
                // Retained accessibility callbacks may run before Compose processes the restart.
                assertFalse(toggle())
                assertFalse(seek(0.5f))
                assertEquals(listOf("clip"), slot.toggles)
                assertEquals(listOf(24_000L), slot.seeks)
                assertNull(host.sessionVoice(time.director, episode.pack))
                view.layoutChat()
                assertFalse("Spoken words" in view.mediaLabels())
                assertFalse(toggle())
                assertFalse(seek(0.2f))
            }
            host.close()
        }
    }

    @Test
    fun closingTheHostClosesOnlyTheSessionOnceAndRevokesMountedCallbacks() {
        episode.playing().use { time ->
            episode.unlock(time)
            val host = SessionPhoneHost(time.director, episode.title, NoNavigation, slot) {}
            val voice = assertNotNull(host.sessionVoice(time.director, episode.pack))
            val item = first(time)
            slot.playback.value = VoicePlayback(selected = true)
            withConversation(content = { voice.bubble(episode.thread, item, expandedByDefault = true) }) { view ->
                val play = view.play()
                val seek = view.seek()
                val speed = view.textAction("1×")
                assertTrue(speed())
                assertEquals(listOf(1.5f), slot.rates)
                assertTrue("Spoken words" in view.mediaLabels())
                host.close()
                host.close()
                assertFalse(play())
                assertFalse(seek(0.5f))
                assertFalse(speed())
                assertEquals(listOf(1.5f), slot.rates)
                assertTrue(slot.seeks.isEmpty())
                assertTrue(slot.toggles.isEmpty())
                assertEquals(1, slot.releases)
                assertNull(host.sessionVoice(time.director, episode.pack))
                view.layoutChat()
                assertFalse("Spoken words" in view.mediaLabels())
                assertFalse("Play" in view.mediaLabels())
                assertFalse(play())
                assertFalse(seek(0.7f))
            }
        }
    }

    @Test
    fun failedNoteKeepsTranscriptOpenAcrossRemountsWithOneSafeDiagnostic() {
        episode.playing().use { time ->
            episode.unlock(time)
            val diagnostics = mutableListOf<Pair<String, AssetFault>>()
            val failures = AssetFailures { id, fault -> diagnostics.add(id.value to fault) }
            val host = SessionPhoneHost(time.director, episode.title, NoNavigation, slot) {}
            val item = first(time)
            repeat(2) { attempt ->
                val voice = assertNotNull(host.sessionVoice(time.director, episode.pack, failures))
                withConversation(content = { voice.bubble(episode.thread, item, expandedByDefault = true) }) { view ->
                    if (attempt == 0) {
                        assertTrue("Spoken words" in view.mediaLabels())
                        assertTrue(view.textAction("Transcript")())
                        view.layoutChat()
                        assertFalse("Spoken words" in view.mediaLabels())
                        slot.playback.value = VoicePlayback(selected = true, unavailable = true)
                        view.layoutChat()
                        assertTrue("Spoken words" in view.mediaLabels())
                        slot.playback.value = VoicePlayback()
                        view.layoutChat()
                    }
                    assertTrue("Unavailable" in view.mediaLabels())
                    assertTrue("Spoken words" in view.mediaLabels())
                    assertTrue(view.mediaNodes().none { it.config.getOrNull(SemanticsActions.SetProgress) != null })
                }
            }
            assertEquals(1, failures.count)
            assertEquals(1, slot.subscriptions)
            assertEquals(listOf("clip" to AssetFault.UNREADABLE), diagnostics)
            host.close()
        }
    }

    @Test
    fun placeholdersExpandTheirTranscriptWithoutTouchingThePlayer() {
        episode.playing().use { time ->
            episode.unlock(time)
            val host = SessionPhoneHost(time.director, episode.title, NoNavigation, slot) {}
            val voice = assertNotNull(host.sessionVoice(time.director, episode.pack))
            time.director.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            val item =
                time.director.state.value.view
                    .items(episode.context)
                    .last()
            withConversation(content = { voice.bubble(episode.thread, item) }) { view ->
                view.layoutChat()
                assertTrue("Recorded later" in view.mediaLabels())
                assertTrue("Unavailable" in view.mediaLabels())
                assertEquals(0, slot.subscriptions)
                assertEquals(0, slot.samples)
                assertTrue(view.mediaNodes().none { it.config.getOrNull(SemanticsActions.SetProgress) != null })
            }
            host.close()
        }
    }

    private fun ComposeView.play(): () -> Boolean =
        mediaNodes()
            .first { "Play" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            .config[SemanticsActions.OnClick]
            .action
            .let { assertNotNull(it) }

    private fun ComposeView.textAction(label: String): () -> Boolean =
        mediaNodes()
            .first {
                it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.singleOrNull()
                    ?.text == label
            }.config[SemanticsActions.OnClick]
            .action
            .let { assertNotNull(it) }

    private fun ComposeView.seek(): (Float) -> Boolean =
        mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }

    private fun first(time: MediaSession): Item =
        time.director.state.value.view
            .items(episode.context)
            .single()

    internal class RecordingVoice :
        AudioServices,
        AudioSlot {
        override val audio: AudioSlot get() = this
        val toggles = mutableListOf<String>()
        val seeks = mutableListOf<Long>()
        val rates = mutableListOf<Float>()
        var releases = 0
        var samples = 0
        var subscriptions = 0
        val playback = MutableStateFlow(VoicePlayback())

        override fun updates(target: VoiceTarget): MutableStateFlow<VoicePlayback> {
            subscriptions++
            return playback
        }

        override fun positionMs(target: VoiceTarget): Long {
            samples++
            return 0L
        }

        override fun toggle(
            target: VoiceTarget,
            rate: Float,
        ) {
            toggles.add(target.asset.id)
        }

        override fun seek(
            target: VoiceTarget,
            positionMs: Long,
        ) {
            seeks.add(positionMs)
        }

        override fun speed(
            target: VoiceTarget,
            rate: Float,
        ) {
            rates.add(rate)
        }

        override fun close() {
            releases++
        }
    }

    internal object NoNavigation : PhoneNavigator<Unit, Unit> {
        override fun open(
            app: AppId,
            route: Unit,
        ) = Unit

        override fun push(route: Unit) = Unit

        override fun back() = Unit

        override fun home() = Unit

        override fun showSurface(request: Unit) = Unit
    }
}
