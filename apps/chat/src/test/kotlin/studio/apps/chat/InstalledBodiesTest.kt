package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.InstalledBodies
import studio.apps.chat.media.mediaText
import studio.apps.chat.media.registeredRow
import studio.apps.chat.timeline.PixelSize
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

private const val UNIT = 1

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class InstalledBodiesTest {
    @Test
    fun phoneHostProvidesOneRegistryForTextLiveEventsAndFileAttachments() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val host = graph.host
            val installed = host.services.bodies
            assertSame(InstalledBodies, installed)
            assertSame(installed, checkNotNull(graph.services.media(host)).bodies)
            val registry = installed.bodyRenderers
            val kinds = listOf("text", "ride", "voice", "photo", "album", "loop", "forward", "doc", "location")
            for (kind in kinds) assertNotSame(registry["unknown"], registry[kind])
            withConversation(content = {
                StudioTheme {
                    for (kind in listOf("text", "ride")) {
                        registeredRow(kind, PixelSize(UNIT, UNIT)) { mediaText(kind) }
                    }
                }
            }) { view ->
                assertEquals(setOf("text", "ride"), view.chatTexts().toSet())
            }
        }
    }
}
