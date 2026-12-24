package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MountedExposureTest {
    @Test
    fun leavingTheInstalledThreadCancelsDwellAndReentryStartsAfresh() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val session = time.director
            val thread = episode.thread
            session.intent(Intent.Focus(episode.context))
            time.advanceUntilIdle()
            val graph = InstalledChat(session, episode.title, episode.pack)
            val chat = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val definition = episode.cast.threads.single()
            val route = AppRoute(definition.host, thread)
            val mounted = mutableStateOf(true)
            graph.host.use {
                withConversation(content = {
                    if (mounted.value) StudioTheme(reduceMotion = true) { chat.Screen(route, graph.host) }
                }) { view ->
                    view.settleChat(BRIEF_GLANCE)
                    mounted.value = false
                    view.settleChat(FULL_DWELL)
                    time.advanceUntilIdle()
                    assertNull(session.state.value.readThrough[thread])
                    mounted.value = true
                    view.layoutChat()
                    view.settleChat(BRIEF_GLANCE)
                    time.advanceUntilIdle()
                    assertNull(session.state.value.readThrough[thread])
                    view.settleChat(FULL_DWELL)
                    time.advanceUntilIdle()
                    val incoming =
                        session.state.value.view
                            .items(episode.context)
                            .single()
                    assertEquals(incoming.seq, session.state.value.readThrough[thread])
                }
            }
        }
    }

    private companion object {
        const val BRIEF_GLANCE = 3
        const val FULL_DWELL = 22
    }
}
