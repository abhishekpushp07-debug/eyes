package studio.apps.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.LocalQuote
import studio.apps.chat.composer.liveConversation
import studio.apps.chat.media.LocalVoiceMuted
import studio.apps.chat.media.liveAttachment
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class InstalledChat(
    session: TitleSession,
    title: TitlePack,
    pack: EpisodePack,
) : PhotoServices,
    PhoneNavigator<AppRoute, SurfaceRequest> {
    val voices = SessionVoiceTest.RecordingVoice()
    override val images: PhotoSlot = SessionPhotosTest.RecordingImages()
    val cues = mutableListOf<String>()
    val services = ChatServices(session, pack, this, voices).apply { transcripts = true }
    val host = SessionPhoneHost(session, title, this, services) { cues.add(it) }

    override fun open(
        app: AppId,
        route: AppRoute,
    ) = error("Unexpected navigation")

    override fun push(route: AppRoute) = error("Unexpected push")

    override fun back() = error("Unexpected back")

    override fun home() = error("Unexpected home")

    override fun showSurface(request: SurfaceRequest) = error("Unexpected surface")
}

@Suppress("MagicNumber") // Press burst, reserved row width and number of reveals in the short fixture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class InstalledChatTest {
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
                            liveAttachment(chat.host, episode.thread, note, 288)
                        }
                    }
                }
            }) { view ->
                assertFalse("Spoken words" in view.mediaLabels())
                muted.value = true
                view.layoutChat()
                assertTrue("Spoken words" in view.mediaLabels())
                time.director.intent(Intent.Pause)
                time.advanceUntilIdle()
                view.layoutChat()
                assertFalse("Spoken words" in view.mediaLabels())
                time.director.intent(Intent.Resume)
                time.advanceUntilIdle()
                view.layoutChat()
                assertTrue("Spoken words" in view.mediaLabels())
                muted.value = false
                view.layoutChat()
                assertFalse("Spoken words" in view.mediaLabels())
                assertTrue(chat.voices.toggles.isEmpty())
                assertTrue(chat.voices.seeks.isEmpty())
            }
            chat.host.close()
        }
    }

    @Test
    fun sameFrameBurstIssuesOneCueAndOneSendAgainstTheMountedVersion() {
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val first =
                time.director.state.value.view
                    .items(episode.context)
                    .single() as Item.Bubble
            withConversation(content = {
                StudioTheme {
                    liveConversation(graph.host, episode.thread) {
                        liveAttachment(graph.host, episode.thread, first, 288)
                    }
                }
            }) { view ->
                assertTrue("Spoken words" in view.mediaLabels())
                val send = view.sendAction()
                repeat(10) { assertTrue(send()) }
                checkNext(time, graph)
                view.layoutChat()
                assertEquals(
                    3,
                    time.director.state.value.view
                        .items(episode.context)
                        .size,
                )
                assertFalse(send())
                checkNext(time, graph)
                val current = view.sendAction()
                graph.host.close()
                view.layoutChat()
                assertFalse(current())
                checkNext(time, graph)
                assertFalse("Spoken words" in view.mediaLabels())
            }
        }
    }

    @Test
    fun previewUsesTheCurrentMediaAndNeverSends() {
        val photo = MediaSessionFixture()
        photo.playing().use { time ->
            photo.unlock(time)
            val graph = InstalledChat(time.director, photo.title, photo.pack)
            val frame = time.director.state.value
            val item = frame.view.items(photo.context).single() as Item.Bubble
            withConversation(content = {
                StudioTheme(reduceMotion = true) {
                    liveConversation(graph.host, photo.thread) {
                        val select = LocalQuote.current
                        BasicText("Quote", Modifier.clickable { select(item) })
                    }
                }
            }) { view ->
                SemanticDriver(view).tap("Quote")
                view.layoutChat()
                assertTrue(view.chatTexts().any { "Blue sky" in it })
                time.advanceUntilIdle()
                assertEquals(frame.committedInputs, time.director.state.value.committedInputs)
                assertTrue(graph.cues.isEmpty())
            }
            graph.host.close()
        }
    }

    private fun checkNext(
        time: MediaSession,
        graph: InstalledChat,
    ) {
        time.advanceUntilIdle()
        val state = time.director.state.value
        assertNull(state.lastRejection)
        assertEquals(listOf("ui.send"), graph.cues)
        assertEquals("Next", state.director.ready?.text)
    }

    private fun ComposeView.sendAction(): () -> Boolean {
        val node = chatNodes().single { it.chatLabel() == "Send" }
        return assertNotNull(node.config[SemanticsActions.OnClick].action)
    }
}
